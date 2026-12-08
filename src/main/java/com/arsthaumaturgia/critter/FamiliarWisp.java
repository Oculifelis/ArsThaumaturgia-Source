package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.common.entity.familiar.FamiliarEntity;
import com.hollingsworth.arsnouveau.common.entity.familiar.FlyingFamiliarEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Wisp familiar. While bound it trims Vis costs, speeds mana regeneration and refunds a little of the other energy.
 */
public class FamiliarWisp extends FlyingFamiliarEntity {
    public static final ResourceLocation TEXTURE = ArsThaumaturgia.id("textures/entity/familiar_wisp.png");

    public FamiliarWisp(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public ResourceLocation getTexture() {
        return TEXTURE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "idle", 0, state -> state.setAndContinue(IDLE)));
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    /** True when the player has a living Wisp familiar bound to them. */
    public static boolean hasWisp(Player player) {
        if (player == null) return false;
        for (FamiliarEntity f : FamiliarEntity.FAMILIAR_SET) {
            if (f instanceof FamiliarWisp && !f.isRemoved() && player.getUUID().equals(f.getOwnerID())) return true;
        }
        return false;
    }
}
