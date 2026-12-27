package org.brahypno.noonworld.bounds;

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
    }

    private MarketGuardRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(uniform().bakeRoot()), .5F);
        model.rightArmPose = HumanoidModel.ArmPose.ITEM;
    }

    private static LayerDefinition uniform() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -10, -4, 8, 10, 8)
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
