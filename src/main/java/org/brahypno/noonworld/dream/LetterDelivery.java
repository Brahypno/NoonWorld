package org.brahypno.noonworld.dream;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.tags.BlockTags;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.level.SleepFinishedTimeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Aspect;
import org.brahypno.noonworld.Aspects;
import org.brahypno.noonworld.DreamWay;
import org.brahypno.noonworld.Noonworld;

/** Learn the route on a subsequent night without starting a dream. */
@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class LetterDelivery {
    private static final String KEY = "noonworld:letter_delivery";

    private LetterDelivery() {}

    static boolean skippedNight(long before, long after) {
        long tick = Math.floorMod(before, 24000);
        return tick >= 12000 && tick < 23500 && after > before
                && Math.floorDiv(after, 24000) > Math.floorDiv(before, 24000);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void sunrise(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (!skippedNight(level.getDayTime(), event.getNewTime())) return;
        // The vanilla skip is signalled before players are removed from their beds.
        // Check individuals too: multiplayer sleep thresholds can wake late arrivals.
        for (ServerPlayer player : level.players()) {
            if (!player.isSleepingLongEnough() || player.isSpectator() || !player.isAlive()) continue;
            var bed = player.getSleepingPos();
            if (bed.isEmpty() || !level.getBlockState(bed.get()).is(BlockTags.BEDS)) continue;
            CompoundTag root = player.getPersistentData();
            CompoundTag persistent = root.getCompound(Player.PERSISTED_NBT_TAG);
            CompoundTag progress = persistent.getCompound(KEY);
            if (progress.getBoolean("delivered")) {
                learnFromHands(player);
                continue;
            }
            boolean deliver = finishNight(progress, player.getRandom().nextInt(100));
            persistent.put(KEY, progress);
            root.put(Player.PERSISTED_NBT_TAG, persistent);
            if (deliver) {
                ItemStack letter = DreamLetter.write(player.getGameProfile().getName());
                player.getInventory().placeItemBackInInventory(letter);
            }
        }
    }

    static void learnFromHands(Player player) {
        if (!DreamWay.WOOD.knownBy(player) && holdsGuide(player.getMainHandItem(), player.getOffhandItem())) {
            DreamWay.learnWood(player);
        }
    }

    static boolean holdsGuide(ItemStack main, ItemStack off) {
        return guides(main) || guides(off);
    }

    private static boolean guides(ItemStack stack) {
        var powers = Aspects.provided(stack);
        return powers.getOrDefault(Aspect.LANTERN, 0) > 0
                || powers.getOrDefault(Aspect.MOTH, 0) > 0
                || powers.getOrDefault(Aspect.KNOCK, 0) > 0;
    }

    static boolean finishNight(CompoundTag progress, int roll) {
        if (progress.getBoolean("delivered")) return false;
        int nights = progress.getInt("nights") + 1;
        progress.putInt("nights", nights);
        if (roll >= (nights == 1 ? 20 : nights == 2 ? 50 : 100)) return false;
        progress.putBoolean("delivered", true);
        return true;
    }
}
