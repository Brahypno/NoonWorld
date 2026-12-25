package org.brahypno.noonworld;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Same allocation rules for the preview and the server's final check. */
final class DreamPacking {
    static final Aspect[] POWERS = Aspect.values();
    static final int UNIVERSAL = POWERS.length;
    private final int[] capacity = new int[UNIVERSAL + 1];
    private final int[] group = new int[41];
    private final List<Map<Aspect, Integer>> powers = new ArrayList<>();
    private final List<ItemStack> types = new ArrayList<>();
    final ItemStack[] items = new ItemStack[41];
    final int[] selected = new int[41];
    final int[] maximum = new int[41];
    int[] remaining;

    private int previewSlot = -1;
    private int[] preview;

    DreamPacking(Player player) {
        this(player, null);
    }

    private DreamPacking(Player player, int[] request) {
        for (Aspect power : POWERS) capacity[power.ordinal()] = Soul.contribution(player, power) * DreamTravel.MULTIPLIER.get();
        capacity[UNIVERSAL] = DreamTravel.UNIVERSAL.get();
        for (int i = 0; i < items.length; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            items[i] = request == null ? stack.copy() : stack;
            if (stack.isEmpty() || request != null && (request[i] <= 0 || !DreamTravel.LIMIT.get())) continue;
            int k = 0;
            while (k < types.size() && !ItemStack.isSameItemSameTags(stack, types.get(k))) k++;
            if (k == types.size()) {
                types.add(stack);
                powers.add(hasContents(stack) ? Map.of() : Aspects.provided(stack));
            }
            group[i] = k;
        }
        if (request != null) return;
        if (DreamTravel.LIMIT.get()) {
            for (int slot : new int[]{39, 38, 37, 36, player.getInventory().selected, 40}) {
                selected[slot] = limit(slot);
            }
        } else {
            for (int i = 0; i < items.length; i++) selected[i] = items[i].getCount();
        }
        update();
    }

    private static boolean hasContents(ItemStack stack) {
        var block = stack.getTagElement("BlockEntityTag");
        if (block != null && (block.contains("LootTable") || !block.getList("Items", 10).isEmpty())) return true;
        if (stack.hasTag() && !stack.getTag().getList("Items", 10).isEmpty()) return true;
        var handler = stack.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).resolve();
        if (handler.isPresent()) {
            var inventory = handler.get();
            for (int i = 0; i < inventory.getSlots(); i++) if (!inventory.getStackInSlot(i).isEmpty()) return true;
        }
        return false;
    }

    static boolean accepts(Player player, int[] counts) {
        return counts.length == 41 && new DreamPacking(player, counts).validate(counts);
    }

    private boolean validate(int[] counts) {
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] < 0 || counts[i] > items[i].getCount()) return false;
            if (counts[i] > 0 && DreamTravel.LIMIT.get() && powers(i).isEmpty()) return false;
            if (i >= 36 && counts[i] < items[i].getCount()
                    && net.minecraft.world.item.enchantment.EnchantmentHelper.hasBindingCurse(items[i])) return false;
        }
        System.arraycopy(counts, 0, selected, 0, counts.length);
        return allocate(-1, 0) != null;
    }

    Map<Aspect, Integer> powers(int slot) {
        return powers.get(group[slot]);
    }

    void select(int slot, int count) {
        selected[slot] = Math.max(0, Math.min(maximum[slot], count));
        update();
    }

    private void update() {
        previewSlot = -1;
        remaining = allocate(-1, 0);
        for (int i = 0; i < items.length; i++) maximum[i] = limit(i);
    }

    private int limit(int slot) {
        if (!DreamTravel.LIMIT.get()) return items[slot].getCount();
        if (items[slot].isEmpty() || powers(slot).isEmpty()) return 0;
        int low = selected[slot], high = items[slot].getCount();
        while (low < high) {
            int mid = (low + high + 1) / 2;
            if (allocate(slot, mid) != null) low = mid;
            else high = mid - 1;
        }
        return low;
    }

    // Combine equal stacks before applying quantity tiers. A residual path can
    // reassign an earlier choice, e.g. move a pick from Scale to Forge for armor.
    int[] preview(int slot) {
        if (slot < 0 || maximum[slot] == 0) return remaining;
        if (slot != previewSlot) {
            preview = allocate(slot, selected[slot] == 0 ? maximum[slot] : 0);
            previewSlot = slot;
        }
        return preview;
    }

    private int[] allocate(int slot, int count) {
        if (!DreamTravel.LIMIT.get()) return capacity.clone();
        int[] totals = new int[types.size()];
        for (int i = 0; i < selected.length; i++) {
            int n = i == slot ? count : selected[i];
            if (n > 0) totals[group[i]] += n;
        }
        int source = capacity.length + types.size(), sink = source + 1;
        int[][] edges = new int[sink + 1][sink + 1];
        System.arraycopy(capacity, 0, edges[source], 0, capacity.length);
        int required = 0;
        for (int k = 0; k < totals.length; k++) {
            if (totals[k] == 0) continue;
            int node = capacity.length + k;
            int level = powers.get(k).values().stream().mapToInt(Integer::intValue).max().orElseThrow();
            int size = types.get(k).getMaxStackSize();
            for (int n = totals[k]; n > 0; n -= size) {
                int qty = Math.min(n, size);
                int cost = level * (qty <= 8 ? 1 : qty <= 16 ? 2 : qty <= 32 ? 3 : 4);
                edges[node][sink] += cost;
                edges[UNIVERSAL][node] += Math.min(DreamTravel.PER_STACK.get(), cost);
                required += cost;
            }
            for (Aspect a : powers.get(k).keySet()) edges[a.ordinal()][node] = edges[node][sink];
        }
        int[] prev = new int[edges.length], queue = new int[edges.length];
        while (required > 0) {
            Arrays.fill(prev, -1);
            prev[source] = source;
            queue[0] = source;
            int end = 1;
            for (int i = 0; i < end && prev[sink] < 0; i++) {
                int u = queue[i];
                for (int v = 0; v <= sink; v++) {
                    if (edges[u][v] <= 0 || prev[v] >= 0) continue;
                    prev[v] = u;
                    queue[end++] = v;
                }
            }
            if (prev[sink] < 0) return null;
            int amount = required;
            for (int v = sink; v != source; v = prev[v]) amount = Math.min(amount, edges[prev[v]][v]);
            for (int v = sink; v != source; v = prev[v]) {
                edges[prev[v]][v] -= amount;
                edges[v][prev[v]] += amount;
            }
            required -= amount;
        }
        return Arrays.copyOf(edges[source], capacity.length);
    }
}
