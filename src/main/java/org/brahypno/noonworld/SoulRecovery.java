package org.brahypno.noonworld;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

final class SoulRecovery {
    private static final String RATE_KEY = "recoveryRate";
    private static final String NEXT = "nextRecovery";

    static double rate(Player player) {
        return SoulEffect.RECOVERY.value(player);
    }

    // All pending deadlines share the same rate. Recalculate only the unfinished portion.
    static void schedule(CompoundTag souls, long now, double rate) {
        double previous = souls.getDouble(RATE_KEY);
        double next = Double.POSITIVE_INFINITY;
        for (Soul soul : Soul.values()) {
            var entry = souls.getCompound(soul.id);
            if (entry.getInt("spent") <= 0) continue;
            double deadline = entry.getDouble("recovery");
            if (!entry.contains("recovery")) {
                deadline = now + SoulEffect.TICKS.get() / rate;
            } else if (previous != rate) {
                deadline = now + Math.max(0, deadline - now) * previous / rate;
            }
            entry.putDouble("recovery", deadline);
            next = Math.min(next, deadline);
        }
        if (Double.isFinite(next)) {
            souls.putDouble(RATE_KEY, rate);
            souls.putDouble(NEXT, next);
        } else {
            souls.remove(RATE_KEY);
            souls.remove(NEXT);
        }
    }

    static boolean pending(ServerPlayer player) {
        return Aspects.base(player).getCompound("souls").contains(NEXT);
    }

    static boolean tick(ServerPlayer player) {
        var souls = Aspects.base(player).getCompound("souls");
        if (!souls.contains(NEXT)) return false;
        long now = player.level().getGameTime();
        if (now < souls.getDouble(NEXT)) {
            if (rate(player) != souls.getDouble(RATE_KEY)) Noonworld.sync(player);
            return true;
        }
        for (Soul soul : Soul.values()) {
            var entry = souls.getCompound(soul.id);
            if (entry.getInt("spent") > 0 && entry.getDouble("recovery") <= now) {
                entry.putInt("spent", 0);
                entry.remove("recovery");
            }
        }
        Noonworld.sync(player);
        return pending(player);
    }
}
