package org.brahypno.noonworld;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import static org.brahypno.noonworld.HuskKind.*;
import static org.brahypno.noonworld.SproutingHusk.Phase.*;

final class HuskRenderer extends MobRenderer<SproutingHusk,HuskRenderer.Body> {
    private final ResourceLocation skin;
    HuskRenderer(EntityRendererProvider.Context ctx,HuskKind k) {
        super(ctx,new Body(k),.42f);
        skin=WoodData.id("textures/entity/"+k.id()+".png");
    }
    @Override public ResourceLocation getTextureLocation(SproutingHusk mob) { return skin; }
    @Override protected void scale(SproutingHusk mob,PoseStack pose,float partial) {
        float scale=mob.kind.height/2;
        pose.scale(scale,scale,scale);
    }

    static final class Body extends EntityModel<SproutingHusk> {
        final ModelPart root;
        Body(HuskKind k) {
            var mesh=new MeshDefinition();
            var body=mesh.getRoot().addOrReplaceChild("torso",CubeListBuilder.create()
                    .texOffs(0,16).addBox(-4,0,-2,8,12,4),PartPose.ZERO);
            var head=body.addOrReplaceChild("head",CubeListBuilder.create()
                    .texOffs(0,0).addBox(-4,-8,-4,8,8,8)
                    .texOffs(32,0).addBox(2,-8.5f,-3,4,6,6),PartPose.offset(0,0,-1));
            for (int s:new int[]{-1,1}) {
                var arm=body.addOrReplaceChild("arm"+s,CubeListBuilder.create()
                        .texOffs(24,16).addBox(-2,-2,-2,4,12,4),PartPose.offset(6*s,2,0));
                for (int n=-1;n<=1;n++) box(arm,"finger"+n,84,n,10,-1,1,n==0?3:2,1,0);
                var foot=body.addOrReplaceChild("leg"+s,CubeListBuilder.create()
                        .texOffs(40,16).addBox(-2,0,-2,4,12,4),PartPose.offset(2*s,12,0));
                box(foot,"root",0,s,8,0,2,5,3,-.35f*s);
                box(body,"heart"+s,64,1+s,3,-2.7f,1,7,1,.27f*s);
                switch(k) {
                    case VINE -> {
                        box(arm,"knot",32,0,-3,0,5,5,5,.45f*s);
                        box(arm,"loop",64,0,-4,0,4,6,3,-.65f*s);
                        box(body,"stem"+s,64,4*s,-1,3,1,6,1,-.42f*s);
                        box(body,"bell"+s,104,6*s,4,3,3,3,3,0);
                        if (s<0) {
                            box(arm,"coil",64,0,1,0,3,16,4,.13f);
                            box(arm,"lash",64,-2,14,0,2,5,2,-.42f);
                        }
                    }
                    case BUTTRESS -> {
                        box(arm,"club",0,0,3,0,6,10,6,-.1f*s);
                        box(arm,"bone",84,0,-2,0,5,8,4,-2.1f*s);
                        for (int n=0;n<3;n++) box(body,"shelf"+s+n,64,3*s,n*3,4,6,2,4,.13f*s);
                    }
                    case MIRE -> {
                        for (int n=0;n<3;n++) {
                            box(arm,"strand"+n,64,n-1,7+n,2,1,6+n,1,.17f*s);
                            box(arm,"bead"+n,104,n-2,13+2*n,2,2,2,2,0);
                        }
                        box(arm,"pad",64,0,-3,1,6,1,4,.28f*s);
                        box(body,"frill"+s,64,3*s,-1,3,5,1,5,-.15f*s);
                    }
                    case SPLINTER -> {
                        for (int n=0;n<3;n++) {
                            box(arm,"hook"+n,104,2*s,2+3*n,0,1,4,2,-.86f*s);
                            box(body,"thorn"+s+n,104,4*s,1+n,1,1,8-n,1,-2.7f*s);
                        }
                    }
                }
            }
            if (k==MIRE) {
                box(head,"moss",64,0,-9,0,10,3,9,0);
                box(head,"veil",64,-3,-7,-4,2,4,1,.2f);
            }
            if (k==SPLINTER) {
                box(head,"twig",32,3,-6,0,2,9,2,-2.7f);
                box(head,"fork",32,5,-10,0,1,5,1,-1.85f);
            }
            root=LayerDefinition.create(mesh,128,64).bakeRoot().getChild("torso");
        }

