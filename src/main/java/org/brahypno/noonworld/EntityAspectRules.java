package org.brahypno.noonworld;

import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Player;

final class EntityAspectRules {
    private static final TagKey<EntityType<?>> CATS = tag("cats");
    private static final TagKey<EntityType<?>> WINTER_VITALITY = tag("winter_vitality");
    private static final TagKey<EntityType<?>> AQUATIC = tag("aquatic");

    private static TagKey<EntityType<?>> tag(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, name));
    }

    private EntityAspectRules() {}

    // Only read a supplier after confirming that this type has living attributes.
    @SuppressWarnings("unchecked")
    static void apply(EntityType<?> type, LivingEntity entity, Map<Aspect, Integer> values) {
        if (type == EntityType.PLAYER || type == EntityType.ARMOR_STAND || entity instanceof Player
                || !DefaultAttributes.hasSupplier(type)) return;
        AttributeSupplier attributes = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
        if (attributes == null || !attributes.hasAttribute(Attributes.MAX_HEALTH)) return;

        // Ignore temporary modifiers, equipment and wounds. A mob may have its own base health.
        double health = entity == null ? attributes.getBaseValue(Attributes.MAX_HEALTH)
                : entity.getAttributeBaseValue(Attributes.MAX_HEALTH);
        boolean undead = type.is(WINTER_VITALITY) || (entity != null && entity.getMobType() == MobType.UNDEAD);
        boolean aquatic = type.is(AQUATIC) || entity instanceof WaterAnimal
                || (entity != null && entity.getMobType() == MobType.WATER) || switch (type.getCategory()) {
            case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS -> true;
            default -> false;
        };
        if (aquatic) values.merge(Aspect.MOON, 1, Math::max);
        if (entity instanceof WoodlandMob mob && mob.large()) {
            values.merge(mob.largeAspect(),1,Integer::sum);
        }
        if (health > 0 && Double.isFinite(health)) {
            int level = vitality(health);
            if (!undead && type.is(CATS)) {
                level = (level + 1) / 2;
                values.merge(Aspect.GRAIL, level, Math::max);
            }
            values.merge(undead ? Aspect.WINTER : Aspect.HEART, level, Math::max);
        }
        if (type.getCategory() == MobCategory.MONSTER && attributes.hasAttribute(Attributes.ATTACK_DAMAGE)) {
            double attack = attributes.getBaseValue(Attributes.ATTACK_DAMAGE);
            if (attack >= 4) values.merge(Aspect.EDGE, Math.min(6, Math.getExponent(attack) - 1), Math::max);
        }
    }

    static int vitality(double health) {
        if (health < 20) return 1;
        if (health < 40) return 2;
        if (health < 80) return 3;
        if (health < 160) return 4;
        if (health < 320) return 5;
        if (health < 640) return 6;
        if (health < 1280) return 7;
        return 8;
    }
}
