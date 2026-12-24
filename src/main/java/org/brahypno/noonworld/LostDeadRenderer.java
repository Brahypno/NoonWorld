package org.brahypno.noonworld;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import static org.brahypno.noonworld.LostDead.Phase.*;

final class LostDeadRenderer extends MobRenderer<LostDead,LostDeadRenderer.Body> {
    private static final ResourceLocation SKIN=WoodData.id("textures/entity/lost_dead.png");
    LostDeadRenderer(EntityRendererProvider.Context ctx) { super(ctx,new Body(),.18f); }
    @Override public ResourceLocation getTextureLocation(LostDead mob) { return SKIN; }

    static final class Body extends EntityModel<LostDead> {
        final ModelPart root;
        private float opacity;
        Body() {
            super(RenderType::entityTranslucent);
            var mesh=new MeshDefinition();
            var torso=mesh.getRoot().addOrReplaceChild("body",CubeListBuilder.create()
                    .texOffs(16,16).addBox(-4,0,-2,8,12,4),PartPose.ZERO);
            torso.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,0)
                    .addBox(-4,-8,-4,8,8,8),PartPose.offset(0,0,-1));
            for (int s:new int[]{-1,1}) {
                torso.addOrReplaceChild("arm"+s,CubeListBuilder.create().texOffs(40,16)
                        .addBox(-1.5f,-2,-2,3,13,4),PartPose.offset(s*5.5f,2,0));
                torso.addOrReplaceChild("leg"+s,CubeListBuilder.create().texOffs(0,16)
                        .addBox(-2,0,-2,4,12,4),PartPose.offset(2*s,12,0));
                torso.addOrReplaceChild("hem"+s,CubeListBuilder.create().texOffs(s<0?0:22,32)
                        .addBox(-2,0,-2.5f,4,s<0?7:9,5),PartPose.offset(s*2.1f,9,0));
            }
            torso.addOrReplaceChild("hood",CubeListBuilder.create().texOffs(0,46)
                    .addBox(-5,0,0,10,14,1),PartPose.offset(0,0,2.2f));
            root=LayerDefinition.create(mesh,64,64).bakeRoot().getChild("body");
        }
        @Override public void setupAnim(LostDead mob,float walk,float amount,float age,float yaw,float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            var phase=mob.phase();
            float time=Math.max(0,age-mob.changed);
            opacity=switch(phase) {
                case PATROL,READ,RETURN -> .47f+.07f*Mth.sin(age*.13f);
                default -> .94f;
            };
            float reach=switch(phase) {
                case RAISE -> Math.min(1,time/13);
                case DASH -> 1;
                case RECOVER -> Math.max(0,1-time/9);
                default -> 0;
            };
            float lean=phase==DASH?.54f:phase==RECOVER?.35f*Math.max(0,1-time/22):.11f;
            root.xRot=-lean;
            root.z=12*Mth.sin(lean);
            root.y=12*(1-Mth.cos(lean));
            var head=root.getChild("head");
            head.yRot=yaw*Mth.DEG_TO_RAD;
            head.xRot=lean+(phase==READ?-.18f:.12f)+pitch*Mth.DEG_TO_RAD;
            head.zRot=phase==READ?.27f:.06f;
            root.getChild("hood").xRot=.12f+lean+.06f*Mth.sin(age*.12f);
            for (int s:new int[]{-1,1}) {
                float stride=s*Mth.cos(walk*.66f)*amount;
                var arm=root.getChild("arm"+s);
                arm.xRot=lean-.24f-.54f*stride-reach*(phase==RAISE?1.96f:1.36f);
                arm.zRot=-s*(.09f+.17f*reach);
                root.getChild("leg"+s).xRot=lean+stride*1.15f;
                root.getChild("hem"+s).xRot=lean+.07f+stride*.82f;
            }
        }
        @Override public void renderToBuffer(PoseStack pose,VertexConsumer vertices,int light,int overlay,
                                              float r,float g,float b,float a) {
            root.render(pose,vertices,light,overlay,r,g,b,a*opacity);
        }
    }
}
