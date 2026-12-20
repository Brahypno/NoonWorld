package org.brahypno.noonworld;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class Aspects {
    private static final String KEY = "noonworld:aspects";
    private static final String PREFIX = "aspects/";

    private Aspects() {}

    // Forge copies PlayerPersisted when a player is recreated after death.
    static CompoundTag base(LivingEntity entity) {
        CompoundTag data = entity.getPersistentData();
        if (entity instanceof Player) data = data.getCompound(Player.PERSISTED_NBT_TAG);
        return data.getCompound(KEY);
    }

    static void store(LivingEntity entity, CompoundTag values) {
        CompoundTag data = entity.getPersistentData();
        if (entity instanceof Player) {
            CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
            data.put(Player.PERSISTED_NBT_TAG, persisted);
            data = persisted;
        }
        data.put(KEY, values);
    }

    public static int innate(LivingEntity entity, Aspect aspect) {
        return Math.max(0, base(entity).getInt(aspect.id));
    }

    public static void setInnate(LivingEntity entity, Aspect aspect, int amount) {
        if (entity.level().isClientSide || amount < 0) throw new IllegalArgumentException();
        CompoundTag values = base(entity);
        if (amount == 0) values.remove(aspect.id);
        else values.putInt(aspect.id, amount);
        store(entity, values);
        if (entity instanceof ServerPlayer player) Noonworld.sync(player);
    }

    // A stack contributes once. Overlapping tags use the highest level.
    public static Map<Aspect, Integer> provided(ItemStack stack) {
        var result = new EnumMap<Aspect, Integer>(Aspect.class);
        if (stack.isEmpty()) return result;
        stack.getTags().forEach(tag -> {
            var key = tag.location();
            if (!key.getNamespace().equals(Noonworld.MODID) || !key.getPath().startsWith(PREFIX)) return;
            String[] parts = key.getPath().substring(PREFIX.length()).split("/", -1);
            if (parts.length > 2) return;
            for (Aspect aspect : Aspect.values()) {
                if (!aspect.id.equals(parts[0])) continue;
                try {
                    int level = parts.length == 1 ? 1 : Integer.parseInt(parts[1]);
                    if (level > 0) result.merge(aspect, level, Math::max);
                } catch (NumberFormatException ignored) {
                    // Ignore malformed levels from third-party data packs.
                }
                break;
            }
        });
        CompoundTag custom = stack.getTagElement(KEY);
        if (custom != null) {
            for (Aspect aspect : Aspect.values()) {
                if (!custom.contains(aspect.id, Tag.TAG_INT)) continue;
                int level = custom.getInt(aspect.id);
                if (level > 0) result.put(aspect, level);
                else result.remove(aspect);
            }
        }
        return result;
    }

    public static Map<Aspect, Long> equipped(LivingEntity entity) {
        var result = new EnumMap<Aspect, Long>(Aspect.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            provided(entity.getItemBySlot(slot)).forEach((a, value) -> result.merge(a, value.longValue(), Long::sum));
        }
        return result;
    }

    public static long total(LivingEntity entity, Aspect aspect) {
        return innate(entity, aspect) + equipped(entity).getOrDefault(aspect, 0L);
    }
}