        private static void box(PartDefinition parent,String name,int u,float x,float y,float z,int w,int h,int d,float angle) {
            parent.addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,32)
                    .addBox(-w*.5f,0,-d*.5f,w,h,d),PartPose.offsetAndRotation(x,y,z,0,0,angle));
        }

        @Override public void setupAnim(SproutingHusk m,float walk,float amount,float age,float yaw,float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            var phase=m.phase();
            float time=Math.max(0,age-m.changed);
            float sunk=switch(phase) {
                case BURIED,SPENT -> 1;
                case RISING -> Math.max(0,1-time/20);
                case ROOTING -> Math.min(1,time/32);
                default -> 0;
            };
            boolean wind=phase==WINDUP && !m.claw();
            boolean strike=phase==STRIKE || phase==SNARED;
            float raise=wind?Math.min(1,time/14):0;
            root.y=sunk*(m.kind==MIRE?22:18);
            root.xRot=-.08f-.24f*sunk;
            if (m.kind==SPLINTER && wind) root.yRot=.5f*raise;
            var head=root.getChild("head");
            head.zRot=.17f;
            head.xRot=.12f+.45f*sunk;
            head.yRot=yaw*Mth.DEG_TO_RAD-root.yRot;
            for (int s:new int[]{-1,1}) {
                float swing=Mth.cos(walk*.67f)*amount*s;
                var leg=root.getChild("leg"+s);
                leg.xRot=swing*1.25f-root.xRot;
                leg.getChild("root").xScale=m.old()?2.4f:1;
                var arm=root.getChild("arm"+s);
                arm.xRot=-.35f-swing*.52f-1.8f*sunk;
                arm.zRot=-s*.14f;
                if (phase==WINDUP && m.claw()) arm.xRot-=Math.min(1,time/6)*1.5f;
                if (wind) arm.xRot-=raise*(m.kind==BUTTRESS?.1f:1.45f);
                if (strike) arm.xRot=-1.52f;
                if (m.kind==VINE && s<0) {
                    arm.y-=raise*4;
                    arm.xRot-=.42f;
                    if (strike) arm.xRot=-1.54f;
                    arm.getChild("lash").yScale=phase==SNARED?3:phase==STRIKE?1+Math.min(11,time*1.4f):1;
                }
                if (m.kind==BUTTRESS && wind) {
                    root.y=raise*9;
                    root.xRot=-raise*.74f;
                    leg.xRot=.82f*raise;
                    arm.xRot=.75f*raise;
                }
                if (m.kind==MIRE) arm.getChild("pad").zRot+=s*sunk*1.1f;
                if (m.kind==SPLINTER) for (int n=0;n<3;n++) {
                    var thorn=root.getChild("thorn"+s+n);
                    thorn.zRot=s*(-2.82f+n*.42f+(strike?1:raise)*.83f);
                    thorn.xRot=-.25f*n;
                    thorn.yScale=phase==RECOVER?Math.min(1,time/30):strike && time>=n*11?.16f:1;
                }
                root.getChild("heart"+s).x+=s*.36f*Mth.sin(age*.32f);
            }
        }

        @Override public void renderToBuffer(PoseStack pose,VertexConsumer vertices,int light,int overlay,
                                              float r,float g,float b,float a) {
            root.render(pose,vertices,light,overlay,r,g,b,a);
        }
    }
}
