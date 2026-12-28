package com.arsthaumaturgia.weapon.bow;

import com.arsthaumaturgia.piece.PieceData;
import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

import java.util.Locale;

/** What a charged arrow of the Antler Bow does to the creature it hits. The numbers are under {@code wildroot_bow} in the server config. */
public enum ArrowElement implements StringRepresentable {
    FIRE {
        @Override
        void strike(LivingEntity target) {
            target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), ticks()));
        }
    },
    WATER {
        @Override
        void strike(LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks(), 1));
        }
    },
    EARTH {
        @Override
        void strike(LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks()));
        }
    },
    AIR {
        @Override
        void strike(LivingEntity target) {
            target.push(0, PieceData.number("wildroot_bow.air_lift"), 0);
            target.hurtMarked = true;
        }
    };

    public static final Codec<ArrowElement> CODEC = StringRepresentable.fromEnum(ArrowElement::values);

    abstract void strike(LivingEntity target);

    private static int ticks() {
        return PieceData.whole("wildroot_bow.effect_ticks");
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
