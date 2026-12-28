package org.brahypno.noonworld.bounds;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

/** Records server-built arches and open-air milestones. Peers are always in the other waking dimension. */
final class RoadExits extends SavedData {
    private static final int RADIUS = 16;
    private final Map<BlockPos, BlockPos> peers = new HashMap<>();

    private final Map<BlockPos, Set<BlockPos>> bySource = new HashMap<>();

    private void link(BlockPos pos, BlockPos source) {
        var old = peers.put(pos, source);
        if (old != null) {
            var sites = bySource.get(old);
            sites.remove(pos);
            if (sites.isEmpty()) bySource.remove(old);
        }
        bySource.computeIfAbsent(source, key -> new HashSet<>()).add(pos);
    }

    static RoadExits get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(RoadExits::load, RoadExits::new, "noonworld_road_exits");
    }

    BlockPos peer(BlockPos pos) {
        return peers.get(pos);
    }

    static RoadExits load(CompoundTag tag) {
        var data = new RoadExits();
        for (var entry : tag.getList("Arches", Tag.TAG_COMPOUND)) {
            var arch = (CompoundTag) entry;
            data.link(BlockPos.of(arch.getLong("At")), BlockPos.of(arch.getLong("Peer")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        var entries = new ListTag();
        peers.forEach((pos, peer) -> {
            var entry = new CompoundTag();
            entry.putLong("At", pos.asLong());
            entry.putLong("Peer", peer.asLong());
            entries.add(entry);
        });
        tag.put("Arches", entries);
        return tag;
    }

    static BlockPos themed(ServerLevel level, BlockPos source, Way way) {
        return themed(level, source, way, false);
    }

    static BlockPos themed(ServerLevel level, BlockPos source, Way way, boolean sailing) {
        var data = get(level);
        for (var pos : data.bySource.getOrDefault(source, Set.of())) {
            if (level.getWorldBorder().isWithinBounds(pos)
                    && Way.at(level, pos) == way && (sailing || RoadPassage.platform(level, pos))) return pos;
        }
        var site = way.place(level, source);
        if (site == null || !sailing && !RoadPassage.clear(level, site)) return null;
        data.link(site, source.immutable());
        data.setDirty();
        return site;
    }

    static BlockPos resolve(ServerLevel level, BlockPos original, BlockPos source, Direction normal) {
        if (!Bounds.allowsRoad(level.dimension())) return null;
        var border = level.getWorldBorder();
        if (border.isWithinBounds(original) && BoundsRoad.entrance(level, original)) return original;
        if (border.getSize() < 5) return null;
        double margin = Math.min(4, border.getSize() / 2);
        int x = Mth.floor(Mth.clamp(original.getX() + .5, border.getMinX() + margin, border.getMaxX() - margin));
        int z = Mth.floor(Mth.clamp(original.getZ() + .5, border.getMinZ() + margin, border.getMaxZ() - margin));
        var center = new BlockPos(x, original.getY(), z);
        var data = get(level);
        var existing = data.nearest(level, center, source);
        if (existing != null) return existing;
        var site = site(level, center);
        if (site == null) return null;
        build(level, site, normal);
        if (!RoadPassage.clear(level, site)) return null;
        data.link(site, source.immutable());
        data.setDirty();
        return site;
    }

    private BlockPos nearest(ServerLevel level, BlockPos center, BlockPos source) {
        var candidates = new HashSet<>(bySource.getOrDefault(source, Set.of()));
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var tag = level.dimension() == Bounds.LEVEL ? BoundsRoad.MARKETS : BoundsRoad.WAYS;
        var chunk = new ChunkPos(center);
        for (int x = chunk.x - 1; x <= chunk.x + 1; x++) {
            for (int z = chunk.z - 1; z <= chunk.z + 1; z++) {
                var at = new ChunkPos(x, z);
                if (!level.getWorldBorder().isWithinBounds(at)) continue;
                for (var start : level.structureManager().startsForStructure(at,
                        structure -> registry.wrapAsHolder(structure).is(tag))) {
                    var pos = BoundsRoad.threshold(level, start);
                    if (pos == null) continue;
                    double distance = level.getWorldBorder().getDistanceToBorder(pos.getX() + .5, pos.getZ() + .5);
                    if (level.dimension() == Bounds.LEVEL || BoundsRoad.active(level.getSeed(), pos, distance))
                        candidates.add(pos);
                }
            }
        }
        return candidates.stream().filter(pos -> Math.abs(pos.getX() - center.getX()) <= RADIUS
                        && Math.abs(pos.getZ() - center.getZ()) <= RADIUS)
                .filter(pos -> level.getWorldBorder().isWithinBounds(pos) && Way.at(level, pos) == Way.ARCH && RoadPassage.clear(level, pos))
                .min(Comparator.comparingDouble(center::distSqr)).orElse(null);
    }

    // Keep the full footprint inside the border. Prefer a flat approach, then
    // bridge a drop or water with a freestanding deck. Never excavate a build.
    private static BlockPos site(ServerLevel level, BlockPos center) {
        BlockPos deck = null;
        double best = Double.POSITIVE_INFINITY;
        for (var column : BlockPos.withinManhattan(center, RADIUS, 0, RADIUS)) {
            if (level.getWorldBorder().getDistanceToBorder(column.getX() + .5, column.getZ() + .5) < 2.5) continue;
            level.getChunkAt(column);
            var pos = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, column);
            if (pos.getY() <= level.getMinBuildHeight())
                pos = pos.atY(Mth.clamp(center.getY(), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 6));
            double score = center.distSqr(pos);
            if (!free(level, pos)) continue;
            if (RoadPassage.platform(level, pos.below())) return pos;
            if (score < best) {
                deck = pos;
                best = score;
            }
        }
        return deck;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos.above(5))) return false;
        var min = pos.offset(-2, 0, -2);
        var max = pos.offset(2, 5, 2);
        for (var block : BlockPos.betweenClosed(min, max))
            if (!level.isEmptyBlock(block)) return false;
        return level.getEntities(null, new AABB(min, max.offset(1, 1, 1))).isEmpty();
    }

    private static void build(ServerLevel level, BlockPos pos, Direction normal) {
        var across = normal.getClockWise();
        for (var floor : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2)))
            level.setBlockAndUpdate(floor, Blocks.STONE_BRICKS.defaultBlockState());
        // Leave room to walk clear of the plane even above water or a ravine.
        for (var direction : new Direction[]{normal, normal.getOpposite()}) {
            for (int i = 3; i <= 4; i++) {
                var row = pos.relative(direction, i);
                if (level.getWorldBorder().getDistanceToBorder(row.getX() + .5, row.getZ() + .5) < .5) break;
                for (int j = -1; j <= 1; j++) {
                    var block = row.relative(across, j);
                    if (!level.isEmptyBlock(block)) continue;
                    boolean supported = level.getBlockState(block.below()).isFaceSturdy(level, block.below(), Direction.UP);
                    if (supported && i == 4) continue;
                    var state = (supported ? Blocks.STONE_BRICK_SLAB : Blocks.STONE_BRICKS).defaultBlockState();
                    if (level.isUnobstructed(state, block, net.minecraft.world.phys.shapes.CollisionContext.empty()))
                        level.setBlockAndUpdate(block, state);
                }
            }
        }
        // Wild Bounds roads have two lit milestones, with open sky above the path.
        if (level.dimension() == Bounds.LEVEL) {
            for (int side : new int[]{-2, 2}) {
                var marker = pos.relative(across, side);
                level.setBlockAndUpdate(marker.above(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                level.setBlockAndUpdate(marker.above(2), Blocks.LANTERN.defaultBlockState());
            }
            level.setBlockAndUpdate(pos, Blocks.LODESTONE.defaultBlockState());
            return;
        }
        for (int side : new int[]{-2, 2}) {
            for (int y = 1; y <= 4; y++) {
                var block = y == 1 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS;
                level.setBlockAndUpdate(pos.relative(across, side).above(y), block.defaultBlockState());
            }
        }
        for (int i = -2; i <= 2; i++) {
            var block = i == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS;
            level.setBlockAndUpdate(pos.relative(across, i).above(5), block.defaultBlockState());
        }
        level.setBlockAndUpdate(pos, Blocks.LODESTONE.defaultBlockState());
    }
}
