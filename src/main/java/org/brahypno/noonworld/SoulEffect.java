package org.brahypno.noonworld;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

public enum SoulEffect {
    HEALTH(Soul.HEALTH, "extraHealth", () -> Attributes.MAX_HEALTH, 20, 1024),
    VISION(Soul.PHOST, "dark_vision", .6, .85),
    EXPERIENCE(Soul.PHOST, "experience_bonus", .4, 1),
    RESILIENCE(Soul.METTLE, "damage_reduction", 2, 6),
    CONCEALMENT(Soul.FET, "concealment", .3, .6),
    DISCOUNT(Soul.SHAPT, "trade_discount", .3, .6),
    SPEED(Soul.CHOR, "attackSpeed", () -> Attributes.ATTACK_SPEED, 1, 2),
    REGEN(Soul.CHOR, "food_healing", .5, 1),
    DRAIN(Soul.EREB, "life_steal", .15, .6),
    RECOVERY(Soul.TRIST, "soul_recovery_rate", .25, 1024),
    RETENTION(Soul.WIST, "experience_retention", .5, 1),
    ENCHANTING(Soul.WIST, "enchanting_discount", .2, .8);

    private static class Registration {
        static final DeferredRegister<Attribute> CUSTOM =
                DeferredRegister.create(ForgeRegistries.ATTRIBUTES, Noonworld.MODID);
        static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    }

    static final ForgeConfigSpec.IntValue TICKS = Registration.BUILDER
            .defineInRange("recoveryTicks", 24000, 20, 1728000);
    private static final ForgeConfigSpec.DoubleValue SICK_PENALTY = Registration.BUILDER
            .defineInRange("health.sickPenalty", 8.0, 0, 1024);
    static final ForgeConfigSpec CONFIG = Registration.BUILDER.build();

    private final Soul soul;
    private final Supplier<Attribute> attribute;
    private final UUID id;
    private final ForgeConfigSpec.DoubleValue bonus;
    private final double cap;

    SoulEffect(Soul soul, String key, double amount, double cap) {
        this(soul, key, Registration.CUSTOM.register(key, () ->
                new RangedAttribute("attribute.noonworld." + key, soul == Soul.TRIST ? 1 : 0,
                        soul == Soul.TRIST ? .01 : 0, cap).setSyncable(true)), amount, cap);
    }

    SoulEffect(Soul soul, String key, Supplier<Attribute> attribute, double amount, double cap) {
        this.soul = soul;
        this.attribute = attribute;
        this.cap = cap;
        id = UUID.nameUUIDFromBytes(("noonworld:soul/" + key).getBytes(StandardCharsets.UTF_8));
        bonus = Registration.BUILDER.comment("Added per copy, capped at " + cap)
                .defineInRange(soul.id + "." + key, amount, 0, cap);
    }

    static void register(IEventBus bus) {
        Registration.CUSTOM.register(bus);
        bus.addListener((EntityAttributeModificationEvent event) ->
                Registration.CUSTOM.getEntries().forEach(attr -> event.add(EntityType.PLAYER, attr.get())));
    }

    public double value(Player player) {
        return player.getAttributeValue(attribute.get());
    }

    double amount(Soul.State state) {
        if (this == HEALTH)
            return Math.max(0, state.owned() - 1) * bonus.get() - state.sick() * SICK_PENALTY.get();
        return Math.min(cap, state.active() * bonus.get());
    }

    static boolean enchantingMode(Player player) {
        return player.level().getLevelData().isHardcore()
                || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
    }

    // keepInventory can change while the player remains online.
    static void updateWist(ServerPlayer player) {
        boolean enchanting = enchantingMode(player);
        var state = Soul.WIST.state(player);
        ENCHANTING.apply(player, enchanting ? ENCHANTING.amount(state) : 0);
        RETENTION.apply(player, enchanting ? 0 : RETENTION.amount(state));
    }

    static void refresh(ServerPlayer player, Soul changed) {
        for (var effect : values()) {
            if (effect.soul == Soul.WIST || changed != null && changed != effect.soul) continue;
            effect.apply(player, effect.amount(effect.soul.state(player)));
        }
        if (changed == null || changed == Soul.WIST) updateWist(player);
        SoulRecovery.schedule(Aspects.base(player).getCompound("souls"),
                player.level().getGameTime(), SoulRecovery.rate(player));
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private void apply(ServerPlayer player, double amount) {
        var instance = player.getAttribute(attribute.get());
        var old = instance.getModifier(id);
        if (old != null && old.getAmount() == amount) return;
        if (old != null) instance.removeModifier(old);
        if (amount != 0) instance.addPermanentModifier(new AttributeModifier(id,
                "noonworld." + soul.id, amount, AttributeModifier.Operation.ADDITION));
    }

    static void describe(Player player, Soul soul, List<Component> lines) {
        for (var effect : values()) {
            if (effect.soul != soul || effect == RECOVERY) continue;
            var attr = effect.attribute.get();
            var modifier = player.getAttribute(attr).getModifier(effect.id);
            if (modifier == null) continue;
            double amount = modifier.getAmount();
            boolean flat = effect == HEALTH || effect == SPEED || effect == RESILIENCE;
            String number = flat ? java.math.BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()
                    : Math.round(amount * 100) + "%";
            lines.add(Component.translatable(attr.getDescriptionId()).append(amount > 0 ? " +" : " ")
                    .append(number).withStyle(net.minecraft.ChatFormatting.AQUA));
        }
    }
}
