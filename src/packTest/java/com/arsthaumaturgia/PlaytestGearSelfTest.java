package com.arsthaumaturgia;

import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Test-only commands for tools/playtest/gameplay.json (never in the jar). They hand over inscribed scrolls and books, set the
 * aura and the Mana bar, and read back what the vanilla commands cannot see. Every reading is the command's result.
 * The playtestJar task also builds this class into the helper mod, so it uses no other class of this folder.
 */
@EventBusSubscriber(modid = ArsThaumaturgia.MODID)
public final class PlaytestGearSelfTest {
    /** Concilium mobs that joined since the last {@code /atgear watch}. */
    private static final List<String> CAME = new ArrayList<>();

    private PlaytestGearSelfTest() {}

    private interface Step {
        int run(ServerPlayer player, CommandContext<CommandSourceStack> c) throws CommandSyntaxException;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> word(String name) {
        return Commands.literal(name);
    }

    private static int run(CommandContext<CommandSourceStack> c, Step step) throws CommandSyntaxException {
        List<ServerPlayer> all = c.getSource().getServer().getPlayerList().getPlayers();
        ServerPlayer player = all.isEmpty() ? c.getSource().getPlayerOrException() : all.getFirst();
        int result = step.run(player, c);
        c.getSource().sendSuccess(() -> Component.literal("atgear " + result), false);
        return result;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> spell(String name, Step step) {
        return word(name).then(Commands.argument("form", StringArgumentType.word())
                .then(Commands.argument("effect", StringArgumentType.word()).executes(c -> run(c, step))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> number(String name, Step step) {
        return word(name).then(Commands.argument("n", IntegerArgumentType.integer(0)).executes(c -> run(c, step)));
    }

    private static int n(CommandContext<CommandSourceStack> c) {
        return IntegerArgumentType.getInteger(c, "n");
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        var root = word("atgear").requires(s -> s.hasPermission(2))
                .then(spell("scroll", (p, c) -> give(p, new ItemStack(ItemsRegistry.SPELL_PARCHMENT.get()), spell(c))))
                .then(spell("book", (p, c) -> give(p, new ItemStack(ItemsRegistry.ARCHMAGE_SPELLBOOK.get()), spell(c))))
                .then(spell("cost", (p, c) -> spell(c).getCost()))
                .then(number("mana", (p, c) -> {
                    mana(p).setMana(n(c));
                    return (int) mana(p).getCurrentMana();
                }))
                .then(number("manaunder", (p, c) -> mana(p).getCurrentMana() < n(c) ? 1 : 0))
                .then(word("aura").then(Commands.argument("vis", FloatArgumentType.floatArg(0)).executes(c -> run(c, (p, x) -> {
                    AuraHelper.drainVis(p.serverLevel(), p.blockPosition(), 100000, false);
                    AuraHelper.drainFlux(p.serverLevel(), p.blockPosition(), 100000, false);
                    AuraHelper.addVis(p.serverLevel(), p.blockPosition(), FloatArgumentType.getFloat(x, "vis"));
                    return (int) AuraHelper.getVis(p.serverLevel(), p.blockPosition());
                }))))
                .then(word("mobjar").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> run(c, (p, x) -> {
                    BlockPos pos = BlockPosArgument.getLoadedBlockPos(x, "pos");
                    if (!(p.serverLevel().getBlockEntity(pos) instanceof MobJarTile jar)) return 0;
                    return jar.setEntityData(EntityType.COW.create(p.serverLevel())) ? 1 : 0;
                }))))
                .then(word("watch").executes(c -> run(c, (p, x) -> {
                    CAME.clear();
                    return 1;
                })))
                .then(number("came", (p, c) -> {
                    ArsThaumaturgia.LOGGER.info("PLAYTEST the ritual brought {}", CAME);
                    return CAME.size() == n(c) ? 1 : 0;
                }));
        if (ModList.get().isLoaded("thaumaturgicbases")) Bases.add(root);
        event.getDispatcher().register(root);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk() || !(event.getEntity() instanceof Mob mob)) return;
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (type.getNamespace().equals("thaumaturgicconcilium") && type.getPath().startsWith("crimson_")) CAME.add(type.getPath());
    }

    private static Spell spell(CommandContext<CommandSourceStack> c) {
        return new Spell(part(StringArgumentType.getString(c, "form")), part(StringArgumentType.getString(c, "effect")));
    }

    private static AbstractSpellPart part(String name) {
        AbstractSpellPart part = GlyphRegistry.getSpellPart(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "glyph_" + name));
        if (part == null) part = GlyphRegistry.getSpellPart(ArsThaumaturgia.id("glyph_" + name));
        if (part == null) throw new IllegalArgumentException("no glyph " + name);
        return part;
    }

