package org.brahypno.noonworld.bounds;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

final class SabreLeopardModel extends HierarchicalModel<SabreLeopard> {
    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart middle;
    private final ModelPart tip;
    private final ModelPart jaw;
    private final ModelPart[] legs = new ModelPart[4];

    SabreLeopardModel() {
        var mesh = new MeshDefinition();
        var body = mesh.getRoot();
        body.addOrReplaceChild("back", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, 3, -10, 14, 13, 24)
                .texOffs(76, 0).addBox(-8, 1, -12, 16, 14, 10)
                .texOffs(50, 38).addBox(-8.5F, .5F, -13, 17, 15, 5)
                .texOffs(0, 84).addBox(-4.5F, 9, -14, 9, 9, 2), PartPose.ZERO);
        var skull = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 38).addBox(-7, -6, -10, 14, 11, 11)
                .texOffs(94, 38).addBox(-4, 0, -14, 8, 5, 4), PartPose.offset(0, 6, -12));
        skull.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(74, 84)
                .addBox(-3, 0, -6, 6, 3, 4), PartPose.offset(0, 4, -7));
        for (int side : new int[]{-1, 1}) {
            skull.addOrReplaceChild("cheek" + side, CubeListBuilder.create()
                    .texOffs(50, 84).addBox(-1.5F, -1, -8, 3, 7, 7)
                    .texOffs(56, 62).addBox(-2 - side, -8, -4, 4, 4, 3),
                    PartPose.offset(side * 6.5F, 0, 0));
            skull.addOrReplaceChild("fang" + side, CubeListBuilder.create()
                    .texOffs(70, 62).addBox(-1, 0, -1, 2, 5, 2)
                    .texOffs(78, 62).addBox(-.5F, 5, -.4F, 1, 2, 1),
                    PartPose.offsetAndRotation(side * 3.5F, 4, -12, .09F, 0, side * .055F));
            body.addOrReplaceChild("badge" + side, CubeListBuilder.create()
                    .texOffs(24, 84).addBox(-1, -4, -5, 2, 9, 10), PartPose.offset(side * 8, 5, -8));
        }
        var base = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(84, 62)
                .addBox(-2, -2, 0, 4, 4, 9), PartPose.offset(0, 6, 13));
        var mid = base.addOrReplaceChild("middle", CubeListBuilder.create().texOffs(0, 103)
                .addBox(-1.5F, -1.5F, -1, 3, 3, 9), PartPose.offset(0, 0, 8));
        mid.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(24, 103)
                .addBox(-1.5F, -1.5F, -1, 3, 3, 9), PartPose.offset(0, 0, 7));
        for (int i = 0; i < 4; i++) {
            var leg = body.addOrReplaceChild("leg" + i, CubeListBuilder.create()
                    .texOffs(0, 62).addBox(-3, -2, -3.5F, 6, 12, 7),
                    PartPose.offset((i % 2 == 0 ? -1 : 1) * (i < 2 ? 5.15F : 4.5F), 10, i < 2 ? -7 : 10));
            leg.addOrReplaceChild("paw", CubeListBuilder.create().texOffs(26, 62)
                    .addBox(-3, 0, -5.5F, 6, 4, 9), PartPose.offset(0, 10, 0));
        }
        root = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        head = root.getChild("head");
        tail = root.getChild("tail");
        middle = tail.getChild("middle");
        tip = middle.getChild("tip");
        jaw = head.getChild("jaw");
        for (int i = 0; i < legs.length; i++) legs[i] = root.getChild("leg" + i);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(SabreLeopard cat, float stride, float speed, float age, float yaw, float pitch) {
        float rest = cat.restPose(age - cat.tickCount);
        float fold = rest * 1.32F;
        float leap = cat.onGround() ? 0 : Mth.clamp((float) cat.getDeltaMovement().y * 2 + .45F, 0, 1);
        float t = cat.strikeTime(age - cat.tickCount);
        float crouch = Mth.sin(Mth.PI * Math.min(1, t / 6));
        float bite = Mth.clamp(Math.min((t - 4) / 3, (16 - t) / 9), 0, 1);
        float swipe = Mth.clamp(Math.min(t / 5, (11 - t) / 6), 0, 1);
        jaw.xRot = .86F * Mth.clamp(Math.min(t / 4, (8 - t) / 2), 0, 1);
        float breath = .18F * Mth.sin(age * .095F);
        root.y = 10 * (1 - Mth.cos(fold)) + crouch * 1.2F - bite * 1.5F;
        root.z = crouch * 2 - bite * 7;
        root.xRot = .1F * crouch - .12F * bite;
        head.y = 6 + breath + .5F * rest;
        head.z = -12 - bite * 4;
        head.yRot = Mth.clamp(yaw, -48, 48) * Mth.DEG_TO_RAD;
        head.xRot = Mth.clamp(pitch, -25, 24) * Mth.DEG_TO_RAD + bite * .24F - crouch * .42F;
        tail.xRot = -.78F + leap * .65F + rest * .48F + bite * .38F;
        tail.yRot = Mth.sin(age * .12F) * .34F + rest * .95F;
        middle.xRot = .37F + .15F * Mth.sin(age * .13F);
        middle.yRot = .43F * Mth.sin(age * .12F - .8F) + rest * .8F;
        tip.xRot = .76F + .24F * Mth.sin(age * .13F - 1);
        tip.yRot = .52F * Mth.sin(age * .12F - 1.6F) + rest * .5F;
        float step = Mth.cos(stride * .67F) * speed * .9F * (1 - rest);
        for (int i = 0; i < legs.length; i++) {
            var leg = legs[i];
            leg.xRot = (i == 0 || i == 3 ? step : -step) + (i < 2 ? -1 : 1) * (fold + leap * .85F);
            leg.xRot -= i == 0 ? swipe * 1.8F : i == 1 ? bite * 1.35F : 0;
            leg.zRot = i == 0 ? .4F * swipe : 0;
            leg.getChild("paw").xRot = -leg.xRot * (.55F + rest * .45F);
        }
    }
}
