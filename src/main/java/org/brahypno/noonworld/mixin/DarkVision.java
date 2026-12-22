package org.brahypno.noonworld.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import org.brahypno.noonworld.SoulEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LightTexture.class)
abstract class DarkVision {
    // Capture the night-vision scale before the lightmap pixel loop.
    @ModifyVariable(method = "updateLightTexture", at = @At("STORE"), index = 9)
    private float noonworld$vision(float vanilla) {
        return Math.max(vanilla, (float) SoulEffect.VISION.value(Minecraft.getInstance().player));
    }
}