    private static int give(ServerPlayer player, ItemStack stack, Spell spell) {
        stack.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(spell));
        return player.getInventory().add(stack) ? 1 : 0;
    }

    private static IManaCap mana(ServerPlayer player) {
        IManaCap mana = CapabilityRegistry.getMana(player);
        if (mana == null) throw new IllegalStateException("the player has no Mana bar");
        return mana;
    }

    /** Guns and the bracelet, only touched with Thaumaturgic Bases loaded. */
    private static final class Bases {
        static void add(LiteralArgumentBuilder<CommandSourceStack> root) {
            root.then(word("bracelet").executes(c -> run(c, (p, x) -> {
                        ItemStack bracelet = com.arsthaumaturgia.compat.bases.BasesCompat.braceletStack();
                        TTItems.WAND.get().socketFocus(bracelet, harmFocus());
                        return p.getInventory().add(bracelet) ? 1 : 0;
                    })))
                    .then(word("fillheld").executes(c -> run(c, (p, x) -> {
                        WandVisHelper.fill(p.getMainHandItem());
                        return stored(p.getMainHandItem());
                    })))
                    .then(word("heldvis").executes(c -> run(c, (p, x) -> stored(p.getMainHandItem()))))
                    .then(number("load", (p, c) -> {
                        p.getMainHandItem().set(com.thaumaturgicbases.revolver.TBRevolver.SHOTS.get(), n(c));
                        return 1;
                    }))
                    .then(number("shots", (p, c) ->
                            p.getMainHandItem().getOrDefault(com.thaumaturgicbases.revolver.TBRevolver.SHOTS.get(), 0) == n(c) ? 1 : 0))
                    .then(word("gunjar").executes(c -> run(c, (p, x) -> {
                        var held = com.leclowndu93150.thaumaturge.api.aspect.AspectList.EMPTY.add(
                                com.leclowndu93150.thaumaturge.api.aspect.Aspects.resolve(p.serverLevel(),
                                        com.leclowndu93150.thaumaturge.api.aspect.TTAspects.AVERSIO), 10);
                        ItemStack jar = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:jar_normal")));
                        jar.set(com.leclowndu93150.thaumaturge.registry.TTDataComponents.ESSENTIA_CONTENTS.get(),
                                new com.leclowndu93150.thaumaturge.api.essentia.EssentiaList(held));
                        p.getMainHandItem().set(com.thaumaturgicbases.revolver.TBRevolver.JAR_CONTENTS.get(),
                                net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(jar)));
                        return 1;
                    })))
                    .then(word("glyphed").executes(c -> run(c, (p, x) -> glyphed(p))));
        }

        private static int stored(ItemStack wand) {
            return WandVisHelper.getAllVis(wand).centivis().values().stream().mapToInt(Integer::intValue).sum();
        }

        private static ItemStack harmFocus() {
            ItemStack focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
            if (!ATRegistry.SOURCE_FOCUS_ARCHMAGE.get().bindSpell(focus, new Spell(part("touch"), part("harm")), null))
                throw new IllegalStateException("Unable to bind Harm");
            return focus;
        }

        /** 1 when the gun cow shows a glyph's work: burning, frozen, an effect, pushed, or hurt past a plain 13. */
        private static int glyphed(ServerPlayer player) {
            for (Entity e : player.serverLevel().getAllEntities()) {
                if (!(e instanceof LivingEntity cow) || !cow.getTags().contains("at_gun_cow")) continue;
                float lost = cow.getMaxHealth() - cow.getHealth();
                boolean worked = cow.getRemainingFireTicks() > 0 || cow.getTicksFrozen() > 0 || !cow.getActiveEffects().isEmpty()
                        || cow.getDeltaMovement().horizontalDistance() > 0.2 || lost > 13.5f;
                ArsThaumaturgia.LOGGER.info("PLAYTEST glyph shot took {}: fire {}, frozen {}, effects {}, motion {}", lost,
                        cow.getRemainingFireTicks(), cow.getTicksFrozen(), cow.getActiveEffects(), cow.getDeltaMovement());
                return worked ? 1 : 0;
            }
            return 0;
        }
    }
}
