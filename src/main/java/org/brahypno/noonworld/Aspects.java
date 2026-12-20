package org.brahypno.noonworld;

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class Aspects {
    public static final int MAX_ITEM_LEVEL = 50;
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
        CompoundTag override = base(entity);
        if (override.contains(aspect.id, Tag.TAG_INT)) return Math.max(0, override.getInt(aspect.id));
        return species(entity.getType()).getOrDefault(aspect, 0);
    }

    public static Map<Aspect, Integer> species(EntityType<?> type) {
        return tagged(type.getTags());
    }

    public static void setInnate(LivingEntity entity, Aspect aspect, int amount) {
        if (entity.level().isClientSide || amount < 0) throw new IllegalArgumentException();
        CompoundTag values = base(entity);
        if (amount == 0) values.remove(aspect.id);
        else values.putInt(aspect.id, amount);
        store(entity, values);
        if (entity instanceof ServerPlayer player) Noonworld.sync(player);
    }

    private static <T> EnumMap<Aspect, Integer> tagged(Stream<TagKey<T>> tags) {
        var result = new EnumMap<Aspect, Integer>(Aspect.class);
        tags.forEach(tag -> {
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
        return result;
    }

    // Recipe evaluation must never read the previous reload's derived values.
    static EnumMap<Aspect, Integer> direct(ItemStack stack) {
        var result = tagged(stack.getTags());
        ItemAspectRules.apply(stack, result);
        result.replaceAll((aspect, level) -> Math.min(level, MAX_ITEM_LEVEL));
        return result;
    }

    public static Map<Aspect, Integer> provided(ItemStack stack) {
        if (stack.isEmpty()) return Map.of();
        var result = direct(stack);
        if (result.isEmpty()) result.putAll(RecipeAspects.lookup(stack.getItem()));
        CompoundTag custom = stack.getTagElement(KEY);
        if (custom != null) {
            for (Aspect aspect : Aspect.values()) {
                if (!custom.contains(aspect.id, Tag.TAG_INT)) continue;
                int level = custom.getInt(aspect.id);
                if (level > 0) result.put(aspect, Math.min(level, MAX_ITEM_LEVEL));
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
