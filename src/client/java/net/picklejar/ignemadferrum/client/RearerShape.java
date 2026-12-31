package net.picklejar.ignemadferrum.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

final class RearerShape {
    static final String[] BONES = {"body", "tail", "neck", "head", "ear_l", "ear_r", "jaw", "antler_l", "antler_r", "leg_fl", "leg_fl_lower", "leg_fr", "leg_fr_lower", "leg_bl", "leg_bl_lower", "leg_bl_foot", "leg_br", "leg_br_lower", "leg_br_foot"};

    private RearerShape() {
    }

    static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 0.0F, 8.0F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_1", CubeListBuilder.create().texOffs(48, 0).addBox(-5.0F, -6.0F, -5.5F, 10.0F, 12.0F, 11.0F),
                PartPose.offsetAndRotation(0.0F, 1.0F, -0.5F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_2", CubeListBuilder.create().texOffs(0, 52).addBox(-4.0F, -5.0F, -4.0F, 8.0F, 10.0F, 8.0F),
                PartPose.offsetAndRotation(0.0F, 1.0F, -10.0F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_3", CubeListBuilder.create().texOffs(90, 0).addBox(-4.5F, -6.5F, -5.0F, 9.0F, 13.0F, 10.0F),
                PartPose.offsetAndRotation(0.0F, 2.0F, -18.0F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_4", CubeListBuilder.create().texOffs(22, 70).addBox(-2.5F, -1.0F, -4.5F, 5.0F, 2.0F, 9.0F),
                PartPose.offsetAndRotation(0.0F, -5.0F, -17.5F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_5", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, -2.5F, -12.0F, 0.0F, 5.0F, 24.0F),
                PartPose.offsetAndRotation(0.0F, -7.0F, -9.0F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_6", CubeListBuilder.create().texOffs(52, 29).addBox(0.0F, -3.0F, -6.5F, 0.0F, 6.0F, 13.0F),
                PartPose.offsetAndRotation(0.0F, 8.5F, -14.5F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_7", CubeListBuilder.create().texOffs(32, 52).addBox(0.0F, -4.0F, -5.0F, 0.0F, 8.0F, 10.0F),
                PartPose.offsetAndRotation(4.7F, 8.5F, -18.0F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_8", CubeListBuilder.create().texOffs(78, 29).addBox(0.0F, -4.0F, -5.5F, 0.0F, 8.0F, 11.0F),
                PartPose.offsetAndRotation(5.2F, 8.0F, 0.5F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_9", CubeListBuilder.create().mirror().texOffs(32, 52).addBox(0.0F, -4.0F, -5.0F, 0.0F, 8.0F, 10.0F),
                PartPose.offsetAndRotation(-4.7F, 8.5F, -18.0F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("cube_10", CubeListBuilder.create().mirror().texOffs(78, 29).addBox(0.0F, -4.0F, -5.5F, 0.0F, 8.0F, 11.0F),
                PartPose.offsetAndRotation(-5.2F, 8.0F, 0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -3.0F, 4.0F, 0.0F, 0.0F, 0.0F));
        tail.addOrReplaceChild("cube_11", CubeListBuilder.create().texOffs(10, 70).addBox(-1.5F, -4.5F, -1.5F, 3.0F, 9.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 3.75F, 2.5F, 0.6557F, 0.0F, 0.0F));
        tail.addOrReplaceChild("cube_12", CubeListBuilder.create().texOffs(52, 52).addBox(0.0F, -4.5F, -3.0F, 0.0F, 9.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, 8.5F, 4.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition neck = body.addOrReplaceChild("neck", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 0.0F, -21.0F, 0.0F, 0.0F, 0.0F));
        neck.addOrReplaceChild("cube_13", CubeListBuilder.create().texOffs(0, 29).addBox(-2.5F, -8.0F, -3.5F, 5.0F, 16.0F, 7.0F),
                PartPose.offsetAndRotation(0.0F, -4.75F, -2.75F, 0.5779F, 0.0F, 0.0F));
        neck.addOrReplaceChild("cube_14", CubeListBuilder.create().texOffs(100, 29).addBox(0.0F, -6.5F, -3.0F, 0.0F, 13.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, -7.25F, 1.5F, 0.588F, 0.0F, 0.0F));
        neck.addOrReplaceChild("cube_15", CubeListBuilder.create().texOffs(112, 29).addBox(0.0F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -6.25F, 0.5763F, 0.0F, 0.0F));
        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -12.0F, -6.0F, 0.2443F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_16", CubeListBuilder.create().texOffs(98, 52).addBox(-2.0F, -3.0F, -4.0F, 4.0F, 6.0F, 8.0F),
                PartPose.offsetAndRotation(0.0F, -1.0F, -3.0F, 0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_17", CubeListBuilder.create().texOffs(86, 70).addBox(-1.5F, -2.0F, -3.0F, 3.0F, 4.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -10.0F, 0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_18", CubeListBuilder.create().texOffs(18, 84).addBox(-1.0F, -0.5F, -3.0F, 2.0F, 1.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, -2.5F, -9.0F, 0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_19", CubeListBuilder.create().texOffs(104, 70).addBox(-0.5F, -0.5F, -3.5F, 1.0F, 1.0F, 7.0F),
                PartPose.offsetAndRotation(2.5F, 1.0F, -2.5F, 0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_20", CubeListBuilder.create().texOffs(68, 23).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offsetAndRotation(1.1F, 3.0F, -12.4F, 0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_21", CubeListBuilder.create().mirror().texOffs(104, 70).addBox(-0.5F, -0.5F, -3.5F, 1.0F, 1.0F, 7.0F),
                PartPose.offsetAndRotation(-2.5F, 1.0F, -2.5F, 0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_22", CubeListBuilder.create().mirror().texOffs(68, 23).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offsetAndRotation(-1.1F, 3.0F, -12.4F, 0.0F, 0.0F, 0.0F));
        PartDefinition earL = head.addOrReplaceChild("ear_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.8F, -3.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        earL.addOrReplaceChild("cube_23", CubeListBuilder.create().texOffs(48, 23).addBox(-1.0F, -2.5F, -0.5F, 2.0F, 5.0F, 1.0F),
                PartPose.offsetAndRotation(2.1F, -1.0F, 0.75F, -0.3119F, 0.0F, 1.1264F));
        PartDefinition earR = head.addOrReplaceChild("ear_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.8F, -3.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        earR.addOrReplaceChild("cube_24", CubeListBuilder.create().mirror().texOffs(48, 23).addBox(-1.0F, -2.5F, -0.5F, 2.0F, 5.0F, 1.0F),
                PartPose.offsetAndRotation(-2.1F, -1.0F, 0.75F, -0.3119F, 0.0F, -1.1264F));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 2.5F, -1.0F, 0.0F, 0.0F, 0.0F));
        jaw.addOrReplaceChild("cube_25", CubeListBuilder.create().texOffs(50, 70).addBox(-2.5F, -2.0F, -3.5F, 5.0F, 4.0F, 7.0F),
                PartPose.offsetAndRotation(0.0F, 2.0F, -2.0F, 0.0F, 0.0F, 0.0F));
        jaw.addOrReplaceChild("cube_26", CubeListBuilder.create().texOffs(0, 84).addBox(-1.5F, -1.0F, -3.0F, 3.0F, 2.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, 1.0F, -8.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition antlerL = head.addOrReplaceChild("antler_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.3F, -4.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        antlerL.addOrReplaceChild("cube_27", CubeListBuilder.create().texOffs(122, 40).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F),
                PartPose.offsetAndRotation(1.15F, -2.5F, 1.25F, -0.3711F, 0.0F, 0.366F));
        antlerL.addOrReplaceChild("cube_28", CubeListBuilder.create().texOffs(122, 62).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(3.5F, -8.25F, 3.5F, -0.3217F, 0.0F, 0.4114F));
        antlerL.addOrReplaceChild("cube_29", CubeListBuilder.create().texOffs(120, 70).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(4.8F, -14.0F, 3.5F, 0.3217F, 0.0F, 0.0333F));
        antlerL.addOrReplaceChild("cube_30", CubeListBuilder.create().texOffs(124, 70).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(2.8F, -6.75F, 0.0F, 1.0769F, 0.0F, 0.3805F));
        antlerL.addOrReplaceChild("cube_31", CubeListBuilder.create().texOffs(124, 77).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(5.6F, -13.0F, 6.5F, -0.7393F, 0.0F, 0.4229F));
        antlerL.addOrReplaceChild("cube_32", CubeListBuilder.create().texOffs(34, 84).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(0.65F, -1.0F, -2.25F, 0.9425F, 0.0F, 0.4089F));
        PartDefinition antlerR = head.addOrReplaceChild("antler_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.3F, -4.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        antlerR.addOrReplaceChild("cube_33", CubeListBuilder.create().mirror().texOffs(122, 40).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F),
                PartPose.offsetAndRotation(-1.15F, -2.5F, 1.25F, -0.3711F, 0.0F, -0.366F));
        antlerR.addOrReplaceChild("cube_34", CubeListBuilder.create().mirror().texOffs(122, 62).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(-3.5F, -8.25F, 3.5F, -0.3217F, 0.0F, -0.4114F));
        antlerR.addOrReplaceChild("cube_35", CubeListBuilder.create().mirror().texOffs(120, 70).addBox(-0.5F, -3.5F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(-4.8F, -14.0F, 3.5F, 0.3217F, 0.0F, -0.0333F));
        antlerR.addOrReplaceChild("cube_36", CubeListBuilder.create().mirror().texOffs(124, 70).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(-2.8F, -6.75F, 0.0F, 1.0769F, 0.0F, -0.3805F));
        antlerR.addOrReplaceChild("cube_37", CubeListBuilder.create().mirror().texOffs(124, 77).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(-5.6F, -13.0F, 6.5F, -0.7393F, 0.0F, -0.4229F));
        antlerR.addOrReplaceChild("cube_38", CubeListBuilder.create().mirror().texOffs(34, 84).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(-0.65F, -1.0F, -2.25F, 0.9425F, 0.0F, -0.4089F));
        PartDefinition legFl = body.addOrReplaceChild("leg_fl", CubeListBuilder.create(),
                PartPose.offsetAndRotation(3.4F, 4.0F, -19.0F, 0.0F, 0.0F, 0.0F));
        legFl.addOrReplaceChild("cube_39", CubeListBuilder.create().texOffs(64, 52).addBox(-2.0F, -5.0F, -2.5F, 4.0F, 10.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 4.0F, 0.5F, 0.1244F, 0.0F, 0.0F));
        PartDefinition legFlLower = legFl.addOrReplaceChild("leg_fl_lower", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 8.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        legFlLower.addOrReplaceChild("cube_40", CubeListBuilder.create().texOffs(0, 70).addBox(-1.0F, -5.5F, -1.5F, 2.0F, 11.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 5.0F, -0.5F, -0.0997F, 0.0F, 0.0F));
        legFlLower.addOrReplaceChild("cube_41", CubeListBuilder.create().texOffs(122, 52).addBox(-0.5F, -4.5F, -0.5F, 1.0F, 9.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, 4.75F, 1.25F, -0.1286F, 0.0F, 0.0F));
        legFlLower.addOrReplaceChild("cube_42", CubeListBuilder.create().texOffs(54, 23).addBox(-1.5F, -1.0F, -2.0F, 3.0F, 2.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, 11.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legFr = body.addOrReplaceChild("leg_fr", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-3.4F, 4.0F, -19.0F, 0.0F, 0.0F, 0.0F));
        legFr.addOrReplaceChild("cube_43", CubeListBuilder.create().mirror().texOffs(64, 52).addBox(-2.0F, -5.0F, -2.5F, 4.0F, 10.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 4.0F, 0.5F, 0.1244F, 0.0F, 0.0F));
        PartDefinition legFrLower = legFr.addOrReplaceChild("leg_fr_lower", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 8.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        legFrLower.addOrReplaceChild("cube_44", CubeListBuilder.create().mirror().texOffs(0, 70).addBox(-1.0F, -5.5F, -1.5F, 2.0F, 11.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 5.0F, -0.5F, -0.0997F, 0.0F, 0.0F));
        legFrLower.addOrReplaceChild("cube_45", CubeListBuilder.create().mirror().texOffs(122, 52).addBox(-0.5F, -4.5F, -0.5F, 1.0F, 9.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, 4.75F, 1.25F, -0.1286F, 0.0F, 0.0F));
        legFrLower.addOrReplaceChild("cube_46", CubeListBuilder.create().mirror().texOffs(54, 23).addBox(-1.5F, -1.0F, -2.0F, 3.0F, 2.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, 11.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legBl = body.addOrReplaceChild("leg_bl", CubeListBuilder.create(),
                PartPose.offsetAndRotation(4.3F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        legBl.addOrReplaceChild("cube_47", CubeListBuilder.create().texOffs(24, 29).addBox(-2.5F, -6.5F, -4.5F, 5.0F, 13.0F, 9.0F),
                PartPose.offsetAndRotation(0.0F, 5.5F, -2.0F, -0.4182F, 0.0F, 0.0F));
        PartDefinition legBlLower = legBl.addOrReplaceChild("leg_bl_lower", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 10.5F, -4.5F, 0.0F, 0.0F, 0.0F));
        legBlLower.addOrReplaceChild("cube_48", CubeListBuilder.create().texOffs(82, 52).addBox(-2.0F, -5.5F, -2.0F, 4.0F, 11.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, 2.5F, 4.25F, 0.9561F, 0.0F, 0.0F));
        legBlLower.addOrReplaceChild("cube_49", CubeListBuilder.create().texOffs(122, 29).addBox(-0.5F, -4.5F, -1.0F, 1.0F, 9.0F, 2.0F),
                PartPose.offsetAndRotation(0.0F, 1.25F, 8.55F, 0.5973F, 0.0F, 0.0F));
        PartDefinition legBlFoot = legBlLower.addOrReplaceChild("leg_bl_foot", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 5.5F, 9.0F, 0.0F, 0.0F, 0.0F));
        legBlFoot.addOrReplaceChild("cube_50", CubeListBuilder.create().texOffs(74, 70).addBox(-1.5F, -4.0F, -1.5F, 3.0F, 8.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 2.75F, -1.4F, -0.4575F, 0.0F, 0.0F));
        legBlFoot.addOrReplaceChild("cube_51", CubeListBuilder.create().texOffs(38, 84).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 2.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 7.0F, -3.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition legBr = body.addOrReplaceChild("leg_br", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-4.3F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        legBr.addOrReplaceChild("cube_52", CubeListBuilder.create().mirror().texOffs(24, 29).addBox(-2.5F, -6.5F, -4.5F, 5.0F, 13.0F, 9.0F),
                PartPose.offsetAndRotation(0.0F, 5.5F, -2.0F, -0.4182F, 0.0F, 0.0F));
        PartDefinition legBrLower = legBr.addOrReplaceChild("leg_br_lower", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 10.5F, -4.5F, 0.0F, 0.0F, 0.0F));
        legBrLower.addOrReplaceChild("cube_53", CubeListBuilder.create().mirror().texOffs(82, 52).addBox(-2.0F, -5.5F, -2.0F, 4.0F, 11.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, 2.5F, 4.25F, 0.9561F, 0.0F, 0.0F));
        legBrLower.addOrReplaceChild("cube_54", CubeListBuilder.create().mirror().texOffs(122, 29).addBox(-0.5F, -4.5F, -1.0F, 1.0F, 9.0F, 2.0F),
                PartPose.offsetAndRotation(0.0F, 1.25F, 8.55F, 0.5973F, 0.0F, 0.0F));
        PartDefinition legBrFoot = legBrLower.addOrReplaceChild("leg_br_foot", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 5.5F, 9.0F, 0.0F, 0.0F, 0.0F));
        legBrFoot.addOrReplaceChild("cube_55", CubeListBuilder.create().mirror().texOffs(74, 70).addBox(-1.5F, -4.0F, -1.5F, 3.0F, 8.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 2.75F, -1.4F, -0.4575F, 0.0F, 0.0F));
        legBrFoot.addOrReplaceChild("cube_56", CubeListBuilder.create().mirror().texOffs(38, 84).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 2.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 7.0F, -3.5F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
