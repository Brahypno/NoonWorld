package org.brahypno.noonworld;

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class Aspects {
    public static final int MAX_ITEM_LEVEL = 50;
    private static final String KEY = "noonworld:aspects";
    private static final String PREFIX = "aspects/";
    private static final String MOD_PREFIX = "mod_aspects/";

    static final TagKey<Item> EXCLUDED = ItemTags.create(
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "excluded_items"));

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
        return defaults(entity).getOrDefault(aspect, 0);
    }

    public static Map<Aspect, Integer> species(EntityType<?> type) {
        return resolve(type, null);
    }

    public static Map<Aspect, Integer> defaults(LivingEntity entity) {
        return resolve(entity.getType(), entity);
    }

    private static Map<Aspect, Integer> resolve(EntityType<?> type, LivingEntity entity) {
        var values = tagged(type.getTags(), !BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("minecraft"));
        EntityAspectRules.apply(type, entity, values);
        return values;
    }

    public static void setInnate(LivingEntity entity, Aspect aspect, int amount) {
        if (entity.level().isClientSide || amount < 0) throw new IllegalArgumentException();
        CompoundTag values = base(entity);
        if (amount == 0) values.remove(aspect.id);
        else values.putInt(aspect.id, amount);
        store(entity, values);
        if (entity instanceof ServerPlayer player) Noonworld.sync(player);
    }

    private static <T> EnumMap<Aspect, Integer> tagged(Stream<TagKey<T>> tags, boolean modded) {
        return tagged(tags, modded, PREFIX);
    }

    static EnumMap<Aspect, Integer> floors(ItemStack stack) {
        if (stack.is(EXCLUDED)) return new EnumMap<>(Aspect.class);
        var result = tagged(stack.getTags(), false, "aspect_floors/");
        result.replaceAll((aspect, level) -> Math.min(level, MAX_ITEM_LEVEL));
        return result;
    }

    private static <T> EnumMap<Aspect, Integer> tagged(Stream<TagKey<T>> tags, boolean modded, String base) {
        var result = new EnumMap<Aspect, Integer>(Aspect.class);
        tags.forEach(tag -> {
            var key = tag.location();
            if (!key.getNamespace().equals(Noonworld.MODID)) return;
            // Broad Forge tags also contain vanilla items. Keep their calibrated values intact.
            String prefix = modded && key.getPath().startsWith(MOD_PREFIX) ? MOD_PREFIX : base;
            if (!key.getPath().startsWith(prefix)) return;
            String[] parts = key.getPath().substring(prefix.length()).split("/", -1);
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
        if (stack.is(EXCLUDED)) return new EnumMap<>(Aspect.class);
        if (BucketContents.milk(stack)) return new EnumMap<>(Map.of(Aspect.GRAIL, 1));
        var animal = BucketContents.animal(stack);
        if (animal != null) {
            var contents = new EnumMap<Aspect, Integer>(Aspect.class);
            contents.putAll(species(animal));
            contents.replaceAll((aspect, level) -> Math.min(level, MAX_ITEM_LEVEL));
            return contents;
        }
        boolean modded = !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("minecraft");
        var result = tagged(stack.getTags(), modded);
        ItemAspectRules.apply(stack, result, modded);
        result.replaceAll((aspect, level) -> Math.min(level, MAX_ITEM_LEVEL));
        return result;
    }

    public static Map<Aspect, Integer> provided(ItemStack stack) {
        if (stack.isEmpty()) return Map.of();
        var result = direct(stack);
        if (result.isEmpty() && !stack.is(EXCLUDED)) result.putAll(RecipeAspects.lookup(stack.getItem()));
        floors(stack).forEach((aspect, level) -> result.merge(aspect, level, Math::max));
        // Equipment bonuses do not displace recipe results or feed back into crafting.
        if (!stack.is(EXCLUDED)) MagicAspectRules.apply(stack, result);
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
        return (long) innate(entity, aspect) + Soul.contribution(entity, aspect) + equipped(entity).getOrDefault(aspect, 0L);
    }
}
