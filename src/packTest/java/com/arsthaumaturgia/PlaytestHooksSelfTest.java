package com.arsthaumaturgia;

import com.arsthaumaturgia.registry.ATCritters;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractCaster;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectIgnite;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectLight;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.content.golem.GolemProperties;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Test-only commands for the hidden client playtest (never in the jar). {@code /atplay golem <material> [addon]} gives a golem
 * of one of our materials (with one of our addons fitted), {@code /atplay book light|ignite} a Novice Spell Book holding Touch + that effect,
 * {@code /atplay mana} fills the player's Mana bar.
 */
@EventBusSubscriber(modid = ArsThaumaturgia.MODID)
public final class PlaytestHooksSelfTest {
    private PlaytestHooksSelfTest() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("atplay").requires(s -> s.hasPermission(2))
                .then(Commands.literal("golem").then(Commands.argument("material", StringArgumentType.word())
                        .executes(c -> giveGolem(c.getSource(), StringArgumentType.getString(c, "material"), null))
                        .then(Commands.argument("addon", StringArgumentType.word())
                                .executes(c -> giveGolem(c.getSource(), StringArgumentType.getString(c, "material"),
                                        StringArgumentType.getString(c, "addon"))))))
                .then(Commands.literal("book").then(Commands.argument("effect", StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    String effect = StringArgumentType.getString(c, "effect");
                    Spell spell = "ignite".equals(effect) ? new Spell(MethodTouch.INSTANCE, EffectIgnite.INSTANCE)
                            : new Spell(MethodTouch.INSTANCE, EffectLight.INSTANCE);
                    ItemStack book = new ItemStack(ItemsRegistry.NOVICE_SPELLBOOK.get());
                    AbstractCaster<?> caster = SpellCasterRegistry.from(book);
                    caster.setSpell(spell).saveToStack(book);
                    p.getInventory().add(book);
                    c.getSource().sendSuccess(() -> Component.literal("gave book " + effect), false);
                    return 1;
                })))
                .then(Commands.literal("mana").executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    IManaCap mana = CapabilityRegistry.getMana(p);
                    if (mana == null) return 0;
                    mana.setMana(mana.getMaxMana());
                    c.getSource().sendSuccess(() -> Component.literal("mana " + (int) mana.getCurrentMana() + "/" + mana.getMaxMana()), false);
                    return 1;
                })));
    }

    /** A golem of one of our materials, optionally with one of our addons (e.g. reagent_core) fitted. */
    private static int giveGolem(net.minecraft.commands.CommandSourceStack src, String want, String addonId)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = player(src);
        GolemMaterial mat = null;
        for (DeferredHolder<GolemMaterial, ? extends GolemMaterial> h : ATCritters.GOLEM_MATERIALS.getEntries()) {
            if (h.getId().getPath().equals(want)) mat = h.get();
        }
        if (mat == null) {
            src.sendFailure(Component.literal("no material " + want));
            return 0;
        }
        GolemProperties props = GolemProperties.createDefault().withMaterial(mat);
        if (addonId != null) {
            com.leclowndu93150.thaumaturge.api.golems.parts.GolemAddon addon = null;
            for (var h : ATCritters.GOLEM_ADDONS.getEntries()) {
                if (h.getId().getPath().equals(addonId)) addon = h.get();
            }
            if (addon == null) {
                src.sendFailure(Component.literal("no addon " + addonId));
                return 0;
            }
            props = props.withAddon(addon);
        }
        ItemStack golem = new ItemStack(TTItems.GOLEM_PLACER.get());
        golem.set(TTDataComponents.GOLEM_PROPERTIES.get(), props);
        p.getInventory().add(golem);
        String what = addonId == null ? want : want + " + " + addonId;
        src.sendSuccess(() -> Component.literal("gave golem " + what), false);
        return 1;
    }

    /** The harness runs commands from the server console, so fall back to the first player online. */
    private static ServerPlayer player(net.minecraft.commands.CommandSourceStack src)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (src.getEntity() instanceof ServerPlayer sp) return sp;
        java.util.List<ServerPlayer> all = src.getServer().getPlayerList().getPlayers();
        if (all.isEmpty()) return src.getPlayerOrException();
        return all.get(0);
    }
}
