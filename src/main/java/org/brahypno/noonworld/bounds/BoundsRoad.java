package org.brahypno.noonworld.bounds;

import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class BoundsRoad {
    private static final String HOME = "noonworld:road_home";
    private static final TagKey<Structure> MARKETS = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "markets"));

    private BoundsRoad() {}

    static double chance(BlockPos pos) {
        double d = Math.max(Math.abs((double) pos.getX()), Math.abs((double) pos.getZ()));
        return (d * d + 1_000_000) / (d * d + 100_000_000);
    }

    static boolean active(long seed, BlockPos pos, double borderDistance) {
        if (borderDistance <= 0) return false;
        if (borderDistance <= 4) return true;
        long key = seed ^ pos.getX() * 341873128712L ^ pos.getZ() * 132897987541L;
        return new Random(key).nextDouble() < chance(pos);
    }

    static boolean arch(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Blocks.LODESTONE)
                || !level.getBlockState(pos.above(5)).is(Blocks.CHISELED_STONE_BRICKS)) return false;
        for (Direction axis : new Direction[]{Direction.NORTH, Direction.EAST}) {
            if (level.getBlockState(pos.above().relative(axis, 2)).is(Blocks.CHISELED_STONE_BRICKS)
                    && level.getBlockState(pos.above().relative(axis.getOpposite(), 2)).is(Blocks.CHISELED_STONE_BRICKS))
                return true;
        }
        return false;
    }

    static BlockPos market(ServerLevel level, BlockPos origin) {
        var found = level.findNearestMapStructure(MARKETS, origin, 2, false);
        if (found == null || !level.getWorldBorder().isWithinBounds(found)) return null;
        for (var start : level.getChunkAt(found).getAllStarts().values()) {
            if (!start.isValid() || !level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .wrapAsHolder(start.getStructure()).is(MARKETS)) continue;
            // Use the actual piece, not the terrain adaptation margin or the map marker.
            var box = start.getPieces().get(0).getBoundingBox();
            var center = box.getCenter().atY(box.minY());
            if (arch(level, center)) return center;
        }
        return null;
    }

    static BlockPos landing(ServerLevel level, BlockPos stone) {
        for (BlockPos floor : BlockPos.withinManhattan(stone, 2, 0, 2)) {
            BlockPos feet = floor.above();
            var box = new AABB(feet).expandTowards(0, 1, 0).deflate(0.01);
            if (!level.getWorldBorder().isWithinBounds(box) || level.isOutsideBuildHeight(feet.above())) continue;
            var state = level.getBlockState(floor);
            if (!state.isFaceSturdy(level, floor, Direction.UP) || !state.getFluidState().isEmpty()
                    || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) continue;
            if (level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above()) && level.noCollision(box)) return feet;
        }
        return null;
    }

    private record Step(ResourceKey<Level> level, Vec3 position) {}
    private static final Map<ServerPlayer, Step> STEPS = new WeakHashMap<>();

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        boolean immersive = ModList.get().isLoaded("immersive_portals");
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!Bounds.allowsRoad(player.level().dimension()) || !player.isAlive() || player.isSpectator()
                    || player.isPassenger() || player.isVehicle() || !player.canChangeDimensions()) {
                STEPS.remove(player);
                continue;
            }
            if (immersive) {
                if ((player.tickCount + player.getId()) % 10 == 0 && !RoadPassage.nearby(player))
                    approach(player);
            } else {
                var last = STEPS.put(player, new Step(player.level().dimension(), player.position()));
                if (last != null && last.level == player.level().dimension() && !last.position.equals(player.position()))
                    walk(player, last.position);
            }
        }
    }

    // Skip whole chunk sections whose palette cannot contain a threshold.
    // getChunkNow never brings an unloaded neighbour into memory.
    private static boolean hasStone(ServerLevel level, BlockPos at, int radius, int upper) {
        int low = Math.max(at.getY() - 3, level.getMinBuildHeight());
        int high = Math.min(at.getY() + upper, level.getMaxBuildHeight() - 1);
        for (int x = (at.getX() - radius) >> 4; x <= (at.getX() + radius) >> 4; x++) {
            for (int z = (at.getZ() - radius) >> 4; z <= (at.getZ() + radius) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (int y = low >> 4; y <= high >> 4; y++) {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(y));
                    if (section.maybeHas(s -> s.is(Blocks.LODESTONE))) return true;
                }
            }
        }
        return false;
    }

    private static void approach(ServerPlayer player) {
        var level = player.serverLevel();
        var at = player.blockPosition();
        if (!hasStone(level, at, 9, 1)) return;
        // Search only loaded terrain near foot level. A view never counts as a trip.
        for (var stone : BlockPos.withinManhattan(at.below(), 9, 2, 9)) {
            if (!level.hasChunkAt(stone) || !arch(level, stone) || !RoadPassage.clear(level, stone)) continue;
            if (travel(player, stone.immutable(), true)) return;
        }
    }

    static boolean crosses(BlockPos stone, Direction normal, Vec3 previous, Vec3 now) {
        if (previous.distanceToSqr(now) > 4) return false;
        Vec3 axis = Vec3.atLowerCornerOf(normal.getNormal());
        Vec3 a = previous.subtract(stone.getCenter());
        Vec3 b = now.subtract(stone.getCenter());
        double before = a.dot(axis), after = b.dot(axis);
        if (!(before < 0 && after >= 0 || before > 0 && after <= 0)) return false;
        Vec3 hit = a.lerp(b, before / (before - after));
        return Math.abs(hit.x) < 1.5 && Math.abs(hit.z) < 1.5 && hit.y >= .49 && hit.y < 3.5;
    }

    private static void walk(ServerPlayer player, Vec3 previous) {
        var level = player.serverLevel();
        var at = player.blockPosition();
        if (previous.distanceToSqr(player.position()) > 4 || !hasStone(level, at, 2, -1)) return;
        for (var stone : BlockPos.betweenClosed(at.offset(-2, -3, -2), at.offset(2, -1, 2))) {
            if (level.hasChunkAt(stone) && arch(level, stone)
                    && crosses(stone, RoadPassage.normal(level, stone), previous, player.position())
                    && travel(player, stone.immutable(), false)) return;
        }
    }

    private static boolean travel(ServerPlayer player, BlockPos pos, boolean immersive) {
        var from = player.serverLevel();
        boolean returning = from.dimension() == Bounds.LEVEL;
        var to = from.getServer().getLevel(returning ? Level.OVERWORLD : Bounds.LEVEL);
        if (to == null || !from.getWorldBorder().isWithinBounds(pos)) return false;
        BlockPos target;
        if (returning) {
            var progress = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            if (!progress.contains(HOME, Tag.TAG_LONG)) return false;
            target = BlockPos.of(progress.getLong(HOME));
            if (!to.getWorldBorder().isWithinBounds(target) || !arch(to, target)) return false;
        } else {
            double distance = from.getWorldBorder().getDistanceToBorder(pos.getX() + .5, pos.getZ() + .5);
            if (!active(from.getSeed(), pos, distance)) return false;
            target = market(to, pos);
        }
        if (target == null) return false;
        if (immersive) return RoadPassage.open(player, pos, to, target);
        var feet = landing(to, target);
        if (feet == null || !net.minecraftforge.common.ForgeHooks.onTravelToDimension(player, to.dimension()))
            return false;
        var exit = RoadPassage.normal(to, target);
        float yaw = player.getYRot() + (exit.getAxis() == RoadPassage.normal(from, pos).getAxis() ? 0 : 90);
        player.teleportTo(to, feet.getX() + .5, feet.getY(), feet.getZ() + .5, yaw, player.getXRot());
        if (player.serverLevel() != to) return false;
        player.fallDistance = 0;
        STEPS.remove(player);
        arrived(player, returning, pos);
        return true;
    }

    static void arrived(ServerPlayer player, boolean returning, BlockPos pos) {
        var root = player.getPersistentData();
        var progress = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (returning) progress.remove(HOME);
        else progress.putLong(HOME, pos.asLong());
        root.put(Player.PERSISTED_NBT_TAG, progress);
    }
}
