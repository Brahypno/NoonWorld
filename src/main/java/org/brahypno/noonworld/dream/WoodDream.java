package org.brahypno.noonworld.dream;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.SleepFinishedTimeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Aspect;
import org.brahypno.noonworld.Aspects;
import org.brahypno.noonworld.Noonworld;

/** Discovery only. Entering the Wood remains a separate, deliberate sleep action. */
@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class WoodDream {
    private static final String KEY = "noonworld:wood_dream";
    static final Aspect[] HINTS = {Aspect.LANTERN, Aspect.MOTH, Aspect.KNOCK};

    private WoodDream() {}

    public static boolean knowsWay(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY).getBoolean("known");
    }

    @SubscribeEvent
    public static void sunrise(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        // Fires before wake-up. Using the completed sleep avoids rewards for leaving the bed early.
        for (ServerPlayer player : level.players()) {
            if (!player.isSleeping() || player.isSpectator() || !player.isAlive() || knowsWay(player)) continue;
            CompoundTag root = player.getPersistentData();
            CompoundTag persistent = root.getCompound(Player.PERSISTED_NBT_TAG);
            CompoundTag progress = persistent.getCompound(KEY);
            Outcome result = finishNight(progress, player.getMainHandItem(), player.getOffhandItem(),
                    player.getRandom().nextInt(100));
            persistent.put(KEY, progress);
            root.put(Player.PERSISTED_NBT_TAG, persistent);
            if (result == Outcome.LETTER) {
                ItemStack letter = DreamLetter.write(player.getGameProfile().getName(),
                        HINTS[player.getRandom().nextInt(HINTS.length)]);
                if (!player.addItem(letter)) player.drop(letter, false);
            } else if (result == Outcome.LEARNED) {
                remember(player);
                player.sendSystemMessage(Component.translatable("dream.noonworld.remember"));
            }
        }
    }

    enum Outcome { NOTHING, LETTER, LEARNED }

    static Outcome finishNight(CompoundTag progress, ItemStack main, ItemStack off, int roll) {
        if (progress.getBoolean("known")) return Outcome.NOTHING;
        if (!progress.getBoolean("letter")) {
            int nights = progress.getInt("nights") + 1;
            progress.putInt("nights", nights);
            if (roll >= (nights == 1 ? 20 : nights == 2 ? 50 : 100)) return Outcome.NOTHING;
            progress.putBoolean("letter", true);
            return Outcome.LETTER;
        }
        if (!guides(main) && !guides(off)) return Outcome.NOTHING;
        progress.putBoolean("known", true);
        return Outcome.LEARNED;
    }

    private static boolean guides(ItemStack stack) {
        var aspects = Aspects.provided(stack);
        for (Aspect hint : HINTS) if (aspects.getOrDefault(hint, 0) > 0) return true;
        return false;
    }

    private static void remember(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof DreamLetter && stack.hasTag()
                    && player.getGameProfile().getName().equals(stack.getTag().getString("author"))) {
                stack.getOrCreateTag().putBoolean("remembered", true);
            }
        }
    }
}
