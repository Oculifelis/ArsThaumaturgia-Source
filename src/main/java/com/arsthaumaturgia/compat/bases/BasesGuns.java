package com.arsthaumaturgia.compat.bases;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCrossoverTables;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.thaumaturgicbases.revolver.RevolverBullet;
import com.thaumaturgicbases.revolver.RevolverFrameItem;
import com.thaumaturgicbases.revolver.RevolverItem;
import com.thaumaturgicbases.revolver.TBRevolver;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * Three revolver frames that tie the Thaumic Bases revolver to Mana. Their gun numbers are revolver_upgrade data;
 * the Mana costs and hit effects below read ars_thaumaturgia/crossover/revolver_frames.json.
 */
public final class BasesGuns {
    public static final DeferredItem<RevolverFrameItem> SIGIL = frame("sigil");
    public static final DeferredItem<RevolverFrameItem> GLYPH = frame("glyph");
    public static final DeferredItem<RevolverFrameItem> OVERCHARGE = frame("overcharge");
    private static final String T = "revolver_frames";
    private static final String SHOTS = "ars_thaumaturgia:glyph_shots";
    private static final String FRAME = "ars_thaumaturgia:frame";
    private static final String SHOT = "ars_thaumaturgia:shot";

    private BasesGuns() {}

    private static DeferredItem<RevolverFrameItem> frame(String name) {
        return BasesCompat.ITEMS.register("revolver_frame_" + name, () -> new RevolverFrameItem(new Item.Properties().stacksTo(1)));
    }

