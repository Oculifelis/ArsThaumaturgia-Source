package com.arsthaumaturgia.weapon.whip;

import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.fundamentum.whip.WhipDefinition;
import com.fundamentum.whip.WhipHit;
import com.fundamentum.whip.WhipHooks;
import com.fundamentum.whip.Whips;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;

public final class LoomWhipContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.bossWeapons());

    /** One link of the drawn cord is three model pixels long. */
    public static final int LINKS = 22;
    public static final double LENGTH = LINKS * 3 / 16.0;

    public static final DeferredItem<Item> LOOM_WHIP = REGISTER.item("threadbinder", () -> new LoomWhipItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    private LoomWhipContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        Whips.register(LOOM_WHIP.getId(), definition());
        LoomTies.init(gameBus);
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").optional()
                .playToClient(LoomTiesPayload.TYPE, LoomTiesPayload.CODEC, (payload, context) -> LoomWhipClient.tied(payload)));
        if (FMLEnvironment.dist.isClient()) LoomWhipClient.init(modBus, gameBus);
    }

    public static WhipDefinition definition() {
        return WhipDefinition.builder(LOOM_WHIP.getId())
                .tuning(t -> t.length(LENGTH).segments(LINKS).stiffness(0.3).guide(0.85).lag(0.14).retention(0.98).gravity(20)
                        .arc(150).windupTicks(4).strokeTicks(5).recoverTicks(8).substeps(8).crackSpeed(25).damage(7.0))
                .coiled()
                .hooks(new WhipHooks() {
                    @Override
                    public void landed(WhipHit hit, boolean hurt) {
                        if (!hurt || hit.living() == null) return;
                        // Tied after its own hit, so that hit goes only to the creatures tied before it.
                        LoomTies.tie(hit.player, hit.living());
                        if (hit.crit) WeaponSpells.struck(hit.player, hit.player.getMainHandItem(), hit.living());
                    }
                }).build();
    }
}
