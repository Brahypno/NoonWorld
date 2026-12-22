package org.brahypno.noonworld.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import org.brahypno.noonworld.SoulAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EnchantmentScreen.class)
abstract class EnchantScreen {
    @Redirect(method = {"renderBg", "render"}, at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/inventory/EnchantmentMenu;costs:[I"))
    private int[] noonworld$requirements(EnchantmentMenu menu) {
        return SoulAbilities.requirements(Minecraft.getInstance().player, menu.costs);
    }
}
