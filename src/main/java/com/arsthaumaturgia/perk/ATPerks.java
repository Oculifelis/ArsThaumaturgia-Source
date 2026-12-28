package com.arsthaumaturgia.perk;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.api.perk.ITickablePerk;
import com.hollingsworth.arsnouveau.api.perk.Perk;
import com.hollingsworth.arsnouveau.api.perk.PerkInstance;
import com.hollingsworth.arsnouveau.api.registry.PerkRegistry;
import com.hollingsworth.arsnouveau.api.util.PerkUtil;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Four Thaumic Armor Threads registered for Ars Nouveau's Alteration Table.
 */
public final class ATPerks {
    public static final Perk THREAD_REVEALING = new Perk(ArsThaumaturgia.id("thread_revealing")) {
        @Override
        public String getLangName() {
            return "Revealing";
        }

        @Override
        public String getLangDescription() {
            return "Grants Goggles of Revealing sight and Vis Discount (5% / 8% / 12% by slot tier).";
        }
    };

    public static final RunicWardingPerk THREAD_RUNIC_WARDING = new RunicWardingPerk();
    public static final WarpWardingPerk THREAD_WARP_WARDING = new WarpWardingPerk();

    public static final Perk THREAD_AURA_SIPHONING = new Perk(ArsThaumaturgia.id("thread_aura_siphoning")) {
        @Override
        public String getLangName() {
            return "Aura Siphoning";
        }

        @Override
        public String getLangDescription() {
            return "Standing in healthy chunk Aura boosts Ars Mana regeneration (+15% / +25% / +40% by slot tier).";
        }
    };

    public static void registerAll() {
        PerkRegistry.registerPerk(THREAD_REVEALING);
        PerkRegistry.registerPerk(THREAD_RUNIC_WARDING);
        PerkRegistry.registerPerk(THREAD_WARP_WARDING);
        PerkRegistry.registerPerk(THREAD_AURA_SIPHONING);
    }

    public static int bestTierFor(LivingEntity entity, Perk perk) {
        if (!ATFeatures.THREADS.on()) return 0;
        int best = 0;
        for (PerkInstance inst : PerkUtil.getPerksFromLiving(entity)) {
            if (inst.getPerk().equals(perk)) {
                best = Math.max(best, inst.getSlot().value());
            }
        }
        return best;
    }

    public static int revealingVisDiscount(LivingEntity entity) {
        return switch (bestTierFor(entity, THREAD_REVEALING)) {
            case 1 -> 5;
            case 2 -> 8;
            case 3 -> 12;
            default -> 0;
        };
    }

    public static double auraSiphonMultiplier(LivingEntity entity) {
        return switch (bestTierFor(entity, THREAD_AURA_SIPHONING)) {
            case 1 -> 0.15;
            case 2 -> 0.25;
            case 3 -> 0.40;
            default -> 0.0;
        };
    }

    public static final class RunicWardingPerk extends Perk implements ITickablePerk {
        public RunicWardingPerk() {
            super(ArsThaumaturgia.id("thread_runic_warding"));
        }

        @Override
        public String getLangName() {
            return "Runic Warding";
        }

        @Override
        public String getLangDescription() {
            return "Weaves Runic Shielding charges that recharge directly from your Ars Mana.";
        }

        @Override
        public void tick(ItemStack stack, Level level, LivingEntity entity, PerkInstance instance) {
            if (level.isClientSide || entity.tickCount % 100 != 0) return;
            int tier = instance.getSlot().value();
            int amplifier = Math.max(0, tier - 1);
            float targetAbsorb = (amplifier + 1) * 4.0f;
            // A full shield is renewed when it would end before the next check.
            MobEffectInstance shield = entity.getEffect(MobEffects.ABSORPTION);
            boolean ending = shield != null && shield.getAmplifier() == amplifier && shield.endsWithin(100);
            if (entity.getAbsorptionAmount() >= targetAbsorb && !ending) return;

            IManaCap mana = CapabilityRegistry.getMana(entity);
            if (mana != null && mana.getCurrentMana() >= 40.0) {
                mana.removeMana(40.0);
                entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 395, amplifier, true, false));
                if (level instanceof ServerLevel sl) {
                    ATFx.spawnAuraRing(sl, entity.blockPosition(), ATFx.BRASS_GOLD, 6, 0.7, 1.0);
                }
            }
        }
    }

    public static final class WarpWardingPerk extends Perk implements ITickablePerk {
        public WarpWardingPerk() {
            super(ArsThaumaturgia.id("thread_warp_warding"));
        }

        @Override
        public String getLangName() {
            return "Warp Warding";
        }

        @Override
        public String getLangDescription() {
            return "Steadily calms Temporary Warp and converts dispelled Warp into brief Mana surges at Tier 3.";
        }

        @Override
        public void tick(ItemStack stack, Level level, LivingEntity entity, PerkInstance instance) {
            if (!(entity instanceof ServerPlayer sp) || level.isClientSide) return;
            int tier = instance.getSlot().value();
            int interval = tier >= 3 ? 160 : 260;
            if (sp.tickCount % interval != 0) return;

            var warp = WarpHelper.getWarp(sp);
            if (warp != null && warp.get(WarpType.TEMPORARY) > 0) {
                WarpHelper.addWarp(sp, -1, WarpType.TEMPORARY);
                if (tier >= 3) {
                    IManaCap mana = CapabilityRegistry.getMana(sp);
                    if (mana != null) mana.addMana(25.0);
                }
            }
        }
    }

    private ATPerks() {}
}
