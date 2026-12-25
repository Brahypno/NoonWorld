package org.brahypno.noonworld;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

final class DreamInventory {
    private DreamInventory() {}

    static CompoundTag storage(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    static void pack(ServerPlayer player, CompoundTag session, int[] selected) {
        var inventory = player.getInventory();
        var left = new ListTag();
        for (int i = 0; i < selected.length; i++) {
            var stack = inventory.getItem(i);
            if (stack.getCount() <= selected[i]) continue;
            var saved = stack.copyWithCount(stack.getCount() - selected[i]).save(new CompoundTag());
            saved.putInt("Slot", i);
            left.add(saved);
            inventory.setItem(i, stack.copyWithCount(selected[i]));
        }
        session.put("left", left);
        session.putInt("selected", inventory.selected);
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    static void unpack(ServerPlayer player, CompoundTag session, ServerLevel dropLevel, BlockPos dropPos) {
        var inventory = player.getInventory();
        if (dropLevel != null) {
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                var stack = inventory.getItem(i);
                if (stack.isEmpty()) continue;
                if (!EnchantmentHelper.hasVanishingCurse(stack)) {
                    var item = new ItemEntity(dropLevel, dropPos.getX() + .5, dropPos.getY() + .2,
                            dropPos.getZ() + .5, stack.copy(), 0, 0, 0);
                    item.setDefaultPickUpDelay();
                    if (!dropLevel.addFreshEntity(item)) continue;
                }
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        List<ItemStack> displaced = new ArrayList<>();
        for (var entry : session.getList("left", Tag.TAG_COMPOUND)) {
            var tag = (CompoundTag) entry;
            int slot = tag.getInt("Slot");
            var current = inventory.getItem(slot);
            if (!current.isEmpty()) displaced.add(current);
            inventory.setItem(slot, ItemStack.of(tag));
        }
        inventory.selected = session.getInt("selected");
        if (session.contains("chest")) {
            var chest = player.getEnderChestInventory();
            // A player already asleep during the update still has their real chest in the session.
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                if (!chest.getItem(slot).isEmpty()) displaced.add(chest.removeItemNoUpdate(slot));
            }
            chest.fromTag(session.getList("chest", Tag.TAG_COMPOUND));
        }
        for (var stack : displaced) {
            insert(player, stack);
            if (!stack.isEmpty()) dropAtFeet(player, stack);
        }
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    // Inventory.add silently discards overflow in creative.
    private static void insert(ServerPlayer player, ItemStack stack) {
        var inventory = player.getInventory();
        while (!stack.isEmpty()) {
            int slot = inventory.getSlotWithRemainingSpace(stack);
            if (slot < 0) slot = inventory.getFreeSlot();
            if (slot < 0) return;
            var prior = inventory.getItem(slot);
            int n = Math.min(stack.getCount(), Math.min(stack.getMaxStackSize(), inventory.getMaxStackSize()) - prior.getCount());
            if (n <= 0) return;
            if (prior.isEmpty()) inventory.setItem(slot, stack.split(n));
            else {
                prior.grow(n);
                stack.shrink(n);
            }
        }
    }

    private static void dropAtFeet(ServerPlayer player, ItemStack stack) {
        var item = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack, 0, 0, 0);
        item.setDefaultPickUpDelay();
        player.serverLevel().addFreshEntity(item);
    }
}
