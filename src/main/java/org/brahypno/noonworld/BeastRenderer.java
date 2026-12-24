package org.brahypno.noonworld;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.OcelotModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import static org.brahypno.noonworld.BeastKind.*;

final class BeastRenderer extends MobRenderer<WoodBeast,EntityModel<WoodBeast>> {
    private final ResourceLocation texture;
    private final float scale;
    private final ItemRenderer items;

    BeastRenderer(EntityRendererProvider.Context ctx,BeastKind kind) {
        super(ctx,kind==BLACK_CAT?new Cat(ctx.bakeLayer(ModelLayers.CAT)):new Body(kind),kind.width*.56f);
        items=ctx.getItemRenderer();
        if (kind==BLACK_CAT) {
            addLayer(new Collar(this,ctx));
            addLayer(new Mouth(this));
        }
        scale=switch(kind) {
            case BLACK_CAT -> .8f;
            case ROOT_MOLE -> .72f;
            case STAR_NOSED_MOLE -> .64f;
            case FRUIT_BEAST -> .88f;
            case ROOT_HUNTER -> 1.57f;
        };
        texture=kind==BLACK_CAT?ResourceLocation.fromNamespaceAndPath("minecraft","textures/entity/cat/all_black.png"):
                WoodData.id("textures/entity/"+kind.id()+".png");
    }

    @Override protected void scale(WoodBeast b,PoseStack stack,float partial) {
        float factor=scale*b.getScale();
        stack.scale(factor,factor,factor);
        if (b.kind==BLACK_CAT && b.isSprinting() && !b.onGround()) {
            // Vanilla cat parts are siblings. Pitch the entire pose around the trunk
            // so the tail, hips, paws and mouth layer share one transform.
            float rise=Mth.clamp((float)(b.getY()-b.yOld),-.36f,.36f);
            float pivot=(17f-24f)/16f;
            stack.translate(0,pivot,0);
            stack.mulPose(com.mojang.math.Axis.XP.rotation(-rise));
            stack.translate(0,-pivot,0);
        }
    }
    @Override public ResourceLocation getTextureLocation(WoodBeast b) { return texture; }

