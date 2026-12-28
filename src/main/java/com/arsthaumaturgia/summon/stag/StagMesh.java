package com.arsthaumaturgia.summon.stag;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** The boxes of the Stag. Every bone of {@link StagMotion#BONES} is a part of the same name. */
final class StagMesh {
    private StagMesh() {}

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition mid = root.addOrReplaceChild("mid", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-6.5F, -7.5F, -7.5F, 13, 14, 17)
                .texOffs(114, 31).addBox(-7.5F, -9.1F, -5.5F, 15, 9, 13)
                .texOffs(208, 58).addBox(-7, -8, -0.5F, 14, 15, 3)
                .texOffs(133, 53).addBox(-5, -11, -5, 10, 2, 12)
                .texOffs(60, 103).addBox(-3, -13.5F, -5.5F, 6, 4, 2)
                .texOffs(113, 97).addBox(-6, -14.5F, 5.5F, 12, 5, 2)
                .texOffs(91, 104).addBox(-6, -15.5F, 5.5F, 12, 1, 2)
                .texOffs(81, 89).addBox(8.4F, -7, -3.5F, 0, 14, 5)
                .texOffs(81, 89).addBox(-8.4F, -7, -3.5F, 0, 14, 5),
                PartPose.offset(0, -13, 4));
        PartDefinition front = mid.addOrReplaceChild("front", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8.5F, -9, -14.5F, 17, 20, 15),
                PartPose.offset(0, -1, -7));
        turned(front, "front_0", 133, 67, -6, -7, -1.5F, 12, 14, 3, 0, 3, -15.5F, 0.0698F, 0, 0);
        turned(front, "front_1", 114, 31, -2.5F, -5, 0, 5, 10, 0, 4.106F, 13.4355F, -14.0774F, -0.1047F, 0, 3.0194F);
        turned(front, "front_2", 141, 96, -3.5F, -6.5F, 0, 7, 13, 0, 0, 14.9644F, -14.4206F, -0.1047F, 0, 3.1416F);
        turned(front, "front_3", 114, 31, -2.5F, -5, 0, 5, 10, 0, -4.106F, 13.4355F, -14.0774F, -0.1047F, 0, -3.0194F);
        turned(front, "front_4", 101, 53, -1.5F, -5.5F, -6.5F, 3, 11, 13, 9.6F, -4, -7, 0, 0, 0.2443F);
        turned(front, "front_5", 212, 101, -3.5F, -5.5F, 0, 7, 11, 0, 10.2297F, -11.849F, 1.2371F, -0.4189F, 0, 0.6981F);
        turned(front, "front_6", 101, 53, -1.5F, -5.5F, -6.5F, 3, 11, 13, -9.6F, -4, -7, 0, 0, -0.2443F);
        turned(front, "front_7", 212, 101, -3.5F, -5.5F, 0, 7, 11, 0, -10.2297F, -11.849F, 1.2371F, -0.4189F, 0, -0.6981F);
        PartDefinition rear = mid.addOrReplaceChild("rear", CubeListBuilder.create()
                .texOffs(124, 0).addBox(-8, -8, -1, 16, 17, 14),
                PartPose.offset(0, -1, 8));
        turned(rear, "rear_0", 214, 89, -2.5F, -3.5F, -2.5F, 5, 7, 5, 4.1035F, -9.414F, 3.2414F, -0.0967F, 0, 0.245F);
        turned(rear, "rear_1", 49, 35, -1.5F, -1.5F, -1.5F, 3, 3, 3, 5.3105F, -14.2421F, 3.7242F, -0.0967F, 0, 0.245F);
        turned(rear, "rear_2", 98, 77, -2.5F, -4.5F, -2.5F, 5, 9, 5, -3.7306F, -10.3207F, 6.8302F, -0.2395F, 0, -0.2166F);
        turned(rear, "rear_3", 49, 35, -1.5F, -1.5F, -1.5F, 3, 3, 3, -4.9829F, -16.0133F, 8.2533F, -0.2395F, 0, -0.2166F);
        turned(rear, "rear_4", 197, 34, -2, -2.5F, -2, 4, 5, 4, 2.7641F, -8.3207F, 10.6603F, -0.4558F, 0, 0.1974F);
        turned(rear, "rear_5", 55, 41, -1, -1.5F, -1, 2, 3, 2, 3.4685F, -11.8425F, 12.4212F, -0.4558F, 0, 0.1974F);
        turned(rear, "rear_6", 212, 101, -3.5F, -5.5F, 0, 7, 11, 0, 9.0394F, -10.5241F, 10.75F, -0.5236F, 0, 1.0123F);
        turned(rear, "rear_7", 212, 101, -3.5F, -5.5F, 0, 7, 11, 0, -9.0394F, -10.5241F, 10.75F, -0.5236F, 0, -1.0123F);
        PartDefinition tail = rear.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(157, 31).addBox(-3, -2, -1, 6, 7, 5),
                PartPose.offset(0, -6, 13));
        turned(tail, "tail_0", 0, 0, -3.5F, -7, 0, 7, 14, 0, 0.3436F, 9.6436F, 1.5446F, 0.2094F, 0, -2.8972F);
        turned(tail, "tail_1", 242, 58, -3.5F, -8.5F, 0, 7, 17, 0, 0, 11.3143F, 1.2328F, 0.2094F, 0, 3.1416F);
        turned(tail, "tail_2", 0, 0, -3.5F, -7, 0, 7, 14, 0, -0.3436F, 9.6436F, 1.5446F, 0.2094F, 0, 2.8972F);
        PartDefinition neck = front.addOrReplaceChild("neck", CubeListBuilder.create(), PartPose.offset(0, -4, -12));
        turned(neck, "neck_0", 184, 0, -6.5F, -10.5F, -6.5F, 13, 21, 13, 0, -3.5F, -2.5F, 0.6055F, 0, 0);
        turned(neck, "neck_1", 0, 56, -4.5F, -4.5F, -3.5F, 9, 9, 7, 0, -5, 3.5F, 0.5585F, 0, 0);
        turned(neck, "neck_2", 198, 101, -3.5F, -6, 0, 7, 12, 0, 5.5903F, -1.9581F, 11.3108F, -1.7453F, 0.4538F, 0);
        turned(neck, "neck_3", 198, 101, -3.5F, -6, 0, 7, 12, 0, -5.5903F, -1.9581F, 11.3108F, -1.7453F, -0.4538F, 0);
        PartDefinition neck2 = neck.addOrReplaceChild("neck2", CubeListBuilder.create(), PartPose.offset(0, -10, -7));
        turned(neck2, "neck2_0", 208, 34, -5, -7, -5, 10, 14, 10, 0, -5, -2.5F, 0.4636F, 0, 0);
        turned(neck2, "neck2_1", 49, 0, -4, -4.5F, -3, 8, 9, 6, 0, -6, 3, 0.4538F, 0, 0);
        turned(neck2, "neck2_2", 198, 101, -3.5F, -6, 0, 7, 12, 0, 5.6202F, -2.4771F, 10.3722F, -1.6581F, 0.4538F, 0);
        turned(neck2, "neck2_3", 198, 101, -3.5F, -6, 0, 7, 12, 0, -5.6202F, -2.4771F, 10.3722F, -1.6581F, -0.4538F, 0);
        turned(neck2, "neck2_4", 198, 101, -3.5F, -6, 0, 7, 12, 0, 5.3224F, -12.8168F, 8.7615F, -1.0821F, 0.4538F, 0);
        turned(neck2, "neck2_5", 198, 101, -3.5F, -6, 0, 7, 12, 0, -5.3224F, -12.8168F, 8.7615F, -1.0821F, -0.4538F, 0);
        PartDefinition head = neck2.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 35).addBox(-4.5F, -6, -9.5F, 9, 10, 11)
                .texOffs(175, 82).addBox(-1.5F, -6.8F, -10.9F, 3, 2, 9)
                .texOffs(128, 0).addBox(3.95F, -3.4F, -8.5F, 1, 3, 4)
                .texOffs(128, 0).addBox(-4.95F, -3.4F, -8.5F, 1, 3, 4),
                PartPose.offset(0, -9, -5));
        turned(head, "head_0", 170, 0, -3.5F, -3.5F, -3, 7, 7, 6, 0, 0.1F, -11.8F, -0.1571F, 0, 0);
        turned(head, "head_1", 225, 76, -2.5F, -2.5F, -4, 5, 5, 8, 0, 1.3F, -18.2F, -0.1571F, 0, 0);
        turned(head, "head_2", 183, 104, -2, -1.5F, -1, 4, 3, 2, 0, 1.3F, -22.6F, -0.1571F, 0, 0);
        turned(head, "head_3", 120, 53, -1.5F, -1, -4.5F, 3, 2, 9, 0, 4.2F, -16.5F, -0.1571F, 0, 0);
        turned(head, "head_4", 237, 101, -3, -3, -0.5F, 6, 6, 1, 0, 0.8F, -15, -0.1571F, 0, 0);
        turned(head, "head_5", 163, 67, -2, -2, -1, 4, 4, 2, 0, -3, -10.2F, 0, 0, 0.7854F);
        turned(head, "head_6", 71, 0, -1.5F, -1.5F, -1, 3, 3, 2, 0, -3, -11, 0, 0, 0.7854F);
        turned(head, "head_7", 226, 101, -1, -0.5F, -3.5F, 2, 1, 7, 4.6F, -3.9F, -6.3F, 0.1396F, 0, 0);
        turned(head, "head_8", 226, 101, -1, -0.5F, -3.5F, 2, 1, 7, -4.6F, -3.9F, -6.3F, 0.1396F, 0, 0);
        turned(head, "head_9", 193, 65, -2, -2.5F, -1.5F, 4, 5, 3, 0, 2, -9, -0.1745F, 0, 0);
        PartDefinition ear0 = head.addOrReplaceChild("ear0", CubeListBuilder.create(), PartPose.offset(4.4F, -4.4F, -1));
        turned(ear0, "ear0_0", 223, 0, -3, -6, 0, 6, 12, 0, 0, -5.8689F, 1.2475F, -0.2094F, 0, 0);
        PartDefinition ear1 = head.addOrReplaceChild("ear1", CubeListBuilder.create(), PartPose.offset(-4.4F, -4.4F, -1));
        turned(ear1, "ear1_0", 223, 0, -3, -6, 0, 6, 12, 0, 0, -5.8689F, 1.2475F, -0.2094F, 0, 0);
        PartDefinition antler0 = head.addOrReplaceChild("antler0", CubeListBuilder.create()
                .texOffs(0, 72).addBox(14.5F, -25.5F, -1, 9, 7, 8)
                .texOffs(62, 56).addBox(6, -38, -6.5F, 10, 8, 9)
                .texOffs(107, 0).addBox(8.5F, -15, 0.5F, 7, 6, 7),
                PartPose.offset(3, -5, -1));
        turned(antler0, "antler0_0", 236, 0, -2.5F, -8.5F, -2.5F, 5, 17, 5, 4.75F, -3.5F, 0.5F, -0.0763F, 0, 0.8124F);
        turned(antler0, "antler0_1", 78, 73, -2.5F, -8, -2.5F, 5, 16, 5, 12.75F, -13.5F, 0.5F, 0.0781F, 0, 0.5337F);
        turned(antler0, "antler0_2", 238, 22, -2, -8, -2, 4, 16, 4, 14.5F, -25, -1, 0.1603F, 0, -0.245F);
        turned(antler0, "antler0_3", 36, 99, -1.5F, -6, -1.5F, 3, 12, 3, 10.5F, -35.5F, -2.5F, 0.0968F, 0, -0.5071F);
        turned(antler0, "antler0_4", 193, 76, -4, -2, -4, 8, 4, 8, 9.4924F, -8.6611F, 0.7667F, -0.0077F, 0, 0.6887F);
        turned(antler0, "antler0_5", 34, 75, -2, -7, -2, 4, 14, 4, 14.75F, -9.5F, -2, 0.5024F, 0, 1.2925F);
        turned(antler0, "antler0_6", 48, 100, -1.5F, -5.5F, -1.5F, 3, 11, 3, 22, -14.5F, -6.5F, 0.3562F, 0, 0.5191F);
        turned(antler0, "antler0_7", 20, 89, -2, -6, -2, 4, 12, 4, 20.5F, -21.5F, 0.5F, -0.0968F, 0, 1.0637F);
        turned(antler0, "antler0_8", 0, 100, -1.5F, -6, -1.5F, 3, 12, 3, 26.5F, -28.5F, 1.5F, -0.105F, 0, 0.3218F);
        turned(antler0, "antler0_9", 156, 81, -3.5F, -1.5F, -3.5F, 7, 3, 7, 24.2762F, -18.9206F, -8.2762F, 0.2798F, 0, 0.2915F);
        turned(antler0, "antler0_10", 234, 89, -2.5F, -3.5F, -2.5F, 5, 7, 5, 25.5189F, -23.0632F, -9.5189F, 0.2798F, 0, 0.2915F);
        turned(antler0, "antler0_11", 243, 75, -1.5F, -1.5F, -1.5F, 3, 3, 3, 26.8998F, -27.666F, -10.8998F, 0.2798F, 0, 0.2915F);
        turned(antler0, "antler0_12", 49, 0, -0.5F, -1, -0.5F, 1, 2, 1, 27.5902F, -29.9675F, -11.5902F, 0.2798F, 0, 0.2915F);
        turned(antler0, "antler0_13", 156, 81, -3.5F, -1.5F, -3.5F, 7, 3, 7, 28.1191F, -33.9929F, 2, 0, 0, 0.1194F);
        turned(antler0, "antler0_14", 0, 87, -2.5F, -4, -2.5F, 5, 8, 5, 28.7149F, -38.9573F, 2, 0, 0, 0.1194F);
        turned(antler0, "antler0_15", 116, 104, -1.5F, -1.5F, -1.5F, 3, 3, 3, 29.3702F, -44.4181F, 2, 0, 0, 0.1194F);
        turned(antler0, "antler0_16", 107, 0, -0.5F, -1, -0.5F, 1, 2, 1, 29.668F, -46.9003F, 2, 0, 0, 0.1194F);
        turned(antler0, "antler0_17", 91, 56, -3, -2, -2.5F, 6, 4, 5, 21.5F, -25.1F, 4.7F, 0, 0.1571F, 0);
        turned(antler0, "antler0_18", 29, 35, -3.5F, -2.5F, -3, 7, 5, 6, 8.5F, -37.6F, -0.3F, 0, 0.1571F, 0);
        turned(antler0, "antler0_19", 217, 76, -2, -1.5F, -2, 4, 3, 4, 14.5F, -14.6F, 5.7F, 0, 0.1571F, 0);
        turned(antler0, "antler0_20", 198, 101, -3.5F, -6, 0, 7, 12, 0, 13.4404F, -42.4813F, -2, 0, 0, 0.4189F);
        turned(antler0, "antler0_21", 198, 101, -3.5F, -6, 0, 7, 12, 0, 4.5288F, -39.4429F, 1.0521F, -0.3491F, 0, -0.6632F);
        turned(antler0, "antler0_22", 198, 101, -3.5F, -6, 0, 7, 12, 0, 19.821F, -29.6562F, 7.694F, -0.6632F, 0, 0.1745F);
        turned(antler0, "antler0_23", 198, 101, -3.5F, -6, 0, 7, 12, 0, 12.3563F, -10.9791F, 11.9088F, -1.3963F, 0, 0.3491F);
        PartDefinition antler1 = head.addOrReplaceChild("antler1", CubeListBuilder.create()
                .texOffs(0, 72).addBox(-23.5F, -25.5F, -1, 9, 7, 8)
                .texOffs(62, 56).addBox(-16, -38, -6.5F, 10, 8, 9)
                .texOffs(107, 0).addBox(-15.5F, -15, 0.5F, 7, 6, 7),
                PartPose.offset(-3, -5, -1));
        turned(antler1, "antler1_0", 236, 0, -2.5F, -8.5F, -2.5F, 5, 17, 5, -4.75F, -3.5F, 0.5F, -0.0763F, 0, -0.8124F);
        turned(antler1, "antler1_1", 78, 73, -2.5F, -8, -2.5F, 5, 16, 5, -12.75F, -13.5F, 0.5F, 0.0781F, 0, -0.5337F);
        turned(antler1, "antler1_2", 238, 22, -2, -8, -2, 4, 16, 4, -14.5F, -25, -1, 0.1603F, 0, 0.245F);
        turned(antler1, "antler1_3", 36, 99, -1.5F, -6, -1.5F, 3, 12, 3, -10.5F, -35.5F, -2.5F, 0.0968F, 0, 0.5071F);
        turned(antler1, "antler1_4", 193, 76, -4, -2, -4, 8, 4, 8, -9.4924F, -8.6611F, 0.7667F, -0.0077F, 0, -0.6887F);
        turned(antler1, "antler1_5", 34, 75, -2, -7, -2, 4, 14, 4, -14.75F, -9.5F, -2, 0.5024F, 0, -1.2925F);
        turned(antler1, "antler1_6", 48, 100, -1.5F, -5.5F, -1.5F, 3, 11, 3, -22, -14.5F, -6.5F, 0.3562F, 0, -0.5191F);
        turned(antler1, "antler1_7", 20, 89, -2, -6, -2, 4, 12, 4, -20.5F, -21.5F, 0.5F, -0.0968F, 0, -1.0637F);
        turned(antler1, "antler1_8", 0, 100, -1.5F, -6, -1.5F, 3, 12, 3, -26.5F, -28.5F, 1.5F, -0.105F, 0, -0.3218F);
        turned(antler1, "antler1_9", 156, 81, -3.5F, -1.5F, -3.5F, 7, 3, 7, -24.2762F, -18.9206F, -8.2762F, 0.2798F, 0, -0.2915F);
        turned(antler1, "antler1_10", 93, 91, -2.5F, -3.5F, -2.5F, 5, 7, 5, -25.5189F, -23.0632F, -9.5189F, 0.2798F, 0, -0.2915F);
        turned(antler1, "antler1_11", 128, 104, -1.5F, -1.5F, -1.5F, 3, 3, 3, -26.8998F, -27.666F, -10.8998F, 0.2798F, 0, -0.2915F);
        turned(antler1, "antler1_12", 128, 0, -0.5F, -1, -0.5F, 1, 2, 1, -27.5902F, -29.9675F, -11.5902F, 0.2798F, 0, -0.2915F);
        turned(antler1, "antler1_13", 156, 81, -3.5F, -1.5F, -3.5F, 7, 3, 7, -28.1191F, -33.9929F, 2, 0, 0, -0.1194F);
        turned(antler1, "antler1_14", 194, 88, -2.5F, -4, -2.5F, 5, 8, 5, -28.7149F, -38.9573F, 2, 0, 0, -0.1194F);
        turned(antler1, "antler1_15", 171, 104, -1.5F, -1.5F, -1.5F, 3, 3, 3, -29.3702F, -44.4181F, 2, 0, 0, -0.1194F);
        turned(antler1, "antler1_16", 134, 0, -0.5F, -1, -0.5F, 1, 2, 1, -29.668F, -46.9003F, 2, 0, 0, -0.1194F);
        turned(antler1, "antler1_17", 91, 56, -3, -2, -2.5F, 6, 4, 5, -21.5F, -25.1F, 4.7F, 0, -0.1571F, 0);
        turned(antler1, "antler1_18", 29, 35, -3.5F, -2.5F, -3, 7, 5, 6, -8.5F, -37.6F, -0.3F, 0, -0.1571F, 0);
        turned(antler1, "antler1_19", 217, 76, -2, -1.5F, -2, 4, 3, 4, -14.5F, -14.6F, 5.7F, 0, -0.1571F, 0);
        turned(antler1, "antler1_20", 198, 101, -3.5F, -6, 0, 7, 12, 0, -13.4404F, -42.4813F, -2, 0, 0, -0.4189F);
        turned(antler1, "antler1_21", 198, 101, -3.5F, -6, 0, 7, 12, 0, -4.5288F, -39.4429F, 1.0521F, -0.3491F, 0, 0.6632F);
        turned(antler1, "antler1_22", 198, 101, -3.5F, -6, 0, 7, 12, 0, -19.821F, -29.6562F, 7.694F, -0.6632F, 0, -0.1745F);
        turned(antler1, "antler1_23", 198, 101, -3.5F, -6, 0, 7, 12, 0, -12.3563F, -10.9791F, 11.9088F, -1.3963F, 0, -0.3491F);
        PartDefinition node = head.addOrReplaceChild("node", CubeListBuilder.create(), PartPose.offset(0, -25, -3));
        turned(node, "node_0", 169, 65, -4, -4, -4, 8, 8, 8, 0, 0, 0, 1.5708F, 0.7854F, 0.9553F);
        PartDefinition arm0 = front.addOrReplaceChild("arm0", CubeListBuilder.create(), PartPose.offset(6.2F, 2, -7));
        turned(arm0, "arm0_0", 32, 48, -3.5F, -9.5F, -4, 7, 19, 8, 0.5F, 8.5F, -0.5F, 0.0587F, 0, 3.0828F);
        PartDefinition shin0 = arm0.addOrReplaceChild("shin0", CubeListBuilder.create()
                .texOffs(134, 85).addBox(-3, -2.5F, -3, 6, 5, 6),
                PartPose.offset(1, 17, -1));
        turned(shin0, "shin0_0", 118, 80, -2, -6.5F, -2, 4, 13, 4, 0, 6.5F, 0.25F, -0.0384F, 0, 3.1416F);
        turned(shin0, "shin0_1", 0, 35, -2.5F, -4, 0, 5, 8, 0, 0, 7.7087F, 3.9984F, -2.7576F, 0, 0);
        PartDefinition hoof0 = shin0.addOrReplaceChild("hoof0", CubeListBuilder.create()
                .texOffs(57, 94).addBox(-3, -1.9F, -3, 6, 3, 6),
                PartPose.offset(0, 13, 0.5F));
        turned(hoof0, "hoof0_0", 43, 87, -1.5F, -2.5F, -3.5F, 3, 5, 7, 1.6F, 3.5F, -1, 0, -0.0698F, 0);
        turned(hoof0, "hoof0_1", 43, 87, -1.5F, -2.5F, -3.5F, 3, 5, 7, -1.6F, 3.5F, -1, 0, 0.0698F, 0);
        PartDefinition thigh0 = rear.addOrReplaceChild("thigh0", CubeListBuilder.create(), PartPose.offset(6, 1, 6));
        turned(thigh0, "thigh0_0", 170, 34, -4, -10, -5.5F, 8, 20, 11, 0.75F, 7, -1.75F, 0.2436F, 0, 3.0349F);
        PartDefinition gaskin0 = thigh0.addOrReplaceChild("gaskin0", CubeListBuilder.create(), PartPose.offset(1.5F, 14, -3.5F));
        turned(gaskin0, "gaskin0_0", 56, 73, -2.5F, -7.5F, -3, 5, 15, 6, 0, 3.5F, 4.75F, -0.9358F, 0, 3.1416F);
        PartDefinition hock0 = gaskin0.addOrReplaceChild("hock0", CubeListBuilder.create(), PartPose.offset(0, 7, 9.5F));
        turned(hock0, "hock0_0", 158, 91, -2, -5.5F, -2, 4, 11, 4, -0.15F, 5, -2.5F, 0.4635F, 0, -3.1116F);
        turned(hock0, "hock0_1", 174, 95, -3, -1.5F, -3, 6, 3, 6, 0, 0, 0.3F, -0.3491F, 0, 0);
        PartDefinition foot0 = hock0.addOrReplaceChild("foot0", CubeListBuilder.create()
                .texOffs(57, 94).addBox(-3, -1.9F, -3, 6, 3, 6),
                PartPose.offset(-0.3F, 10, -5));
        turned(foot0, "foot0_0", 43, 87, -1.5F, -2.5F, -3.5F, 3, 5, 7, 1.6F, 3.5F, -1, 0, -0.0698F, 0);
        turned(foot0, "foot0_1", 43, 87, -1.5F, -2.5F, -3.5F, 3, 5, 7, -1.6F, 3.5F, -1, 0, 0.0698F, 0);
        PartDefinition arm1 = front.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-6.2F, 2, -7));
        turned(arm1, "arm1_0", 32, 48, -3.5F, -9.5F, -4, 7, 19, 8, -0.5F, 8.5F, -0.5F, 0.0587F, 0, -3.0828F);
        PartDefinition shin1 = arm1.addOrReplaceChild("shin1", CubeListBuilder.create()
                .texOffs(134, 85).addBox(-3, -2.5F, -3, 6, 5, 6),
                PartPose.offset(-1, 17, -1));
        turned(shin1, "shin1_0", 118, 80, -2, -6.5F, -2, 4, 13, 4, 0, 6.5F, 0.25F, -0.0384F, 0, 3.1416F);
        turned(shin1, "shin1_1", 0, 35, -2.5F, -4, 0, 5, 8, 0, 0, 7.7087F, 3.9984F, -2.7576F, 0, 0);
        PartDefinition hoof1 = shin1.addOrReplaceChild("hoof1", CubeListBuilder.create()
                .texOffs(57, 94).addBox(-3, -1.9F, -3, 6, 3, 6),
                PartPose.offset(0, 13, 0.5F));
        turned(hoof1, "hoof1_0", 43, 87, -1.5F, -2.5F, -3.5F, 3, 5, 7, 1.6F, 3.5F, -1, 0, -0.0698F, 0);
        turned(hoof1, "hoof1_1", 43, 87, -1.5F, -2.5F, -3.5F, 3, 5, 7, -1.6F, 3.5F, -1, 0, 0.0698F, 0);
        PartDefinition thigh1 = rear.addOrReplaceChild("thigh1", CubeListBuilder.create(), PartPose.offset(-6, 1, 6));
        turned(thigh1, "thigh1_0", 170, 34, -4, -10, -5.5F, 8, 20, 11, -0.75F, 7, -1.75F, 0.2436F, 0, -3.0349F);
        PartDefinition gaskin1 = thigh1.addOrReplaceChild("gaskin1", CubeListBuilder.create(), PartPose.offset(-1.5F, 14, -3.5F));
        turned(gaskin1, "gaskin1_0", 56, 73, -2.5F, -7.5F, -3, 5, 15, 6, 0, 3.5F, 4.75F, -0.9358F, 0, 3.1416F);
        PartDefinition hock1 = gaskin1.addOrReplaceChild("hock1", CubeListBuilder.create(), PartPose.offset(0, 7, 9.5F));
        turned(hock1, "hock1_0", 158, 91, -2, -5.5F, -2, 4, 11, 4, 0.15F, 5, -2.5F, 0.4635F, 0, 3.1116F);
        turned(hock1, "hock1_1", 174, 95, -3, -1.5F, -3, 6, 3, 6, 0, 0, 0.3F, -0.3491F, 0, 0);
        PartDefinition foot1 = hock1.addOrReplaceChild("foot1", CubeListBuilder.create()
                .texOffs(57, 94).addBox(-3, -1.9F, -3, 6, 3, 6),
                PartPose.offset(0.3F, 10, -5));
        turned(foot1, "foot1_0", 43, 87, -1.5F, -2.5F, -3.5F, 3, 5, 7, 1.6F, 3.5F, -1, 0, -0.0698F, 0);
        turned(foot1, "foot1_1", 43, 87, -1.5F, -2.5F, -3.5F, 3, 5, 7, -1.6F, 3.5F, -1, 0, 0.0698F, 0);
        return LayerDefinition.create(mesh, 256, 128);
    }

    /** A box that stands at an angle to its bone: corner, size, place of its turning point, then the turns. */
    private static void turned(PartDefinition bone, String name, int u, int v, float x, float y, float z, float w, float h, float d, float px, float py, float pz, float rx, float ry, float rz) {
        bone.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d), PartPose.offsetAndRotation(px, py, pz, rx, ry, rz));
    }
}
