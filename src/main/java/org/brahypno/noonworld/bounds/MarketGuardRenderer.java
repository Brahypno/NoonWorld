package org.brahypno.noonworld.bounds;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.OcelotModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.particle.FlameParticle;
import net.minecraft.client.particle.LargeSmokeParticle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MarketGuardRenderer extends HumanoidMobRenderer<MarketGuard, HumanoidModel<MarketGuard>> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Noonworld.MODID,
            "textures/entity/market_guard.png");

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MarketGuard.TYPE.get(), MarketGuardRenderer::new);
        event.registerEntityRenderer(MarketGuard.LEOPARD.get(), LeopardRenderer::new);
    }

    @SubscribeEvent
    public static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Legion.FLASH.get(), sprites -> fast(new FlameParticle.Provider(sprites)));
        event.registerSpriteSet(Legion.SMOKE.get(), sprites -> fast(new LargeSmokeParticle.Provider(sprites)));
    }

    private static ParticleProvider<SimpleParticleType> fast(ParticleProvider<SimpleParticleType> factory) {
        return (type, level, x, y, z, vx, vy, vz) -> {
            var particle = factory.createParticle(type, level, x, y, z, vx, vy, vz);
            if (particle != null) {
                particle.setLifetime(Math.max(1, particle.getLifetime() / 2));
                particle.scale(.65F);
            }
            return particle;
        };
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 1 ? PotionUtils.getColor(stack) : -1, Legion.Round.FLINT.item.get());
    }

    private MarketGuardRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(uniform().bakeRoot()), .5F);
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override
    public void render(MarketGuard guard, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        model.hat.visible = guard.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        model.rightArmPose = guard.musketeer() ? HumanoidModel.ArmPose.CROSSBOW_HOLD : HumanoidModel.ArmPose.ITEM;
        super.render(guard, yaw, partialTick, pose, buffers, light);
    }

    private static final class LeopardRenderer extends MobRenderer<SabreLeopard, OcelotModel<SabreLeopard>> {
        LeopardRenderer(EntityRendererProvider.Context context) {
            super(context, model(), .8F);
        }

        private static OcelotModel<SabreLeopard> model() {
            var mesh = OcelotModel.createBodyMesh(new CubeDeformation(.15F));
            var head = mesh.getRoot().getChild("head");
            for (int side : new int[]{-1, 1}) {
                head.addOrReplaceChild("fang" + side, CubeListBuilder.create()
                        .texOffs(48, 0).addBox(-.46F, 0, -.45F, .92F, 1.8F, .9F)
                        .texOffs(48, 0).addBox(-.26F, 1.8F, -.24F, .52F, 1, .5F),
                        PartPose.offset(side * 1.34F, 1.3F, -3.55F));
            }
            return new OcelotModel<>(LayerDefinition.create(mesh, 64, 32).bakeRoot());
        }

        @Override
        protected void scale(SabreLeopard cat, PoseStack pose, float partialTick) {
            pose.scale(2.12F, 1.95F, 1.96F);
        }

        @Override
        public ResourceLocation getTextureLocation(SabreLeopard cat) {
            return ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "textures/entity/sabre_leopard.png");
        }
    }

    private static LayerDefinition uniform() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 2).addBox(-4, -8, -4, 8, 8, 8)
                .texOffs(32, 0).addBox(-1, -4, -6, 2, 4, 2), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create()
                .texOffs(0, 36).addBox(-4.5F, -11, -4.5F, 9, 4, 9)
                .texOffs(0, 49).addBox(-5, -8, -5, 10, 1, 10)
                .texOffs(40, 0).addBox(-1, -12, -5, 2, 5, 1), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(16, 18).addBox(-4, 0, -2, 8, 12, 4)
                .texOffs(36, 36).addBox(-4.5F, -.5F, -2.5F, 9, 3, 5)
                .texOffs(42, 48).addBox(-3, 10, -2.5F, 6, 6, 1), PartPose.ZERO);
        for (int side : new int[]{-1, 1}) {
            String name = side < 0 ? "right" : "left";
            root.addOrReplaceChild(name + "_arm", CubeListBuilder.create()
                    .texOffs(40, 18).addBox(-2, -2, -2, 4, 12, 4)
                    .texOffs(40, 6).addBox(-2.5F, -2.5F, -2.5F, 5, 4, 5),
                    PartPose.offset(6 * side, 2, 0));
            root.addOrReplaceChild(name + "_leg", CubeListBuilder.create()
                    .texOffs(0, 18).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(2 * side, 12, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ResourceLocation getTextureLocation(MarketGuard guard) {
        return SKIN;
    }
}