    @Override public void render(WoodBeast b,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        super.render(b,yaw,partial,pose,buffers,light);
        if (b.kind!=FRUIT_BEAST || b.getMainHandItem().isEmpty()) return;
        pose.pushPose();
        pose.scale(b.getScale(),b.getScale(),b.getScale());
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-Mth.rotLerp(partial,b.yBodyRotO,b.yBodyRot)));
        pose.translate(0,.26,.73);
        pose.scale(.48f,.48f,.48f);
        items.renderStatic(b.getMainHandItem(),ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,pose,buffers,b.level(),b.getId());
        pose.popPose();
    }

    private static final class Cat extends OcelotModel<WoodBeast> {
        Cat(ModelPart parts) { super(parts); }

        @Override public void setupAnim(WoodBeast cat,float stride,float amount,float age,float yaw,float pitch) {
            // The entity scale already includes the juvenile size.
            young=false;
            super.setupAnim(cat,stride,amount,age,yaw,pitch);
            rightFrontLeg.zRot=0;
            tail2.yRot=0;
            float seated=cat.sitAmount(age-cat.tickCount);
            if (seated>0) {
                body.xRot=Mth.lerp(seated,body.xRot,Mth.PI/4);
                body.y-=4*seated;
                body.z+=5*seated;
                head.y-=3.3f*seated;
                head.z+=seated;
                fold(leftFrontLeg,seated,16.1f,-7,-.157f);
                fold(rightFrontLeg,seated,16.1f,-7,-.157f);
                fold(leftHindLeg,seated,21,1,-Mth.HALF_PI);
                fold(rightHindLeg,seated,21,1,-Mth.HALF_PI);
                // Anchor both tail links to the hip as the pelvis rotates down.
                tail1.y=body.y+18*Mth.cos(body.xRot)+2.8f*Mth.sin(body.xRot);
                tail1.z=body.z+18*Mth.sin(body.xRot)-2.8f*Mth.cos(body.xRot);
                tail1.xRot=Mth.lerp(seated,tail1.xRot,1.728f);
                tail2.y=tail1.y+7.6f*Mth.cos(tail1.xRot);
                tail2.z=tail1.z+7.6f*Mth.sin(tail1.xRot);
                tail2.xRot=Mth.lerp(seated,tail2.xRot,2.67f);
                tail2.yRot=seated*.15f*Mth.sin(age*.12f);
            }
            float paw=cat.pawPhase(age-cat.tickCount);
            if (paw>0) {
                float extend=Mth.sin(Mth.PI*paw);
                rightFrontLeg.xRot=-1.65f*extend;
                rightFrontLeg.z-=2.2f*extend;
                rightFrontLeg.zRot=.48f*Mth.sin(Mth.TWO_PI*paw);
                head.xRot=.36f*extend;
            } else if (cat.isSprinting() && !cat.onGround()) {
                leftFrontLeg.xRot=rightFrontLeg.xRot=-1.15f;
                leftHindLeg.xRot=rightHindLeg.xRot=1.05f;
            } else if (!cat.getMainHandItem().isEmpty()) {
                float bite=Mth.sin(age*.9f);
                head.xRot=.42f+.18f*bite;
                head.yRot=.09f*Mth.sin(age*.42f);
                head.y+=1.5f+.5f*bite;
                tail2.yRot=.38f*Mth.sin(age*.15f);
            }
        }
        private static void fold(ModelPart leg,float weight,float y,float z,float angle) {
            leg.y=Mth.lerp(weight,leg.y,y);
            leg.z=Mth.lerp(weight,leg.z,z);
            leg.xRot=Mth.lerp(weight,leg.xRot,angle);
        }

        void mouth(PoseStack pose) { head.translateAndRotate(pose); }
    }

    private static final class Collar extends net.minecraft.client.renderer.entity.layers.RenderLayer<WoodBeast,EntityModel<WoodBeast>> {
        private final Cat collar;
        private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("minecraft","textures/entity/cat/cat_collar.png");
        Collar(BeastRenderer renderer,EntityRendererProvider.Context ctx) {
            super(renderer);
            collar=new Cat(ctx.bakeLayer(ModelLayers.CAT_COLLAR));
        }
        @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,WoodBeast cat,
                float stride,float amount,float partial,float age,float yaw,float pitch) {
            if (cat.getOwnerUUID()==null || cat.isInvisible()) return;
            getParentModel().copyPropertiesTo(collar);
            collar.prepareMobModel(cat,stride,amount,partial);
            collar.setupAnim(cat,stride,amount,age,yaw,pitch);
            renderColoredCutoutModel(collar,TEXTURE,pose,buffers,light,cat,.8f,.09f,.06f);
        }
    }

    private final class Mouth extends net.minecraft.client.renderer.entity.layers.RenderLayer<WoodBeast,EntityModel<WoodBeast>> {
        Mouth(BeastRenderer renderer) { super(renderer); }

        @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,WoodBeast cat,
                float stride,float amount,float partial,float age,float yaw,float pitch) {
            var food=cat.getMainHandItem();
            if (food.isEmpty() || cat.isInvisible()) return;
            pose.pushPose();
            ((Cat)getParentModel()).mouth(pose);
            pose.translate(0,.085,-.34);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180));
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-38));
            pose.scale(.42f,.42f,.42f);
            items.renderStatic(food,ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,pose,buffers,cat.level(),cat.getId());
            pose.popPose();
        }
    }

    static final class Body extends EntityModel<WoodBeast> {
        private final ModelPart root,head,tail;
        private final ModelPart[] legs=new ModelPart[4];
        private final ModelPart[] rays=new ModelPart[10];

        Body(BeastKind k) {
            boolean mole=k.mole(), hunter=k==ROOT_HUNTER, star=k==STAR_NOSED_MOLE;
            var mesh=new MeshDefinition();
            var r=mesh.getRoot();
            int h=mole?5:8;
            var torso=CubeListBuilder.create().texOffs(0,0).addBox(-4.5f,-3.5f,-6,9,7,12);
            if (hunter) for(int side:new int[]{-1,1})
                torso.texOffs(46,0).addBox(side*3-1,-4.5f,-6,2,2,7);
            r.addOrReplaceChild("body",torso,PartPose.offset(0,24-h,0));
            var skull=CubeListBuilder.create().texOffs(0,20).addBox(-3.5f,-3,-5,7,6,6)
                    .texOffs(27,21).addBox(-2,-.5f,-8,4,3,3);
            if (!mole) for (int side:new int[]{-1,1}) {
                skull.texOffs(43,21).addBox(side*2-1,-5,-3,2,3,2);
                if (hunter) skull.texOffs(56,22).addBox(side*1.5f-.5f,1.5f,-8,1,2,1);
            }
            var hd=r.addOrReplaceChild("head",skull,PartPose.offset(0,24-h,-5));
            if (star) for(int i=0;i<rays.length;i++) hd.addOrReplaceChild("ray"+i,
                    CubeListBuilder.create().texOffs(52,21).addBox(-.5f,0,-.5f,1,i%2+2,1),PartPose.offset(0,.8f,-8.4f));
            for(int i=0;i<4;i++) {
                boolean front=i<2;
                int side=i%2==0?-1:1;
                int length=mole?3:6;
                var paw=CubeListBuilder.create().texOffs(0,34).addBox(-1.5f,-1,-2,3,length+1,4);
                if (front && (mole || hunter)) {
                    paw.texOffs(16,34).addBox(-2.5f,length-2,-3,5,2,4);
                    for(int j=-1;j<=1;j++) paw.texOffs(36,34).addBox(j*1.6f-.5f,length-1,-5,1,1,2);
                }
                r.addOrReplaceChild("leg"+i,paw,PartPose.offset(side*(front&&mole?4:3),24-length,front?-4:4));
            }
            r.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(0,48).addBox(-1,-1,0,2,2,mole?4:11),
                    PartPose.offset(0,24-h,5));
            root=LayerDefinition.create(mesh,64,64).bakeRoot();
            head=root.getChild("head");
            tail=root.getChild("tail");
            for(int i=0;i<4;i++) legs[i]=root.getChild("leg"+i);
            if (star) for(int i=0;i<rays.length;i++) rays[i]=head.getChild("ray"+i);
        }

        @Override public void setupAnim(WoodBeast b,float stride,float amount,float age,float yaw,float pitch) {
            head.yRot=Mth.clamp(yaw*.01745f,-.65f,.65f);
            head.xRot=Mth.clamp(pitch*.01745f,-.4f,.45f)+.035f*Mth.sin(age*.21f);
            for(int i=0;i<legs.length;i++) {
                float sign=i==0||i==3?1:-1;
                legs[i].xRot=sign*amount*Mth.cos(stride*.8f);
                if (b.kind.mole() && i<2) {
                    legs[i].yRot=sign*(.47f+.36f*Mth.sin(age*.65f));
                    legs[i].xRot+=sign*.28f*Mth.cos(age*.65f);
                }
            }
            tail.xRot=b.kind.mole()?0:-.44f;
            tail.yRot=.32f*Mth.sin(age*.18f);
            if (b.kind==STAR_NOSED_MOLE) for(int i=0;i<rays.length;i++) {
                rays[i].zRot=i*Mth.TWO_PI/rays.length+.1f*Mth.sin(age*.55f+i);
                rays[i].xRot=-.36f+.33f*Mth.sin(age*.71f+i);
            }
        }

        @Override public void renderToBuffer(PoseStack pose,VertexConsumer vertices,int light,int overlay,
                float red,float green,float blue,float alpha) {
            root.render(pose,vertices,light,overlay,red,green,blue,alpha);
        }
    }
}