    static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(BasesGuns::onUse);
        NeoForge.EVENT_BUS.addListener(BasesGuns::onShot);
        NeoForge.EVENT_BUS.addListener(BasesGuns::onHit);
    }

    static void tab(BuildCreativeModeTabContentsEvent event) {
        event.accept(SIGIL.get());
        event.accept(GLYPH.get());
        event.accept(OVERCHARGE.get());
    }

    /** Our frame on this gun, or null. */
    static String frameOf(ItemStack gun) {
        if (!(gun.getItem() instanceof RevolverItem)) return null;
        TBRevolver.Level level = gun.get(TBRevolver.SLOT_COMPONENTS.get(TBRevolver.FRAME_SLOT).get());
        if (level == null || !level.upgrade().getNamespace().equals(ArsThaumaturgia.MODID)) return null;
        return level.upgrade().getPath();
    }

    private static void onUse(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack gun = event.getItemStack();
        String frame = frameOf(gun);
        if (frame == null || player.isShiftKeyDown() || !(player.level() instanceof ServerLevel level)) return;
        if (player.getCooldowns().isOnCooldown(gun.getItem())) return;
        IManaCap mana = CapabilityRegistry.getMana(player);
        int shots = gun.getOrDefault(TBRevolver.SHOTS.get(), 0);

        // An empty gun whose jars are dry loads half a reload from Mana. An empty gun with full jars reloads instead of firing.
        boolean fires = shots > 0;
        if (shots <= 0) {
            var reload = RevolverItem.reload(gun, level.registryAccess());
            boolean jarsReady = RevolverItem.activeJar(RevolverItem.jars(gun), reload.aversio(), level.registryAccess()) >= 0;
            fires = !jarsReady;
            if (mana != null) {
                double cost = ATCrossoverTables.f(T, "mana_reload_cost", 60f);
                if (!jarsReady && (player.hasInfiniteMaterials() || mana.getCurrentMana() >= cost)) {
                    if (!player.hasInfiniteMaterials()) mana.removeMana(cost);
                    gun.set(TBRevolver.SHOTS.get(), Math.max(1, reload.shots() / 2));
                    player.getCooldowns().addCooldown(gun.getItem(), RevolverItem.frame(gun, level.registryAccess()).delay());
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), TBRevolver.RELOAD.get(), SoundSource.PLAYERS, 1.0F, 1.6F);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                    event.setCanceled(true);
                    return;
                }
            }
        }

        // Overcharge fires only on a half-full Mana bar or better, and each shot spends some of it.
        if ("overcharge".equals(frame) && shots > 0 && !player.hasInfiniteMaterials()) {
            float full = ATCrossoverTables.f(T, "overcharge_full_fraction", 0.5f);
            if (mana == null || mana.getCurrentMana() + 0.5 < mana.getMaxMana() * full) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), TBRevolver.NO_AMMO.get(), SoundSource.PLAYERS, 1.0F, 1.4F);
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
                return;
            }
            mana.removeMana(ATCrossoverTables.f(T, "overcharge_mana_cost", 40f));
        }

        if ("glyph".equals(frame) && fires) {
            CompoundTag data = player.getPersistentData();
            data.putInt(SHOTS, data.getInt(SHOTS) + 1);
        }
    }

    /** A bullet carries the frame it was fired from, and its place in the count, so changing hands in the meantime changes nothing. */
    private static void onShot(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof RevolverBullet bullet) || !(bullet.getOwner() instanceof Player player)
                || event.getLevel().isClientSide()) return;
        ItemStack gun = ItemStack.parseOptional(bullet.registryAccess(), bullet.saveWithoutId(new CompoundTag()).getCompound("revolver"));
        String frame = frameOf(gun);
        if (frame == null) return;
        bullet.getPersistentData().putString(FRAME, frame);
        bullet.getPersistentData().putInt(SHOT, player.getPersistentData().getInt(SHOTS));
    }

    private static void onHit(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof RevolverBullet bullet) || !(event.getSource().getEntity() instanceof Player player)) return;
        if (!(player.level() instanceof ServerLevel level)) return;
        String frame = bullet.getPersistentData().getString(FRAME);
        LivingEntity target = event.getEntity();
        switch (frame) {
            case "sigil" -> sigil(event, player, target, level);
            case "glyph" -> glyph(event, player, target, bullet.getPersistentData().getInt(SHOT));
            default -> { }
        }
    }

    private static void sigil(LivingIncomingDamageEvent event, Player player, LivingEntity target, ServerLevel level) {
        CompoundTag data = target.getPersistentData();
        String key = "ars_thaumaturgia:sigil";
        long now = level.getGameTime();
        if (data.hasUUID(key + "_by") && data.getUUID(key + "_by").equals(player.getUUID())
                && now - data.getLong(key) <= ATCrossoverTables.i(T, "sigil_mark_ticks", 200)) {
            event.setAmount(event.getAmount() * (1.0f + ATCrossoverTables.f(T, "sigil_bonus", 0.5f)));
            data.remove(key);
            data.remove(key + "_by");
            target.removeEffect(MobEffects.GLOWING);
            return;
        }
        data.putLong(key, now);
        data.putUUID(key + "_by", player.getUUID());
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, ATCrossoverTables.i(T, "sigil_mark_ticks", 200), 0, false, false));
    }

    private static void glyph(LivingIncomingDamageEvent event, Player player, LivingEntity target, int shot) {
        int every = Math.max(1, ATCrossoverTables.i(T, "glyph_every", 2));
        if (shot % every != 0) return;
        List<String> glyphs = ATCrossoverTables.list(T, "glyphs", List.of("ignite", "freeze", "snare", "knockback", "gravity", "harm"));
        if (glyphs.isEmpty()) return;
        String g = glyphs.get(target.getRandom().nextInt(glyphs.size()));
        int ticks = ATCrossoverTables.i(T, "glyph_ticks", 60);
        switch (g) {
            case "ignite" -> target.igniteForTicks(ticks);
            case "freeze" -> {
                target.setTicksFrozen(Math.max(target.getTicksFrozen(), target.getTicksRequiredToFreeze() + ticks));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 2));
            }
            case "snare" -> target.addEffect(new MobEffectInstance(arsEffect("snare", MobEffects.MOVEMENT_SLOWDOWN), ticks, 4));
            case "knockback" -> {
                Vec3 push = target.position().subtract(player.position()).normalize();
                target.knockback(ATCrossoverTables.f(T, "glyph_knockback", 1.2f), -push.x, -push.z);
            }
            case "gravity" -> target.addEffect(new MobEffectInstance(arsEffect("gravity", MobEffects.SLOW_FALLING), ticks, 0));
            case "harm" -> event.setAmount(event.getAmount() + ATCrossoverTables.f(T, "glyph_harm", 4f));
            default -> { }
        }
    }

    private static Holder<MobEffect> arsEffect(String path, Holder<MobEffect> fallback) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("ars_nouveau", path);
        return BuiltInRegistries.MOB_EFFECT.getHolder(id).<Holder<MobEffect>>map(h -> h).orElse(fallback);
    }
}
