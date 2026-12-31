package net.picklejar.ignemadferrum.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

final class MooseShape {
    static final String[] BONES = {"body", "tail", "neck", "head", "ear_l", "ear_r", "jaw", "antler_l", "antler_r", "leg_fl", "leg_fl_lower", "leg_fr", "leg_fr_lower", "leg_bl", "leg_bl_lower", "leg_br", "leg_br_lower"};

    private MooseShape() {
    }

    static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -4.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_1", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -7.0F, -6.5F, 12.0F, 14.0F, 13.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -6.5F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_2", CubeListBuilder.create().texOffs(50, 0).addBox(-5.0F, -6.0F, -6.5F, 10.0F, 12.0F, 13.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.5F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_3", CubeListBuilder.create().texOffs(28, 48).addBox(-4.0F, -2.0F, -5.0F, 8.0F, 4.0F, 10.0F),
                PartPose.offsetAndRotation(0.0F, -9.0F, -6.0F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_4", CubeListBuilder.create().texOffs(60, 27).addBox(0.0F, -2.0F, -6.5F, 0.0F, 4.0F, 13.0F),
                PartPose.offsetAndRotation(0.0F, -12.0F, -6.5F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_5", CubeListBuilder.create().texOffs(86, 27).addBox(0.0F, -3.0F, -4.5F, 0.0F, 6.0F, 9.0F),
                PartPose.offsetAndRotation(0.0F, 9.0F, -8.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -5.0F, 13.0F, 0.0F, 0.0F, 0.0F));
        tail.addOrReplaceChild("cube_6", CubeListBuilder.create().texOffs(96, 20).addBox(-1.0F, -2.5F, -1.0F, 2.0F, 5.0F, 2.0F),
                PartPose.offsetAndRotation(0.0F, 2.5F, 0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition neck = body.addOrReplaceChild("neck", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -2.0F, -11.0F, 0.0F, 0.0F, 0.0F));
        neck.addOrReplaceChild("cube_7", CubeListBuilder.create().texOffs(0, 27).addBox(-3.5F, -5.0F, -10.0F, 7.0F, 9.0F, 12.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.6283F, 0.0F, 0.0F));
        neck.addOrReplaceChild("cube_8", CubeListBuilder.create().texOffs(104, 27).addBox(0.0F, -8.0F, -9.0F, 0.0F, 3.0F, 11.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.6283F, 0.0F, 0.0F));
        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -8.0F, -7.0F, 0.4189F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_9", CubeListBuilder.create().texOffs(0, 48).addBox(-3.0F, -3.5F, -4.0F, 6.0F, 7.0F, 8.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -3.0F, 0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_10", CubeListBuilder.create().texOffs(0, 63).addBox(-2.0F, -3.0F, -3.5F, 4.0F, 6.0F, 7.0F),
                PartPose.offsetAndRotation(0.0F, 0.5F, -10.5F, 0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_11", CubeListBuilder.create().texOffs(34, 63).addBox(-2.5F, -3.5F, -2.0F, 5.0F, 7.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, 1.0F, -16.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition earL = head.addOrReplaceChild("ear_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.6F, -3.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        earL.addOrReplaceChild("cube_12", CubeListBuilder.create().texOffs(104, 20).addBox(-1.5F, -3.0F, -0.5F, 3.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(2.2F, -1.75F, 0.5F, -0.1761F, 0.0F, 0.8988F));
        PartDefinition earR = head.addOrReplaceChild("ear_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.6F, -3.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        earR.addOrReplaceChild("cube_13", CubeListBuilder.create().mirror().texOffs(104, 20).addBox(-1.5F, -3.0F, -0.5F, 3.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(-2.2F, -1.75F, 0.5F, -0.1761F, 0.0F, -0.8988F));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 3.5F, -3.0F, 0.0F, 0.0F, 0.0F));
        jaw.addOrReplaceChild("cube_14", CubeListBuilder.create().texOffs(64, 48).addBox(-2.0F, -1.0F, -6.0F, 4.0F, 2.0F, 12.0F),
                PartPose.offsetAndRotation(0.0F, 1.0F, -6.5F, 0.0F, 0.0F, 0.0F));
        jaw.addOrReplaceChild("cube_15", CubeListBuilder.create().texOffs(116, 63).addBox(-1.0F, -2.5F, -1.5F, 2.0F, 5.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 4.0F, -3.5F, 0.0F, 0.0F, 0.0F));
        jaw.addOrReplaceChild("cube_16", CubeListBuilder.create().texOffs(96, 48).addBox(0.0F, -4.0F, -3.0F, 0.0F, 8.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, 6.0F, -3.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition antlerL = head.addOrReplaceChild("antler_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.5F, -3.0F, -2.0F, 0.0F, 0.0F, 0.0F));
        antlerL.addOrReplaceChild("cube_17", CubeListBuilder.create().texOffs(104, 63).addBox(-1.0F, -3.5F, -1.0F, 2.0F, 7.0F, 2.0F),
                PartPose.offsetAndRotation(2.5F, -0.75F, 0.0F, 0.0F, 0.0F, 1.3258F));
        antlerL.addOrReplaceChild("cube_18", CubeListBuilder.create().texOffs(64, 63).addBox(0.0F, -0.5F, -3.0F, 11.0F, 1.0F, 9.0F),
                PartPose.offsetAndRotation(5.0F, -1.5F, 0.0F, 0.0F, 0.0F, -0.6632F));
        antlerL.addOrReplaceChild("cube_19", CubeListBuilder.create().texOffs(122, 19).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(14.739F, -9.744F, -4.25F, 0.5594F, 0.0F, 0.7278F));
        antlerL.addOrReplaceChild("cube_20", CubeListBuilder.create().texOffs(122, 10).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F),
                PartPose.offsetAndRotation(16.118F, -10.821F, -0.5F, 0.2756F, 0.0F, 0.7657F));
        antlerL.addOrReplaceChild("cube_21", CubeListBuilder.create().texOffs(0, 76).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(15.921F, -10.667F, 3.75F, -0.0759F, 0.0F, 0.7549F));
        antlerL.addOrReplaceChild("cube_22", CubeListBuilder.create().texOffs(4, 76).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(14.148F, -9.282F, 7.25F, -0.6016F, 0.0F, 0.7102F));
        antlerL.addOrReplaceChild("cube_23", CubeListBuilder.create().texOffs(122, 0).addBox(-0.5F, -4.5F, -0.5F, 1.0F, 9.0F, 1.0F),
                PartPose.offsetAndRotation(6.311F, -3.476F, -5.5F, 1.1762F, 0.0F, 0.3672F));
        antlerL.addOrReplaceChild("cube_24", CubeListBuilder.create().texOffs(112, 63).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F),
                PartPose.offsetAndRotation(9.112F, -5.982F, -5.25F, 0.888F, 0.0F, 0.4438F));
        PartDefinition antlerR = head.addOrReplaceChild("antler_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.5F, -3.0F, -2.0F, 0.0F, 0.0F, 0.0F));
        antlerR.addOrReplaceChild("cube_25", CubeListBuilder.create().mirror().texOffs(104, 63).addBox(-1.0F, -3.5F, -1.0F, 2.0F, 7.0F, 2.0F),
                PartPose.offsetAndRotation(-2.5F, -0.75F, 0.0F, 0.0F, 0.0F, -1.3258F));
        antlerR.addOrReplaceChild("cube_26", CubeListBuilder.create().mirror().texOffs(64, 63).addBox(-11.0F, -0.5F, -3.0F, 11.0F, 1.0F, 9.0F),
                PartPose.offsetAndRotation(-5.0F, -1.5F, 0.0F, 0.0F, 0.0F, 0.6632F));
        antlerR.addOrReplaceChild("cube_27", CubeListBuilder.create().mirror().texOffs(122, 19).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(-14.739F, -9.744F, -4.25F, 0.5594F, 0.0F, -0.7278F));
        antlerR.addOrReplaceChild("cube_28", CubeListBuilder.create().mirror().texOffs(122, 10).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F),
                PartPose.offsetAndRotation(-16.118F, -10.821F, -0.5F, 0.2756F, 0.0F, -0.7657F));
        antlerR.addOrReplaceChild("cube_29", CubeListBuilder.create().mirror().texOffs(0, 76).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(-15.921F, -10.667F, 3.75F, -0.0759F, 0.0F, -0.7549F));
        antlerR.addOrReplaceChild("cube_30", CubeListBuilder.create().mirror().texOffs(4, 76).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(-14.148F, -9.282F, 7.25F, -0.6016F, 0.0F, -0.7102F));
        antlerR.addOrReplaceChild("cube_31", CubeListBuilder.create().mirror().texOffs(122, 0).addBox(-0.5F, -4.5F, -0.5F, 1.0F, 9.0F, 1.0F),
                PartPose.offsetAndRotation(-6.311F, -3.476F, -5.5F, 1.1762F, 0.0F, -0.3672F));
        antlerR.addOrReplaceChild("cube_32", CubeListBuilder.create().mirror().texOffs(112, 63).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F),
                PartPose.offsetAndRotation(-9.112F, -5.982F, -5.25F, 0.888F, 0.0F, -0.4438F));
        PartDefinition legFl = body.addOrReplaceChild("leg_fl", CubeListBuilder.create(),
                PartPose.offsetAndRotation(3.9F, 4.0F, -8.0F, 0.0F, 0.0F, 0.0F));
        legFl.addOrReplaceChild("cube_33", CubeListBuilder.create().texOffs(38, 27).addBox(-2.5F, -6.5F, -3.0F, 5.0F, 13.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, 5.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legFlLower = legFl.addOrReplaceChild("leg_fl_lower", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 11.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        legFlLower.addOrReplaceChild("cube_34", CubeListBuilder.create().texOffs(8, 76).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, 0.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        legFlLower.addOrReplaceChild("cube_35", CubeListBuilder.create().texOffs(52, 63).addBox(-1.5F, -4.0F, -1.5F, 3.0F, 8.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 6.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        legFlLower.addOrReplaceChild("cube_36", CubeListBuilder.create().texOffs(104, 41).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 2.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 11.5F, -0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition legFr = body.addOrReplaceChild("leg_fr", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-3.9F, 4.0F, -8.0F, 0.0F, 0.0F, 0.0F));
        legFr.addOrReplaceChild("cube_37", CubeListBuilder.create().mirror().texOffs(38, 27).addBox(-2.5F, -6.5F, -3.0F, 5.0F, 13.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, 5.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legFrLower = legFr.addOrReplaceChild("leg_fr_lower", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 11.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        legFrLower.addOrReplaceChild("cube_38", CubeListBuilder.create().mirror().texOffs(8, 76).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, 0.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        legFrLower.addOrReplaceChild("cube_39", CubeListBuilder.create().mirror().texOffs(52, 63).addBox(-1.5F, -4.0F, -1.5F, 3.0F, 8.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 6.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        legFrLower.addOrReplaceChild("cube_40", CubeListBuilder.create().mirror().texOffs(104, 41).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 2.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 11.5F, -0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition legBl = body.addOrReplaceChild("leg_bl", CubeListBuilder.create(),
                PartPose.offsetAndRotation(3.4F, 3.0F, 8.0F, 0.0F, 0.0F, 0.0F));
        legBl.addOrReplaceChild("cube_41", CubeListBuilder.create().texOffs(96, 0).addBox(-2.5F, -6.0F, -4.0F, 5.0F, 12.0F, 8.0F),
                PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legBlLower = legBl.addOrReplaceChild("leg_bl_lower", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 9.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        legBlLower.addOrReplaceChild("cube_42", CubeListBuilder.create().texOffs(108, 48).addBox(-2.0F, -4.5F, -2.5F, 4.0F, 9.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 2.5F, 1.5F, 0.4637F, 0.0F, 0.0F));
        legBlLower.addOrReplaceChild("cube_43", CubeListBuilder.create().texOffs(22, 63).addBox(-1.5F, -5.0F, -1.5F, 3.0F, 10.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 9.5F, 2.7F, -0.1543F, 0.0F, 0.0F));
        legBlLower.addOrReplaceChild("cube_44", CubeListBuilder.create().texOffs(24, 76).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 2.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 15.0F, 1.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition legBr = body.addOrReplaceChild("leg_br", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-3.4F, 3.0F, 8.0F, 0.0F, 0.0F, 0.0F));
        legBr.addOrReplaceChild("cube_45", CubeListBuilder.create().mirror().texOffs(96, 0).addBox(-2.5F, -6.0F, -4.0F, 5.0F, 12.0F, 8.0F),
                PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legBrLower = legBr.addOrReplaceChild("leg_br_lower", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 9.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        legBrLower.addOrReplaceChild("cube_46", CubeListBuilder.create().mirror().texOffs(108, 48).addBox(-2.0F, -4.5F, -2.5F, 4.0F, 9.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 2.5F, 1.5F, 0.4637F, 0.0F, 0.0F));
        legBrLower.addOrReplaceChild("cube_47", CubeListBuilder.create().mirror().texOffs(22, 63).addBox(-1.5F, -5.0F, -1.5F, 3.0F, 10.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 9.5F, 2.7F, -0.1543F, 0.0F, 0.0F));
        legBrLower.addOrReplaceChild("cube_48", CubeListBuilder.create().mirror().texOffs(24, 76).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 2.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 15.0F, 1.5F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
