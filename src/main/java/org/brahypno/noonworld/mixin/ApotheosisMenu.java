package org.brahypno.noonworld.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.brahypno.noonworld.SoulAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "dev.shadowsoffire.apotheosis.ench.table.ApothEnchantmentMenu", remap = false)
abstract class ApotheosisMenu {
    // Only the comparison reads the discounted level. The first read sets the XP price.
    @Redirect(method = {"clickMenuButton", "m_6366_"},
            at = @At(value = "FIELD", target = "/^(costs|f_39446_)$/", ordinal = 2))
    private int[] noonworld$levels(@Coerce EnchantmentMenu menu, Player player, int slot) {
        return SoulAbilities.apotheosisRequirements(player, menu.costs);
    }
}
