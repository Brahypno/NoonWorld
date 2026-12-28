package org.brahypno.noonworld.bounds;

import com.mojang.logging.LogUtils;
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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

/** A public seam, with the two decks facing each other and no rotation in transit. */
@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class BridgeRoad extends SavedData {
    static final ResourceKey<Structure> BRIDGE = ResourceKey.create(Registries.STRUCTURE, BoundsData.id("broken_bridge"));
    static final BlockPos PIVOT = new BlockPos(4, 0, 12);
    private final Map<BlockPos, Crossing> roads = new HashMap<>();
    private final Map<ChunkPos, Set<Crossing>> nearby = new HashMap<>();
    private final Set<Crossing> live = new HashSet<>();
    private final Map<BlockPos, Long> retry = new HashMap<>();

    static BridgeRoad get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                BridgeRoad::load, BridgeRoad::new, "noonworld_bridges");
    }

    private void index(BlockPos center, Crossing road) {
        var chunk = new ChunkPos(center);
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                nearby.computeIfAbsent(new ChunkPos(chunk.x + dx, chunk.z + dz), key -> new HashSet<>()).add(road);
    }

    private void add(Crossing road) {
        roads.put(road.home, road);
        index(road.home, road);
        index(road.away, road);
    }

    static BridgeRoad load(CompoundTag data) {
        var result = new BridgeRoad();
        for (var item : data.getList("Spans", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) item;
            result.add(new Crossing(BlockPos.of(entry.getLong("Home")), BlockPos.of(entry.getLong("Away")),
                    Direction.from2DDataValue(entry.getInt("Facing"))));
        }
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag data) {
        var entries = new ListTag();
        for (var road : roads.values()) {
            var entry = new CompoundTag();
            entry.putLong("Home", road.home.asLong());
            entry.putLong("Away", road.away.asLong());
            entry.putInt("Facing", road.facing.get2DDataValue());
            entries.add(entry);
        }
        data.put("Spans", entries);
        return data;
    }

    static BlockPos pivot(PoolElementStructurePiece piece) {
        return piece.getPosition().offset(PIVOT.rotate(piece.getRotation()));
    }

    private void discover(ServerLevel level, BlockPos floor, ServerLevel bounds) {
        var state = level.getBlockState(floor);
        if (!state.is(Blocks.SPRUCE_PLANKS) && !state.is(Blocks.STRIPPED_DARK_OAK_LOG)
                && !state.is(Blocks.LODESTONE) && !state.is(Blocks.STONE_BRICKS)) return;
        var start = level.structureManager().getStructureWithPieceAt(floor, BRIDGE);
        if (!start.isValid() || !(start.getPieces().get(0) instanceof PoolElementStructurePiece piece)) return;
        var home = pivot(piece);
        if (roads.containsKey(home) || retry.getOrDefault(home, 0L) > level.getGameTime()) return;
        var facing = piece.getRotation().rotate(Direction.SOUTH);
        double border = level.getWorldBorder().getDistanceToBorder(home.getX() + .5, home.getZ() + .5);
        if (!BoundsRoad.active(level.getSeed(), home, border) || !intact(level, home, facing)) return;
        var away = place(bounds, home, facing);
        if (away == null) {
            retry.put(home, level.getGameTime() + 1200);
            return;
        }
        retry.remove(home);
        add(new Crossing(home, away, facing));
        setDirty();
    }

    static BlockPos place(ServerLevel level, BlockPos home, Direction facing) {
        if (level.dimension() != Bounds.LEVEL) return null;
        var template = level.getStructureManager().get(BoundsData.id("bridge_landing")).orElseThrow();
        var rotation = Rotation.values()[Math.floorMod(facing.getOpposite().get2DDataValue(), 4)];
        var settings = new StructurePlaceSettings().setRotation(rotation);
        var anchor = BoundsRoad.wildTarget(level.getSeed(), home);
        var side = facing.getClockWise();
        // Survey a short stretch of shore or open ground. Grade only the approach.
        BlockPos overWater = null;
        for (int step = 0; step <= 24; step++) {
            var head = anchor.relative(side, (step % 2 == 0 ? 1 : -1) * ((step + 1) / 2) * 5);
            if (level.getWorldBorder().getDistanceToBorder(head.getX() + .5, head.getZ() + .5) < 16) continue;
            // Level.getHeight returns the build floor for an unloaded column.
            // Prepare the candidate before reading either its bank or the span.
            level.getChunkAt(head);
            var feet = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, head);
            boolean water = level.getBlockState(feet.below()).is(Blocks.WATER);
            if (water && overWater != null) continue;
            if (!water && (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                    || !level.getFluidState(feet.below()).isEmpty())) continue;
            var tip = head.relative(facing, -14);
            for (var end : new BlockPos[]{head, tip}) {
                level.getChunkAt(end.relative(side, -4));
                level.getChunkAt(end.relative(side, 4));
            }
            int y = feet.getY();
            for (int i = 0; i <= 14; i++)
                for (int j = -4; j <= 4; j++) {
                    var column = head.relative(facing, -i).relative(side, j);
                    y = Math.max(y, level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ()));
                }
            if (y > feet.getY() + 2 || level.isOutsideBuildHeight(y + 6)) continue;
            // Reserve a walkable way out beyond the awnings, not just space for the deck.
            if (!approach(level, head.atY(y), facing, water)) continue;
            var seam = head.atY(y).relative(facing, -12);
            var origin = seam.subtract(PIVOT.rotate(rotation));
            var box = template.getBoundingBox(settings, origin);
            boolean free = true;
            for (var cell : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(),
                    box.maxX(), box.maxY(), box.maxZ())) {
                if (!level.isEmptyBlock(cell)) {
                    free = false;
                    break;
                }
            }
            if (!free || !level.getEntities(null, AABB.of(box)).isEmpty()) continue;
            if (water) {
                overWater = seam;
                continue;
            }
            return install(level, seam, facing, settings);
        }
        return overWater == null ? null : install(level, overWater, facing, settings);
    }

    private static boolean approach(ServerLevel level, BlockPos head, Direction facing, boolean water) {
        for (int lane = -1; lane <= 1; lane++) {
            var start = head.relative(facing.getClockWise(), lane);
            int previous = start.getY();
            for (int step = 1; step <= 4; step++) {
                var column = start.relative(facing, step);
                level.getChunkAt(column);
                var surface = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, column).below();
                var state = level.getBlockState(surface);
                if (!(water && state.is(Blocks.WATER)) && (!state.isFaceSturdy(level, surface, Direction.UP)
                        || !state.getFluidState().isEmpty() || state.is(Blocks.MAGMA_BLOCK))) return false;
                int y = step == 4 ? surface.getY() : Math.max(surface.getY(), start.getY() - step);
                if (Math.abs(y - previous) > 1) return false;
                previous = y;
            }
        }
        return true;
    }

    private static BlockPos install(ServerLevel level, BlockPos seam, Direction facing, StructurePlaceSettings settings) {
        var template = level.getStructureManager().get(BoundsData.id("bridge_landing")).orElseThrow();
        var origin = seam.subtract(PIVOT.rotate(settings.getRotation()));
        var side = facing.getClockWise();
        if (!template.placeInWorld(level, origin, origin, settings, level.random, 2)) return null;
        for (int i : new int[]{3, 8, 12}) {
            for (int j : new int[]{-3, 3}) {
                var support = seam.relative(facing, i).relative(side, j);
                for (int depth = 1; depth <= 12; depth++) {
                    var cell = support.below(depth);
                    if (!level.isEmptyBlock(cell) && !level.getBlockState(cell).is(Blocks.WATER)) break;
                    level.setBlockAndUpdate(cell, Blocks.DARK_OAK_LOG.defaultBlockState());
                }
            }
        }
        for (int i = 1; i <= 3; i++) {
            for (int j = -2; j <= 2; j++) {
                var cell = seam.relative(facing, 12 + i).relative(side, j).below(i);
                if (level.isEmptyBlock(cell)) level.setBlockAndUpdate(cell, Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
        }
        return seam;
    }

    static boolean intact(ServerLevel level, BlockPos seam, Direction facing) {
        if (!level.getBlockState(seam).is(Blocks.LODESTONE)) return false;
        var side = facing.getClockWise();
        for (int i = -8; i <= 2; i++) {
            var row = seam.relative(facing, i);
            for (int j = -3; j <= 3; j++) {
                var cell = row.relative(side, j);
                if (!level.getWorldBorder().isWithinBounds(cell)
                        || !level.getBlockState(cell).isFaceSturdy(level, cell, Direction.UP)
                        || level.getBlockState(cell).is(Blocks.MAGMA_BLOCK)) return false;
                if (Math.abs(j) == 3) {
                    var rail = level.getBlockState(cell.above());
                    if (!rail.is(Blocks.DARK_OAK_FENCE) && !rail.is(Blocks.POLISHED_BLACKSTONE_BRICKS)) return false;
                } else if (i != 2) {
                    if (!level.isEmptyBlock(cell.above()) && !(i == -8
                            && level.getBlockState(cell.above()).is(Blocks.DARK_OAK_FENCE))) return false;
                    if (!level.isEmptyBlock(cell.above(2))) return false;
                }
            }
        }
        return true;
    }

    static void signal(ServerLevel level, BlockPos seam, Direction facing, int lights, boolean open) {
        var side = facing.getClockWise();
        for (int distance : new int[]{4, 8}) {
            for (int line : new int[]{-3, 3}) {
                var lamp = seam.relative(facing, -distance).relative(side, line).above(2);
                var state = level.getBlockState(lamp);
                boolean lit = lights * 4 >= distance;
                if (state.is(Blocks.REDSTONE_LAMP) && state.getValue(BlockStateProperties.LIT) != lit)
                    level.setBlock(lamp, state.setValue(BlockStateProperties.LIT, lit), 2);
            }
        }
        for (int i = -2; i <= 2; i++) {
            var gate = seam.relative(facing, -8).relative(side, i).above();
            if (open && level.getBlockState(gate).is(Blocks.DARK_OAK_FENCE)) level.removeBlock(gate, false);
            if (!open && level.isEmptyBlock(gate)) level.setBlockAndUpdate(gate, Blocks.DARK_OAK_FENCE.defaultBlockState());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var server = event.getServer();
        var world = server.overworld();
        var bounds = server.getLevel(Bounds.LEVEL);
        if (bounds == null) return;
        var data = get(world);
        long now = world.getGameTime();
        if (now % 5 == 0) {
            for (var player : server.getPlayerList().getPlayers()) {
                if (!Bounds.allowsRoad(player.level().dimension()) || player.isSpectator()) continue;
                if (player.level() == world) data.discover(world, player.blockPosition().below(), bounds);
                for (var road : data.nearby.getOrDefault(player.chunkPosition(), Set.of())) {
                    var seam = player.level() == world ? road.home : road.away;
                    if (seam.closerToCenterThan(player.position(), 19)) {
                        road.lastSeen = now;
                        data.live.add(road);
                    }
                }
            }
        }
        data.live.removeIf(road -> !road.update(world, bounds, now));
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        for (var road : get(event.getServer().overworld()).live) road.close();
    }

    private static final class Crossing {
        final BlockPos home;
        final BlockPos away;
        final Direction facing;
        long lastSeen;
        RoadPassage pair;
        boolean open;
        final Map<ServerPlayer, Vec3> steps = new java.util.WeakHashMap<>();

        Crossing(BlockPos home, BlockPos away, Direction facing) {
            this.home = home;
            this.away = away;
            this.facing = facing;
        }

        void close() {
            if (pair != null) pair.close();
            pair = null;
            steps.clear();
            open = false;
        }

        private static void prepare(ServerLevel level, BlockPos at) {
            level.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(at), 3, at);
            level.getChunkAt(at);
        }

        boolean update(ServerLevel world, ServerLevel bounds, long now) {
            if (now - lastSeen > 80) {
                signal(world, home, facing, 0, false);
                signal(bounds, away, facing.getOpposite(), 0, false);
                close();
                return false;
            }
            if (now % 40 == 0 || !open && now == lastSeen) {
                prepare(world, home);
                prepare(bounds, away);
            }
            long time = world.getDayTime() % 24000;
            boolean closing = time >= 23000;
            boolean ready = !closing || open && (world.players().stream().anyMatch(p -> onDeck(p, home, facing))
                    || bounds.players().stream().anyMatch(p -> onDeck(p, away, facing.getOpposite())));
            // A physical crossing rechecks both decks at the seam. Without a
            // live portal, only the five-tick signal update needs a full scan.
            if (ready && (pair != null || now % 5 == 0 || !open)) ready = intact(world, home, facing)
                    && intact(bounds, away, facing.getOpposite());
            if (pair != null && (pair.entrance().isRemoved() || pair.exit().isRemoved())) close();
            if (ready && !open && ModList.get().isLoaded("immersive_portals")) {
                try {
                    pair = ImmersiveRoad.bridge(world, home, facing, bounds, away);
                } catch (RuntimeException | LinkageError error) {
                    LogUtils.getLogger().warn("Bridge view unavailable, using ordinary crossing", error);
                }
            }
            if (!ready) close();
            open = ready;
            int lights = !ready || time >= 22960 ? 0 : time >= 22920 ? 1 : 2;
            if (now % 5 == 0) {
                signal(world, home, facing, lights, open);
                signal(bounds, away, facing.getOpposite(), lights, open);
            }
            if (open && pair == null) {
                walk(world, home, facing, bounds, away);
                walk(bounds, away, facing.getOpposite(), world, home);
            }
            return true;
        }

        private static boolean onDeck(ServerPlayer p, BlockPos seam, Direction direction) {
            if (p.isSpectator() || !p.isAlive()) return false;
            var delta = p.position().subtract(seam.getCenter());
            var along = delta.dot(Vec3.atLowerCornerOf(direction.getNormal()));
            var across = delta.dot(Vec3.atLowerCornerOf(direction.getClockWise().getNormal()));
            return along >= -8.8 && along <= 2.8 && Math.abs(across) < 3
                    && delta.y >= 0 && delta.y <= 3;
        }

        private void walk(ServerLevel from, BlockPos a, Direction direction, ServerLevel to, BlockPos b) {
            for (var p : java.util.List.copyOf(from.players())) {
                if (p.isSpectator() || p.isPassenger() || p.isVehicle() || !p.isAlive()
                        || !p.canChangeDimensions()) continue;
                var position = p.position();
                var previous = steps.put(p, position);
                if (previous == null || !onDeck(p, a, direction) || previous.distanceToSqr(position) > 4) continue;
                var axis = Vec3.atLowerCornerOf(direction.getNormal());
                var delta = position.subtract(a.getCenter());
                if (Math.abs(delta.dot(Vec3.atLowerCornerOf(direction.getClockWise().getNormal()))) > 2.5
                        || previous.subtract(a.getCenter()).dot(axis) >= 0 || delta.dot(axis) < 0
                        || Math.abs(delta.y - .5) > 1.5) continue;
                if (!intact(from, a, direction) || !intact(to, b, direction.getOpposite())) return;
                var target = b.getCenter().add(delta);
                p.teleportTo(to, target.x, target.y, target.z, p.getYRot(), p.getXRot());
            }
        }
    }
}
