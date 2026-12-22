package org.brahypno.noonworld.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.brahypno.noonworld.SoulAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "dev.shadowsoffire.apotheosis.ench.table.ApothEnchantScreen", remap = false)
abstract class ApotheosisScreen {
    // Leave the detailed XP price calculation on the original enchantment levels.
    @Redirect(method = {"renderBg", "m_7286_", "render", "m_88315_"},
            at = @At(value = "FIELD", target = "/^(costs|f_39446_)$/", ordinal = 0))
    private int[] noonworld$levels(@Coerce EnchantmentMenu menu) {
        return SoulAbilities.apotheosisRequirements(Minecraft.getInstance().player, menu.costs);
    }

    @Redirect(method = {"render", "m_88315_"},
            at = @At(value = "FIELD", target = "/^(costs|f_39446_)$/", ordinal = 1))
    private int[] noonworld$tooltip(@Coerce EnchantmentMenu menu) {
        return noonworld$levels(menu);
    }
}
