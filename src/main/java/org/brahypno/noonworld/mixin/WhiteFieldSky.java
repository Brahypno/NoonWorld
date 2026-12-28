package org.brahypno.noonworld.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.brahypno.noonworld.bounds.Bounds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
abstract class WhiteFieldSky {
    // Vanilla computes celestial visibility as 1 - rainLevel. Leave actual weather alone.
    @ModifyVariable(method = "renderSky", at = @At("STORE"), index = 15)
    private float noonworld$cloudCover(float visibility) {
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        return mc.level != null && Bounds.whiteField(mc.level, camera.getBlockPosition()) ? 0 : visibility;
    }
}
