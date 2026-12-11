package com.arsthaumaturgia.client.gen;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Written by tools/bossmodels/sourcestone_bulwark.py from the same spec that paints the texture. Edit the spec, not this file. */
public final class SourcestoneBulwarkLayer {
    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
            .texOffs(49, 63).addBox(-6F, -4F, -4F, 12F, 4F, 8F, new CubeDeformation(0F))
            .texOffs(54, 0).addBox(-10F, -18F, -6F, 20F, 14F, 12F, new CubeDeformation(0F))
            .texOffs(31, 76).addBox(-7F, -3F, -4.5F, 14F, 1F, 9F, new CubeDeformation(0F))
            .texOffs(0, 63).addBox(-7F, -19F, -5F, 14F, 2F, 10F, new CubeDeformation(0F))
            .texOffs(98, 88).addBox(-2F, -15F, -6.5F, 4F, 4F, 1F, new CubeDeformation(0F))
            .texOffs(109, 88).addBox(-1F, -14F, -7F, 2F, 2F, 1F, new CubeDeformation(0F))
            .texOffs(99, 48).addBox(-3F, -15F, 4F, 6F, 8F, 5F, new CubeDeformation(0F))
            .texOffs(78, 76).addBox(-3.5F, -16F, 3.5F, 7F, 1F, 6F, new CubeDeformation(0F))
            .texOffs(0, 88).addBox(-3.5F, -7F, 3.5F, 7F, 1F, 6F, new CubeDeformation(0F)), PartPose.offset(0F, 10F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
            .texOffs(50, 30).addBox(-4F, -8F, -4.5F, 8F, 8F, 8F, new CubeDeformation(0F))
            .texOffs(0, 96).addBox(-4.5F, -6F, -5F, 9F, 1F, 1F, new CubeDeformation(0F))
            .texOffs(21, 96).addBox(-3F, -5F, -5F, 2F, 1F, 1F, new CubeDeformation(0F))
            .texOffs(28, 96).addBox(1F, -5F, -5F, 2F, 1F, 1F, new CubeDeformation(0F))
            .texOffs(77, 88).addBox(-2.5F, -9F, -3F, 5F, 1F, 5F, new CubeDeformation(0F)), PartPose.offset(0F, -18F, -1F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3F, -2F, -3.5F, 6F, 22F, 7F, new CubeDeformation(0F))
            .texOffs(37, 48).addBox(-3.5F, 20F, -4F, 7F, 6F, 8F, new CubeDeformation(0F))
            .texOffs(83, 30).addBox(-4.5F, -4F, -4.5F, 9F, 5F, 9F, new CubeDeformation(0F))
            .texOffs(27, 88).addBox(-3F, -5F, -3F, 6F, 1F, 6F, new CubeDeformation(0F)), PartPose.offset(-12.5F, -15F, 0F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
            .texOffs(0, 30).addBox(-3F, 0F, -3F, 6F, 11F, 6F, new CubeDeformation(0F))
            .texOffs(90, 63).addBox(-3.5F, 11F, -4.5F, 7F, 3F, 8F, new CubeDeformation(0F)), PartPose.offset(-4.5F, 10F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
            .texOffs(27, 0).addBox(-3F, -2F, -3.5F, 6F, 22F, 7F, new CubeDeformation(0F))
            .texOffs(68, 48).addBox(-3.5F, 20F, -4F, 7F, 6F, 8F, new CubeDeformation(0F))
            .texOffs(0, 48).addBox(-4.5F, -4F, -4.5F, 9F, 5F, 9F, new CubeDeformation(0F))
            .texOffs(52, 88).addBox(-3F, -5F, -3F, 6F, 1F, 6F, new CubeDeformation(0F)), PartPose.offset(12.5F, -15F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
            .texOffs(25, 30).addBox(-3F, 0F, -3F, 6F, 11F, 6F, new CubeDeformation(0F))
            .texOffs(0, 76).addBox(-3.5F, 11F, -4.5F, 7F, 3F, 8F, new CubeDeformation(0F)), PartPose.offset(4.5F, 10F, 0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private SourcestoneBulwarkLayer() {
    }
}
