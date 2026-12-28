package com.arsthaumaturgia.client.gen;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Written by tools/art/lance_thorn.py from the same list that paints the texture. Edit the list, not this file. */
public final class LanceThornLayer {
    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition base = root.addOrReplaceChild("base", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3.5F, -4F, -3.5F, 7F, 6F, 7F)
            .texOffs(28, 0).addBox(-5F, -1F, -2F, 2F, 3F, 3F)
            .texOffs(38, 0).addBox(3F, -2F, -1F, 1F, 4F, 3F)
            .texOffs(46, 0).addBox(-1F, -2F, 3F, 3F, 4F, 1F)
            .texOffs(54, 0).addBox(-2F, -1F, -5F, 3F, 3F, 2F),
            PartPose.offsetAndRotation(1F, 0F, 0F, 0.0698F, 0.0000F, -0.2443F));
        PartDefinition mid = base.addOrReplaceChild("mid", CubeListBuilder.create()
            .texOffs(0, 13).addBox(-2.5F, -5F, -2.5F, 5F, 6F, 5F),
            PartPose.offsetAndRotation(0F, -3.5F, 0F, -0.1396F, 0.4363F, 0.2443F));
        PartDefinition neck = mid.addOrReplaceChild("neck", CubeListBuilder.create()
            .texOffs(20, 13).addBox(-1.5F, -5F, -1.5F, 3F, 6F, 3F),
            PartPose.offsetAndRotation(0F, -4.5F, 0F, 0.1047F, -0.1745F, 0.2793F));
        neck.addOrReplaceChild("point", CubeListBuilder.create()
            .texOffs(32, 13).addBox(-1F, -4F, -1F, 2F, 4F, 2F)
            .texOffs(40, 13).addBox(-0.5F, -7F, -0.5F, 1F, 3F, 1F),
            PartPose.offsetAndRotation(0F, -4.5F, 0F, -0.1047F, 0.0000F, 0.2443F));
        base.addOrReplaceChild("barb_left", CubeListBuilder.create()
            .texOffs(44, 13).addBox(-1F, -4F, -1F, 2F, 4F, 2F)
            .texOffs(52, 13).addBox(-0.5F, -7F, -0.5F, 1F, 3F, 1F),
            PartPose.offsetAndRotation(2.5F, -2F, 0F, 0.0000F, 0.2618F, 1.0821F));
        mid.addOrReplaceChild("barb_right", CubeListBuilder.create()
            .texOffs(56, 13).addBox(-1F, -3F, -1F, 2F, 3F, 2F)
            .texOffs(0, 24).addBox(-0.5F, -6F, -0.5F, 1F, 3F, 1F),
            PartPose.offsetAndRotation(-2F, -2F, 0F, 0.0000F, -0.4363F, -1.0123F));
        neck.addOrReplaceChild("barb_front", CubeListBuilder.create()
            .texOffs(4, 24).addBox(-0.5F, -4F, -0.5F, 1F, 4F, 1F),
            PartPose.offsetAndRotation(0F, -2F, -1F, 0.9599F, 0.0000F, 0.1745F));
        base.addOrReplaceChild("barb_back", CubeListBuilder.create()
            .texOffs(8, 24).addBox(-1F, -3F, -1F, 2F, 3F, 2F)
            .texOffs(16, 24).addBox(-0.5F, -5F, -0.5F, 1F, 2F, 1F),
            PartPose.offsetAndRotation(0F, -3F, 3F, -1.0123F, 0.0000F, 0.0000F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private LanceThornLayer() {}
}
