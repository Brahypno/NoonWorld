package org.brahypno.noonworld;

import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.alchemy.PotionUtils;

final class ItemAspectRules {
    private static final TagKey<Item> MELEE = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "melee_weapons"));

    private static final TagKey<Item> NO_FOOD_GRAIL = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "no_food_grail"));

    private static final TagKey<Item> INVISIBILITY_CHARMS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "invisibility_charms"));

    private ItemAspectRules() {}

    static void apply(ItemStack stack, Map<Aspect, Integer> values, boolean modded) {
        if (stack.is(ItemTags.SWORDS) || stack.getItem() instanceof SwordItem || (modded && stack.is(MELEE))) {
            values.merge(Aspect.EDGE, swordEdge(stack), Math::max);
        }
        FoodProperties food = stack.getFoodProperties(null);
        if (food != null && food.getNutrition() > 0 && !stack.is(NO_FOOD_GRAIL)) {
            int hunger = food.getNutrition();
            double saturation = 2.0 * hunger * food.getSaturationModifier();
            int grail = (int) Math.round(Math.sqrt((hunger + saturation) / 6.0));
            values.merge(Aspect.GRAIL, Math.max(1, grail), Math::max);
        }
        // Potion charms share an item ID across effects. Inspect this particular stack.
        if (stack.is(INVISIBILITY_CHARMS) && PotionUtils.getMobEffects(stack).stream()
                .anyMatch(effect -> effect.getEffect() == MobEffects.INVISIBILITY)) {
            values.merge(Aspect.MOON, 2, Math::max);
        }
        if (stack.getItem() instanceof PotionItem || stack.is(Items.TIPPED_ARROW)) {
            var effects = PotionUtils.getMobEffects(stack);
            if (effects.isEmpty() && stack.getItem() instanceof PotionItem) {
                values.merge(Aspect.MOTH, 1, Math::max);
            }
            for (var effect : effects) {
                var type = effect.getEffect();
                int boost = Math.max(0, Math.min(47, effect.getAmplifier()));
                if (type == MobEffects.HEAL) values.merge(Aspect.HEART, 2 + boost, Math::max);
                else if (type == MobEffects.REGENERATION) values.merge(Aspect.HEART, 3 + boost, Math::max);
                else if (type == MobEffects.HARM) {
                    values.merge(Aspect.EDGE, 3 + boost, Math::max);
                    values.merge(Aspect.WINTER, 2, Math::max);
                } else if (type == MobEffects.DAMAGE_BOOST) values.merge(Aspect.EDGE, 3 + boost, Math::max);
                else if (type == MobEffects.POISON) {
                    values.merge(Aspect.WINTER, 2 + boost, Math::max);
                    values.merge(Aspect.MOTH, 1, Math::max);
                } else if (type == MobEffects.NIGHT_VISION) {
                    values.merge(Aspect.LANTERN, 3, Math::max);
                    values.merge(Aspect.MOON, 1, Math::max);
                } else if (type == MobEffects.INVISIBILITY) {
                    values.merge(Aspect.MOTH, 3, Math::max);
                    values.merge(Aspect.MOON, 2, Math::max);
                } else if (type == MobEffects.FIRE_RESISTANCE) {
                    values.merge(Aspect.FORGE, 2, Math::max);
                    values.merge(Aspect.HEART, 2, Math::max);
                } else if (type == MobEffects.WATER_BREATHING) {
                    values.merge(Aspect.MOON, 3, Math::max);
                    values.merge(Aspect.HEART, 1, Math::max);
                } else if (type == MobEffects.MOVEMENT_SPEED || type == MobEffects.JUMP) {
                    values.merge(Aspect.SKY, 2 + boost, Math::max);
                    values.merge(Aspect.ROSE, 1, Math::max);
                } else if (type == MobEffects.SLOW_FALLING) values.merge(Aspect.SKY, 3, Math::max);
                else if (type == MobEffects.DAMAGE_RESISTANCE) {
                    values.merge(Aspect.SCALE, 2 + boost, Math::max);
                    values.merge(Aspect.HEART, 2, Math::max);
                } else if (type == MobEffects.MOVEMENT_SLOWDOWN) {
                    if (effects.stream().noneMatch(e -> e.getEffect() == MobEffects.DAMAGE_RESISTANCE)) {
                        values.merge(Aspect.WINTER, 1 + boost, Math::max);
                    }
                } else if (type == MobEffects.WEAKNESS) values.merge(Aspect.WINTER, 2, Math::max);
                else values.merge(Aspect.MOTH, 1 + boost, Math::max);
            }
        }
    }

    private static int swordEdge(ItemStack stack) {
        // The numerical mining level is stable even when mods insert tiers into Forge’s ordering.
        @SuppressWarnings("deprecation")
        int tier = stack.getItem() instanceof TieredItem sword ? sword.getTier().getLevel() : 0;
        // Evaluate the stack in isolation with the player's unarmed damage.
        // Vanilla handles additive, base multiplier and total multiplier ordering.
        var damage = new AttributeInstance(Attributes.ATTACK_DAMAGE, ignored -> {});
        damage.setBaseValue(1);
        for (var modifier : stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE)) {
            if (!damage.hasModifier(modifier)) damage.addTransientModifier(modifier);
        }
        double attack = damage.getValue();
        // Match vanilla swords through netherite, then add two Edge per doubling.
        double edge = attack <= 8 ? attack - 3 : 5 + 2 * Math.log(attack / 8) / Math.log(2);
        return Math.max(1, Math.max(tier + 1, (int) Math.floor(edge)));
    }
}
