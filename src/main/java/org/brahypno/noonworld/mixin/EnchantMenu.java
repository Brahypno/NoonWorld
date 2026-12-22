package org.brahypno.noonworld.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.brahypno.noonworld.SoulAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EnchantmentMenu.class)
abstract class EnchantMenu {
    @Redirect(method = "clickMenuButton", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/inventory/EnchantmentMenu;costs:[I"))
    private int[] noonworld$requirements(EnchantmentMenu menu, Player player, int slot) {
        return SoulAbilities.requirements(player, menu.costs);
    }
}
