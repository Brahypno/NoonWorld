package org.brahypno.noonworld.mixin;

import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import org.brahypno.noonworld.SoulAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
abstract class VillagerPrices {
    @Inject(method = "updateSpecialPrices", at = @At("TAIL"))
    private void noonworld$discount(Player player, CallbackInfo ci) {
        // Vanilla clears special prices when the trading session ends.
        SoulAbilities.discount(player, ((Villager) (Object) this).getOffers());
    }
}
