package org.brahypno.noonworld.bounds;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

/** Temporary, private views of a road. Only the player's completed trip is persistent. */
@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public record RoadPassage(Entity entrance, Entity exit, BlockPos source, BlockPos destination, long expires) {
    static final String TAG = "noonworld.temporary_road";
    private static final Map<UUID, RoadPassage> ACTIVE = new HashMap<>();

    static boolean nearby(ServerPlayer player) {
        var pair = ACTIVE.get(player.getUUID());
        if (pair == null) return false;
        var portal = pair.entrance.level() == player.level() ? pair.entrance : pair.exit;
        return portal.level() == player.level() && player.distanceToSqr(portal) < 16 * 16;
    }

    static boolean open(ServerPlayer player, BlockPos a, ServerLevel to, BlockPos b) {
        if (!ModList.get().isLoaded("immersive_portals")) return false;
        var from = player.serverLevel();
        UUID id = player.getUUID();
        remove(id);
        if (!clear(from, a) || !clear(to, b)) return false;
        var facing = normal(from, a);
        var delta = player.position().subtract(a.getCenter());
        if (delta.dot(net.minecraft.world.phys.Vec3.atLowerCornerOf(facing.getNormal())) < 0) facing = facing.getOpposite();
        try {
            var pair = ImmersiveRoad.spawn(id, from, a, facing, to, b, normal(to, b));
            if (pair == null) return false;
            ACTIVE.put(id, pair);
            return true;
        } catch (RuntimeException | LinkageError error) {
            LogUtils.getLogger().warn("Cannot open Immersive Portals passage", error);
            return false;
        }
    }

    static Direction normal(Level level, BlockPos stone) {
        return level.getBlockState(stone.above().east(2)).is(Blocks.CHISELED_STONE_BRICKS)
                ? Direction.SOUTH : Direction.EAST;
    }

    static boolean clear(Level level, BlockPos stone) {
        return BoundsRoad.arch(level, stone) && platform(level, stone);
    }

    static boolean platform(Level level, BlockPos stone) {
        if (level.isOutsideBuildHeight(stone) || level.isOutsideBuildHeight(stone.above(4))) return false;
        for (var floor : BlockPos.betweenClosed(stone.offset(-1, 0, -1), stone.offset(1, 0, 1))) {
            var state = level.getBlockState(floor);
            if (level.getWorldBorder().getDistanceToBorder(floor.getX() + .5, floor.getZ() + .5) < .5 || !state.isFaceSturdy(level, floor, Direction.UP)
                    || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)
                    || state.is(Blocks.CACTUS) || !state.getFluidState().isEmpty()) return false;
            for (int y = 1; y <= 4; y++) if (!level.isEmptyBlock(floor.above(y))) return false;
        }
        return true;
    }

    @SubscribeEvent
    public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var pair = ACTIVE.get(player.getUUID());
        if (pair == null) return;
        boolean forward = event.getFrom() == pair.entrance.level().dimension();
        var arrival = forward ? pair.exit : pair.entrance;
        if (arrival.level() == player.serverLevel() && player.distanceToSqr(arrival) < 36) {
            boolean home = event.getTo() == Level.OVERWORLD;
            BoundsRoad.arrived(player, home, forward ? pair.source : pair.destination,
                    forward ? pair.destination : pair.source);
        } else remove(player.getUUID());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE.isEmpty()) return;
        ACTIVE.entrySet().removeIf(entry -> {
            var pair = entry.getValue();
            var player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player != null && player.isAlive() && pair.entrance.level().getGameTime() < pair.expires
                    && valid(pair.entrance, pair.source) && valid(pair.exit, pair.destination)) return false;
            pair.close();
            return true;
        });
    }

    private static boolean valid(Entity entity, BlockPos at) {
        return !entity.isRemoved() && Bounds.loaded((ServerLevel) entity.level(), at, 2)
                && clear(entity.level(), at);
    }

    @SubscribeEvent
    public static void load(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(TAG)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) remove(player.getUUID());
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        ACTIVE.values().forEach(RoadPassage::close);
        ACTIVE.clear();
    }

    private static void remove(UUID player) {
        RoadPassage pair = ACTIVE.remove(player);
        if (pair != null) pair.close();
    }

    void close() {
        entrance.discard();
        exit.discard();
    }
}
