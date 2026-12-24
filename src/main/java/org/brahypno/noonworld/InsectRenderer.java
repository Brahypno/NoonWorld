package org.brahypno.noonworld;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Noonworld.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class InsectRenderer extends MobRenderer<WoodInsect, InsectRenderer.Body> {
    private final ResourceLocation texture;

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LostDead.TYPE.get(), LostDeadRenderer::new);
        for (var kind : HuskKind.values())
            event.registerEntityRenderer(kind.type.get(), ctx -> new HuskRenderer(ctx,kind));
        for (var kind : BeastKind.values())
            event.registerEntityRenderer(kind.type.get(), ctx -> new BeastRenderer(ctx,kind));
        for (var kind : WoodSpecies.values())
            event.registerEntityRenderer(kind.type.get(), ctx -> new InsectRenderer(ctx,kind));
    }

    private InsectRenderer(EntityRendererProvider.Context context, WoodSpecies kind) {
        super(context,new Body(kind),Math.min(.38f,kind.size*.26f));
        texture = WoodData.id("textures/entity/" + kind.id() + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(WoodInsect mob) { return texture; }

    @Override protected void scale(WoodInsect mob,PoseStack stack,float partial) {
        float scale=mob.getScale();
        stack.scale(scale,scale,scale);
    }

    static final class Body extends EntityModel<WoodInsect> {
        private final WoodSpecies kind;
        private final ModelPart root;

        Body(WoodSpecies species) {
            kind = species;
            var mesh = new MeshDefinition();
            var parts = mesh.getRoot();
            if (kind.worm()) {
                for (int i=0;i<8;i++) {
                    int size = i==7?3:i==6 || i%2==1?4:5;
                    parts.addOrReplaceChild("ring"+i, CubeListBuilder.create().texOffs(i==0?16:0,0)
                            .addBox(-size*.5f,-size,-1.5f,size,size,3),PartPose.offset(0,0,(i-3.5f)*2.75f));
                }
                parts.addOrReplaceChild("pupa",CubeListBuilder.create().texOffs(32,0)
                        .addBox(-4,-9,-5,8,9,10),PartPose.ZERO);
            } else {
                var body = CubeListBuilder.create();
                if (kind.bee()) {
                    body.texOffs(0,0).addBox(-4,-8,-3,8,7,10)
                        .texOffs(36,0).addBox(-3.5f,-8,-7,7,6,5)
                        .texOffs(59,0).addBox(-.5f,-5,7,1,1,1);
                } else {
                    body.texOffs(0,0).addBox(-1.5f,-6,-3,3,3,10)
                        .texOffs(36,0).addBox(-2.5f,-7,-6,5,5,5);
                    if (kind==WoodSpecies.PIERCER) body.texOffs(34,12).addBox(-.5f,-4,-11,1,1,6);
                }
                parts.addOrReplaceChild("body",body,PartPose.ZERO);
                for (int side : new int[]{-1,1}) {
                    var wing=CubeListBuilder.create().texOffs(0,19).mirror(side<0)
                            .addBox(side<0?-9:0,0,-5,9,0,12);
                    if (kind==WoodSpecies.SILK) wing.texOffs(41,20).addBox(side<0?-6:4,0,6,2,0,10);
                    parts.addOrReplaceChild("wing"+side,wing,PartPose.offset(side*(kind.bee()?2:1),kind.bee()?-8:-5,-1));
                    var feet=CubeListBuilder.create();
                    for (int i=0;i<3;i++) feet.texOffs(59,5).addBox(-.5f,0,i*2,1,3,1);
                    parts.addOrReplaceChild("legs"+side,feet,PartPose.offset(side*(kind.bee()?3:1.5f),kind.bee()?-2:-3,-2));
                    parts.addOrReplaceChild("dust"+side,CubeListBuilder.create().texOffs(55,12)
                            .addBox(-1,-1,-1,2,2,2),PartPose.offset(side*(kind.bee()?4:2.5f),-1,2));
                }
            }
            for (int side : new int[]{-1,1}) {
                int length=kind==WoodSpecies.SAW?6:kind.worm()?3:4;
                var tip=CubeListBuilder.create().texOffs(34,12).addBox(-.5f,-.5f,-length,1,1,length);
                if (kind==WoodSpecies.SAW) {
                    tip.texOffs(34,12).addBox(-1,-1,-5,2,2,5);
                    for (int k=1;k<=3;k++) tip.texOffs(35,12).addBox(side>0?-2:0,-.5f,-k*2,2,1,1);
                }
                parts.addOrReplaceChild("tip"+side,tip,PartPose.offset(side*1.45f,kind.worm()?-3:-6,kind.worm()?-10:-5));
            }
            root=LayerDefinition.create(mesh,64,32).bakeRoot();
            root.y=24;
            float scale=kind.size*(kind.worm()?.72f:kind.bee()?1.12f:.82f);
            root.xScale=root.yScale=root.zScale=scale;
        }

        @Override
        public void setupAnim(WoodInsect mob,float walk,float stride,float age,float yaw,float pitch) {
            float time=age+mob.getId()*1.7f;
            if (kind.worm()) {
                for (int i=0;i<8;i++) {
                    var ring=root.getChild("ring"+i);
                    ring.visible=!mob.cocoon();
                    ring.x=(float)Math.sin(time*.25-i*.68)*(.45f+stride);
                    ring.y=-(float)Math.max(0,Math.sin(time*.25-i*.8))*.7f;
                }
                var pupa=root.getChild("pupa");
                pupa.visible=mob.cocoon();
                pupa.zRot=.035f*(float)Math.sin(time*.14);
            }
            for (int side : new int[]{-1,1}) {
                var tip=root.getChild("tip"+side);
                tip.visible=!mob.cocoon();
                tip.yRot=-side*(.4f+.12f*(float)Math.cos(time*.32));
                tip.xRot=kind.worm()?0:-.6f;
                if (kind.worm()) continue;
                var wing=root.getChild("wing"+side);
                wing.zRot=side*(-.38f+(kind.bee()?.48f:.83f)*(float)Math.sin(time*(kind.bee()?2.4:1.12)));
                wing.yRot=side*(kind.bee()?-.44f:-.1f);
                root.getChild("legs"+side).zRot=-side*.44f;
                root.getChild("dust"+side).visible=mob.pollen();
            }
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay,
                                   float r, float g, float b, float alpha) {
            root.render(pose,vertices,light,overlay,r,g,b,alpha);
        }
    }
}
