package org.brahypno.noonworld;

import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.MobBucketItem;
import org.brahypno.noonworld.mixin.MobBucketAccess;

final class BucketContents {
    private static final TagKey<Item> MILK = ItemTags.create(
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "milk_containers"));
    private static final String EDELWOOD = "edelwood_";
    private static final String SUFFIX = "_bucket";

    private BucketContents() {}

    static boolean milk(ItemStack stack) {
        return stack.getItem() instanceof MilkBucketItem || stack.is(MILK);
    }

    static EntityType<?> animal(ItemStack stack) {
        if (stack.getItem() instanceof MobBucketItem bucket) {
            return ((MobBucketAccess) bucket).noonworld$containedType();
        }
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        String path = id.getPath();
        // These bottles hold the same vanilla species as their released mobs.
        if (id.getNamespace().equals("buzzier_bees")) {
            return switch (path) {
                case "bee_bottle" -> EntityType.BEE;
                case "endermite_bottle" -> EntityType.ENDERMITE;
                case "silverfish_bottle" -> EntityType.SILVERFISH;
                default -> null;
            };
        }
        // Forbidden Arcanus uses its own bucket hierarchy for vanilla creatures.
        if (!id.getNamespace().equals("forbidden_arcanus") || !path.startsWith(EDELWOOD)
                || !path.endsWith(SUFFIX) || path.length() <= EDELWOOD.length() + SUFFIX.length()) return null;
        String name = path.substring(EDELWOOD.length(), path.length() - SUFFIX.length());
        return ForgeRegistries.ENTITY_TYPES.getHolder(
                ResourceLocation.fromNamespaceAndPath("minecraft", name)).map(net.minecraft.core.Holder::value).orElse(null);
    }
}
