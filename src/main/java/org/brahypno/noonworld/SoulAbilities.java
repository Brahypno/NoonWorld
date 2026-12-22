package org.brahypno.noonworld;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static org.brahypno.noonworld.SoulEffect.*;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class SoulAbilities {
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void resist(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.getEntity() == null && !source.is(DamageTypeTags.IS_PROJECTILE)) return;
        float damage = event.getAmount();
        event.setAmount(Math.max(damage / 2, damage - (float) RESILIENCE.value(player)));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void drain(LivingDamageEvent event) {
        var target = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)
                || target == player || target instanceof ArmorStand) return;
        double healing = Math.min(event.getAmount(), target.getHealth()) * DRAIN.value(player);
        if (healing > 0) player.heal((float) healing);
    }

    @SubscribeEvent
    public static void visibility(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player player && event.getLookingEntity() instanceof Enemy
                && event.getLookingEntity() instanceof Mob mob && mob.getTarget() != player)
            event.modifyVisibility(1 - CONCEALMENT.value(player));
    }

    public static void discount(Player player, MerchantOffers offers) {
        double factor = 1 - DISCOUNT.value(player);
        for (var offer : offers) {
            int price = offer.getCostA().getCount();
            int reduced = Math.max(1, (int) Math.round(price * factor));
            if (reduced < price) offer.addToSpecialPriceDiff(reduced - price);
        }
    }

    // Only change the threshold. The original levels still determine the enchantments.
    public static int[] requirements(Player player, int[] costs) {
        double discount = ENCHANTING.value(player);
        if (discount == 0) return costs;
        int[] levels = costs.clone();
        for (int i = 0; i < levels.length; i++) {
            if (levels[i] > 0) levels[i] = Math.max(i + 1, (int) Math.round(levels[i] * (1 - discount)));
        }
        return levels;
    }

    public static int[] apotheosisRequirements(Player player, int[] costs) {
        int[] levels = requirements(player, costs);
        if (levels == costs) return levels;
        // Apotheosis charges the XP for the original top levels, even with a lower threshold.
        for (int i = 0; i < costs.length; i++) {
            int price = pointsAtLevel(costs[i]) - pointsAtLevel(Math.max(0, costs[i] - i - 1)) - 1;
            while (levels[i] < costs[i] && pointsAtLevel(levels[i]) < price) levels[i]++;
        }
        return levels;
    }

    @SubscribeEvent
    public static void mine(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !player.isCreative()
                && !player.isSpectator() && event.getState().is(Tags.Blocks.ORES))
            event.setExpToDrop(generated(player, event.getExpToDrop()));
    }

    @SubscribeEvent
    public static void drops(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof Player player) {
            event.setDroppedExperience((int) Math.floor(event.getDroppedExperience() * (1 - RETENTION.value(player))));
        } else if (event.getAttackingPlayer() instanceof ServerPlayer player) {
            event.setDroppedExperience(generated(player, event.getDroppedExperience()));
        }
    }

    // Never scale XP deposits, withdrawals, or orb collection.
    private static int generated(ServerPlayer player, int points) {
        if (points <= 0 || player instanceof FakePlayer) return points;
        double rate = EXPERIENCE.value(player);
        if (rate == 0) return points;
        var data = player.getPersistentData();
        String key = "noonworld:experienceFraction";
        double extra = points * rate + data.getDouble(key);
        int whole = (int) Math.floor(extra + 1e-9);
        data.putDouble(key, extra - whole);
        return points + whole;
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getEntity() instanceof ServerPlayer player)
                || SoulEffect.enchantingMode(player)) return;
        var original = event.getOriginal();
        int kept = (int) Math.floor(points(original) * RETENTION.value(original));
        int missing = kept - points(player);
        if (missing > 0) player.giveExperiencePoints(missing);
    }

    // totalExperience is stale after spending levels at an anvil or enchanting table.
    static int points(Player player) {
        return pointsAtLevel(player.experienceLevel) + Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
    }

    private static int pointsAtLevel(double level) {
        double base = level <= 16 ? level * (level + 6)
                : level <= 31 ? (5 * level * level - 81 * level + 720) / 2
                : (9 * level * level - 325 * level + 4440) / 2;
        return (int) base;
    }
}
