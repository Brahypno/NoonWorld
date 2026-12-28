package org.brahypno.noonworld.mixin;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.brahypno.noonworld.bounds.PackAnimals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
abstract class PackClicks {
    @Unique private List<ItemStack> noonworld$before;

    // Compare one server-side click, including shift, hotbar swaps and throws.
    // Independent viewers of the same chest must never inherit each other's blame.
    @Inject(method = "clicked", at = @At("HEAD"))
    private void noonworld$beforeClick(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer && this instanceof PackInventory menu
                && PackAnimals.guarded(menu.noonworld$horse())) {
            var inventory = ((AbstractContainerMenu) (Object) this).getSlot(0).container;
            noonworld$before = java.util.stream.IntStream.range(0, inventory.getContainerSize())
                    .mapToObj(i -> inventory.getItem(i).copy()).toList();
        }
    }

    @Inject(method = "clicked", at = @At("RETURN"))
    private void noonworld$afterClick(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        if (noonworld$before == null) return;
        var before = noonworld$before;
        noonworld$before = null;
        var inventory = ((AbstractContainerMenu) (Object) this).getSlot(0).container;
        for (int i = 0; i < before.size(); i++) {
            var old = before.get(i);
            var now = inventory.getItem(i);
            if (!old.isEmpty() && (old.getCount() > now.getCount() || !ItemStack.isSameItemSameTags(old, now))) {
                PackAnimals.theft(((PackInventory) this).noonworld$horse(), (ServerPlayer) player);
                return;
            }
        }
    }
}
