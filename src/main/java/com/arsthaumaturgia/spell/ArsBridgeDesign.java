package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATDataTables;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPartKind;
import net.minecraft.core.HolderLookup;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * How a Thaumaturge design uses the Ars spell bound to its focus: whether a delivery brings it to a target, and how many
 * times it can land. {@code seconds} is how long a cloud or the like keeps landing it, or 0 when an Ars part lands without one, and {@code atOnce} is false when a part that no
 * delivery brings to a target comes due later.
 */
public record ArsBridgeDesign(int bridges, int delivered, int hits, int seconds, boolean atOnce) {
    public static ArsBridgeDesign of(Spell spell, HolderLookup.Provider registries) {
        Walk walk = new Walk(registries);
        for (SpellNode child : spell.root().children()) walk.visit(child, 1, 1, 0, false, false);
        return new ArsBridgeDesign(walk.bridges, walk.delivered, walk.bridges == 0 ? 0 : Math.max(1, Math.round(walk.hits)), walk.instant ? 0 : walk.seconds, walk.atOnce);
    }

    public boolean present() {
        return bridges > 0;
    }

    /** The Ars spell has to cast by its own form somewhere in the design. */
    public boolean usesForm() {
        return delivered < bridges;
    }

    public static boolean isBridge(SpellNode node) {
        var id = node.part().location();
        return id.getNamespace().equals(ArsThaumaturgia.MODID) && id.getPath().startsWith("ars_cast");
    }

    /** The same design with the Ars part taken out, for Thaumaturge's own price of the rest. */
    public static Spell withoutBridge(Spell spell) {
        return new Spell(spell.style(), spell.root().withChildren(strip(spell.root().children())));
    }

    private static List<SpellNode> strip(List<SpellNode> nodes) {
        List<SpellNode> out = new ArrayList<>();
        for (SpellNode node : nodes) {
            List<SpellNode> children = strip(node.children());
            if (isBridge(node)) out.addAll(children);
            else out.add(node.withChildren(children));
        }
        return out;
    }

    private static final class Walk {
        private final HolderLookup.Provider registries;
        private int bridges;
        private int delivered;
        private float hits;
        private int seconds;
        private boolean instant;
        private boolean atOnce = true;

        private Walk(HolderLookup.Provider registries) {
            this.registries = registries;
        }

        /** {@code repeats} counts recasts, {@code spread} the targets each recast can reach once something delivers it, {@code lasting} the seconds of the cloud it sits in. */
        private void visit(SpellNode node, float repeats, float spread, int lasting, boolean underDelivery, boolean later) {
            if (isBridge(node)) {
                bridges++;
                if (underDelivery) delivered++;
                else if (later) atOnce = false;
                if (lasting == 0) instant = true;
                seconds = Math.max(seconds, lasting);
                hits += underDelivery ? repeats * spread : repeats;
            } else {
                SpellPart part = Spells.part(registries, node.part()).orElse(null);
                if (part != null) {
                    ToIntFunction<String> setting = key -> part.setting(key)
                            .map(spec -> spec.clamp(node.settings().getOrDefault(key, spec.defaultValue()))).orElse(0);
                    underDelivery |= part.kind() == SpellPartKind.DELIVERY;
                    later |= node.part().location().getPath().equals("delay");
                    repeats *= 1 + part.behavior().repeats(setting);
                    var landing = ATDataTables.focusPricing().deliveryHits().get(node.part().location());
                    if (landing != null) {
                        spread *= Math.max(1, landing.base() + landing.perSetting() * setting.applyAsInt(landing.setting()));
                        if (landing.setting().equals("duration")) lasting = Math.max(lasting, setting.applyAsInt("duration"));
                    }
                }
            }
            for (SpellNode child : node.children()) visit(child, repeats, spread, lasting, underDelivery, later);
        }
    }
}
