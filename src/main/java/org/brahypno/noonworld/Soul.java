package org.brahypno.noonworld;

import java.util.Locale;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import static org.brahypno.noonworld.Aspect.*;

public enum Soul {
    HEALTH(WINTER, Map.of(HEART, 1, NECTAR, 1, SCALE, 1)),
    PHOST(LANTERN, Map.of(LANTERN, 2, SKY, 1)),
    METTLE(null, Map.of(FORGE, 2, EDGE, 1)),
    FET(ROSE, Map.of(ROSE, 2, MOTH, 1)),
    SHAPT(KNOCK, Map.of(KNOCK, 2, FORGE, 1)),
    CHOR(HEART, Map.of(HEART, 2, GRAIL, 1)),
    EREB(NECTAR, Map.of(GRAIL, 2, EDGE, 1)),
    TRIST(EDGE, Map.of(MOTH, 2, MOON, 1)),
    WIST(SCALE, Map.of(WINTER, 2, LANTERN, 1));

    public final String id = name().toLowerCase(Locale.ROOT);
    public final Map<Aspect, Integer> powers;
    public final Aspect malady;

    Soul(Aspect malady, Map<Aspect, Integer> powers) {
        this.malady = malady;
        this.powers = powers;
    }

    public Component label() {
        return Component.translatable("soul.noonworld." + id);
    }

    public record State(int owned, int spent, int sick, double recovery) {
        public int active() {
            return owned - spent - sick;
        }
    }

    public State state(Player player) {
        var entry = Aspects.base(player).getCompound("souls").getCompound(id);
        int owned = net.minecraft.util.Mth.clamp(entry.getInt("owned"), this == HEALTH ? 1 : 0, 64);
        int sick = malady == null ? 0 : net.minecraft.util.Mth.clamp(entry.getInt("sick"), 0, owned);
        int spent = net.minecraft.util.Mth.clamp(entry.getInt("spent"), 0, owned - sick);
        return new State(owned, spent, sick, entry.getDouble("recovery"));
    }

    public static int contribution(LivingEntity entity, Aspect aspect) {
        if (!(entity instanceof Player player)) return 0;
        int sum = 0;
        for (Soul soul : values()) {
            if (!soul.powers.containsKey(aspect) && soul.malady != aspect) continue;
            State state = soul.state(player);
            sum += state.active() * soul.powers.getOrDefault(aspect, 0);
            if (soul.malady == aspect) sum += state.sick();
        }
        return sum;
    }

    public void set(ServerPlayer player, int owned, int spent, int sick) {
        if (owned < (this == HEALTH ? 1 : 0) || owned > 64 || spent < 0 || sick < 0
                || spent > owned || sick > owned - spent || (malady == null && sick != 0))
            throw new IllegalArgumentException("Invalid soul counts");
        State prior = state(player);
        boolean discovered = owned > 0 && prior.owned() == 0;
        var base = Aspects.base(player);
        var souls = base.getCompound("souls");
        var entry = new CompoundTag();
        entry.putInt("owned", owned);
        entry.putInt("spent", spent);
        entry.putInt("sick", sick);
        if (spent > 0 && prior.spent() == spent) entry.putDouble("recovery", prior.recovery());
        souls.put(id, entry);
        base.put("souls", souls);
        Aspects.store(player, base);
        if (discovered) SoulDiscoveries.award(player, this);
        Noonworld.sync(player, this);
    }

    public void setSick(ServerPlayer player, int sick) {
        State prior = state(player);
        set(player, prior.owned(), prior.spent(), sick);
    }
}
