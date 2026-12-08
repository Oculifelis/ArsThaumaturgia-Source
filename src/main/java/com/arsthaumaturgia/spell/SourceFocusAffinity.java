package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellSchools;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import net.minecraft.resources.ResourceKey;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SourceFocusAffinity {
    private static final String BRIDGE = "ars_cast";

    private SourceFocusAffinity() {}

    public static String primal(Spell spell) {
        Map<String, Integer> weights = new LinkedHashMap<>();
        for (AbstractSpellPart glyph : spell.recipe()) {
            if (!(glyph instanceof AbstractEffect)) continue;
            String primal = primalOf(glyph);
            if (primal != null) weights.merge(primal, Math.max(1, glyph.getCastingCost()), Integer::sum);
        }
        String dominant = null;
        int weight = 0;
        for (var entry : weights.entrySet()) {
            if (entry.getValue() > weight) {
                dominant = entry.getKey();
                weight = entry.getValue();
            }
        }
        return dominant;
    }

    private static String primalOf(AbstractSpellPart glyph) {
        var schools = glyph.spellSchools;
        if (schools.contains(SpellSchools.ELEMENTAL_FIRE)) return "ignis";
        if (schools.contains(SpellSchools.ELEMENTAL_WATER)) return "aqua";
        if (schools.contains(SpellSchools.ELEMENTAL_EARTH)) return "terra";
        if (schools.contains(SpellSchools.ELEMENTAL_AIR)) return "aer";
        if (schools.contains(SpellSchools.NECROMANCY)) return "perditio";
        if (schools.contains(SpellSchools.ABJURATION)) return "ordo";
        return null;
    }

    public static SpellNode bridgeNode(Spell spell) {
        return SpellNode.of(bridgeKey(primal(spell)));
    }

    public static com.leclowndu93150.thaumaturge.api.spell.Spell withAffinity(
            com.leclowndu93150.thaumaturge.api.spell.Spell spell, Spell bound) {
        SpellNode root = replaceLegacyBridge(spell.root(), bridgeKey(primal(bound)));
        return root == spell.root() ? spell : new com.leclowndu93150.thaumaturge.api.spell.Spell(spell.style(), root);
    }

    private static ResourceKey<SpellPart> bridgeKey(String primal) {
        return ResourceKey.create(SpellPart.REGISTRY_KEY,
                ArsThaumaturgia.id(primal == null ? BRIDGE : BRIDGE + "_" + primal));
    }

    private static SpellNode replaceLegacyBridge(SpellNode node, ResourceKey<SpellPart> replacement) {
        ResourceKey<SpellPart> part = node.part().equals(ArsSpellBridgeBehavior.PART_KEY) ? replacement : node.part();
        List<SpellNode> children = new ArrayList<>(node.children().size());
        boolean changed = !part.equals(node.part());
        for (SpellNode child : node.children()) {
            SpellNode updated = replaceLegacyBridge(child, replacement);
            children.add(updated);
            changed |= updated != child;
        }
        return changed ? new SpellNode(part, node.aspect(), node.settings(), children) : node;
    }
}
