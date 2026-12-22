package org.brahypno.noonworld.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.brahypno.noonworld.SoulEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(FoodData.class)
abstract class FoodHealing {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;heal(F)V"))
    private void noonworld$regenerate(Player player, float amount) {
        player.heal(amount * (1 + (float) SoulEffect.REGEN.value(player)));
    }
}
