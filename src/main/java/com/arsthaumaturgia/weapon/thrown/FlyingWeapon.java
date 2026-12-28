package com.arsthaumaturgia.weapon.thrown;

import com.fundamentum.thrown.ThrownWeapon;
import com.fundamentum.thrown.ThrownWeaponRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a thrown weapon whose model stands upright, tip at the top. {@link ThrownWeaponRenderer} takes the tip to be in a
 * sprite's top right corner and draws the item as it looks in a frame, which turns these the wrong way and shrinks them.
 */
public class FlyingWeapon<T extends ThrownWeapon> extends EntityRenderer<T> {
    /** The size a weapon has in the hand, so it does not change as it is thrown. */
    protected static final float SIZE = 0.85F;

    private final ItemRenderer items;
    private final boolean flat;
    private final float spin;
    private final float middle;

    /**
     * @param flat   true to whirl level like a disc, false to fly tip first
     * @param spin   degrees a tick, about the weapon's own length when it flies tip first
     * @param middle the height on the model that flies along the path, in model pixels
     */
    public FlyingWeapon(EntityRendererProvider.Context context, boolean flat, float spin, float middle) {
        super(context);
        items = context.getItemRenderer();
        this.flat = flat;
        this.spin = spin;
        this.middle = middle;
    }

    /**
     * The way the weapon flies, or zero when it is not moving. The server's position can arrive after the client has moved
     * the weapon itself, and then only a small correction, often straight down, is left of the tick's movement. So a
     * movement much shorter than the weapon's speed does not count.
     */
    static Vec3 way(ThrownWeapon weapon) {
        if (weapon.isStuck()) return Vec3.ZERO;
        Vec3 move = weapon.position().subtract(weapon.xo, weapon.yo, weapon.zo), speed = weapon.getDeltaMovement();
        if (move.lengthSqr() < Math.max(1.0E-6, speed.lengthSqr() / 16)) move = speed;
        return move.lengthSqr() > 1.0E-6 ? move : Vec3.ZERO;
    }

    /** Turns the model's up onto the way the weapon flies. */
    protected void aim(T weapon, float partial, PoseStack pose) {
        Vec3 move = way(weapon);
        boolean moving = move != Vec3.ZERO;
        float turn = moving ? (float) (Mth.atan2(move.x, move.z) * Mth.RAD_TO_DEG) : weapon.getViewYRot(partial);
        float climb = moving ? (float) (Mth.atan2(move.y, move.horizontalDistance()) * Mth.RAD_TO_DEG) : weapon.getViewXRot(partial);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.mulPose(Axis.XP.rotationDegrees(90 - climb));
    }

    @Override
    public void render(T weapon, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float turned = weapon.isStuck() ? 0 : (weapon.tickCount + partial) * spin;
        pose.pushPose();
        if (flat && !weapon.isStuck()) {
            pose.mulPose(Axis.YP.rotationDegrees(turned));
            pose.mulPose(Axis.XP.rotationDegrees(90));
        } else {
            aim(weapon, partial, pose);
            pose.mulPose(Axis.YP.rotationDegrees(turned));
        }
        pose.scale(SIZE, SIZE, SIZE);
        pose.translate(0, (8 - middle) / 16, 0);
        items.renderStatic(weapon.getItem(), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, weapon.level(), weapon.getId());
        pose.popPose();
        super.render(weapon, yaw, partial, pose, buffers, light);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(T weapon) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
