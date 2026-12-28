package org.brahypno.noonworld.bounds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class BoundsRoad {
    // Prepare the far side before the traveler enters the inn or rounds the tunnel bend.
    private static final int APPROACH = 18;
    private static final String HOME = "noonworld:road_home";
    private static final String MARKET = "noonworld:road_market";
    static final TagKey<Structure> WAYS = TagKey.create(Registries.STRUCTURE, BoundsData.id("ways"));
    static final TagKey<Structure> MARKETS = TagKey.create(Registries.STRUCTURE,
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

    static BlockPos wildTarget(long seed, BlockPos origin) {
        var random = new java.util.SplittableRandom(seed ^ origin.asLong() ^ 0x425249444745L);
        return origin.offset(random.nextInt(769) - 384, 0, random.nextInt(769) - 384);
    }

    static boolean leadsToMarket(long seed, BlockPos origin) {
        return new Random(seed ^ origin.getX() * 132897987541L ^ origin.getZ() * 341873128712L
                ^ 0x4D41524B4554L).nextInt(5) < 3;
    }

    static BlockPos market(ServerLevel level, BlockPos origin) {
        var found = level.findNearestMapStructure(MARKETS, origin, 2, false);
        if (found == null) return null;
        for (var start : level.getChunkAt(found).getAllStarts().values()) {
            if (!start.isValid() || !level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .wrapAsHolder(start.getStructure()).is(MARKETS)) continue;
            // Use the actual piece, not the terrain adaptation margin or the map marker.
            var box = start.getPieces().get(0).getBoundingBox();
            var center = box.getCenter().atY(box.minY());
            return center;
        }
        return null;
    }

    // Player-built copies do not become roads.
    static boolean entrance(ServerLevel level, BlockPos pos) {
        return RoadPassage.clear(level, pos) && registered(level, pos);
    }

    static boolean registered(ServerLevel level, BlockPos pos) {
        if (!Bounds.allowsRoad(level.dimension())) return false;
        if (RoadExits.get(level).peer(pos) != null) return true;
        var tag = level.dimension() == Bounds.LEVEL ? MARKETS : WAYS;
        var start = level.structureManager().getStructureWithPieceAt(pos, tag);
        return pos.equals(threshold(level, start));
    }

    static BlockPos threshold(ServerLevel level, StructureStart start) {
        if (!start.isValid() || !(start.getPieces().get(0) instanceof PoolElementStructurePiece piece)) return null;
        var key = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
        if (key == null) return null;
        var legacy = legacyAnchor(key, piece);
        if (legacy != null && Way.at(level, legacy) == Way.ARCH) return legacy;
        if (key.equals(BridgeRoad.BRIDGE.location())) return null;
        return templateAnchor(level, key, piece);
    }

    static BlockPos legacyAnchor(ResourceLocation key, PoolElementStructurePiece piece) {
        // Earlier versions put a free-standing arch beside each ruin.
        var old = switch (key.getPath()) {
            case "broken_bridge" -> new BlockPos(4, 0, 10);
            case "lost_inn" -> new BlockPos(13, 0, 5);
            case "mountain_passage" -> new BlockPos(5, 0, 6);
            case "solitary_light" -> new BlockPos(12, 0, 5);
            case "unnamed_cemetery" -> new BlockPos(6, 0, 10);
            default -> null;
        };
        return old == null ? null : piece.getPosition().offset(old.rotate(piece.getRotation()));
    }

    static BlockPos templateAnchor(ServerLevel level, ResourceLocation key, PoolElementStructurePiece piece) {
        if (key.equals(BridgeRoad.BRIDGE.location())) return BridgeRoad.pivot(piece);
        var settings = new StructurePlaceSettings().setRotation(piece.getRotation());
        return level.getStructureManager().get(key).stream()
                .flatMap(template -> template.filterBlocks(piece.getPosition(), settings, Blocks.LODESTONE).stream())
                .map(block -> block.pos()).findFirst().orElse(null);
    }

    static BlockPos landing(ServerLevel level, BlockPos stone) {
        return RoadPassage.platform(level, stone) ? stone.above() : null;
    }

    private record Step(ResourceKey<Level> level, Vec3 position) {}
    private static final Map<ServerPlayer, Integer> RETRY = new WeakHashMap<>();
    private static final Map<ServerPlayer, Step> STEPS = new WeakHashMap<>();

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        boolean immersive = ModList.get().isLoaded("immersive_portals");
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            SeaRoad.tick(player);
            if (!Bounds.allowsRoad(player.level().dimension()) || !player.isAlive() || player.isSpectator()
                    || player.isVehicle()) {
                STEPS.remove(player);
                continue;
            }
            if (player.isPassenger() || !player.canChangeDimensions()) {
                if (player.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat
                        && (player.tickCount + player.getId()) % 10 == 0
                        && player.tickCount >= RETRY.getOrDefault(player, 0)) approach(player, false);
                STEPS.remove(player);
                continue;
            }
            if (!RoadPassage.nearby(player) && (player.tickCount + player.getId()) % 10 == 0
                    && player.tickCount >= RETRY.getOrDefault(player, 0)) approach(player, immersive);
            if (immersive && RoadPassage.nearby(player)) {
                STEPS.remove(player);
            } else {
                var last = STEPS.put(player, new Step(player.level().dimension(), player.position()));
                if (last != null && last.level == player.level().dimension() && !last.position.equals(player.position()))
                    walk(player, last.position);
            }
        }
    }

    // Only inspect intersecting slices of loaded sections whose palette contains
    // lodestone. Read the live palette, so edits and chunk reloads need no invalidation.
    private static List<BlockPos> stones(ServerLevel level, BlockPos center, int radius, int low, int high) {
        low = Math.max(center.getY() + low, level.getMinBuildHeight());
        high = Math.min(center.getY() + high, level.getMaxBuildHeight() - 1);
        int west = center.getX() - radius, east = center.getX() + radius;
        int north = center.getZ() - radius, south = center.getZ() + radius;
        List<BlockPos> found = null;
        for (int cx = west >> 4; cx <= east >> 4; cx++) {
            for (int cz = north >> 4; cz <= south >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (int cy = low >> 4; cy <= high >> 4; cy++) {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(cy));
                    if (!section.maybeHas(state -> state.is(Blocks.LODESTONE))) continue;
                    int endX = Math.min(east, cx * 16 + 15);
                    int endY = Math.min(high, cy * 16 + 15);
                    int endZ = Math.min(south, cz * 16 + 15);
                    for (int y = Math.max(low, cy * 16); y <= endY; y++)
                        for (int z = Math.max(north, cz * 16); z <= endZ; z++)
                            for (int x = Math.max(west, cx * 16); x <= endX; x++) {
                                if (!section.getBlockState(x & 15, y & 15, z & 15).is(Blocks.LODESTONE)) continue;
                                if (found == null) found = new ArrayList<>();
                                found.add(new BlockPos(x, y, z));
                            }
                }
            }
        }
        if (found == null) return List.of();
        if (found.size() > 1) {
            // Preserve withinManhattan order for approach and betweenClosed order for crossing.
            if (radius > 2) found.sort(Comparator.comparingInt((BlockPos p) -> center.distManhattan(p))
                    .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getY)
                    .thenComparing(Comparator.<BlockPos>comparingInt(BlockPos::getZ).reversed()));
            else found.sort(Comparator.<BlockPos>comparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getY)
                    .thenComparingInt(BlockPos::getX));
        }
        return found;
    }

    private static void approach(ServerPlayer player, boolean immersive) {
        var level = player.serverLevel();
        var at = player.blockPosition();
        int radius = player.isPassenger() ? 26 : APPROACH;
        // Search only loaded terrain near foot level. A view never counts as a trip.
        for (var stone : stones(level, at.below(), radius, -3, 3)) {
            if (!stone.closerToCenterThan(player.position(), radius) || !Bounds.loaded(level, stone, 2)) continue;
            var way = Way.at(level, stone);
            if (way == null || player.isPassenger() && way != Way.PIER) continue;
            if (!way.immersive || !immersive) {
                if (way == Way.ARCH || !registered(level, stone)) continue;
                if (way != Way.PIER && !RoadPassage.platform(level, stone)) continue;
                if (level.dimension() == Level.OVERWORLD) {
                    double distance = level.getWorldBorder().getDistanceToBorder(stone.getX() + .5, stone.getZ() + .5);
                    var bounds = level.getServer().getLevel(Bounds.LEVEL);
                    if (bounds == null || !active(level.getSeed(), stone, distance)) continue;
                    var exit = RoadExits.themed(bounds, stone.immutable(), way, way == Way.PIER);
                    if (exit == null) {
                        RETRY.put(player, player.tickCount + 200);
                        return;
                    }
                    if (way == Way.PIER) SeaRoad.approach(player, stone.immutable(), bounds, exit);
                } else if (way == Way.PIER) {
                    SeaRoad.approach(player, stone.immutable(), level.getServer().overworld(), RoadExits.get(level).peer(stone));
                }
                way.hint(level, stone);
                return;
            }
            if (!RoadPassage.clear(level, stone)) continue;
            if (travel(player, stone.immutable(), true)) return;
            RETRY.put(player, player.tickCount + 60);
            return;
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
        if (previous.distanceToSqr(player.position()) > 4) return;
        for (var stone : stones(level, at, 2, -3, -1)) {
            if (Bounds.loaded(level, stone, 2) && Way.at(level, stone) != null
                    && crosses(stone, RoadPassage.normal(level, stone), previous, player.position())
                    && travel(player, stone.immutable(), false)) return;
        }
    }

    private static boolean travel(ServerPlayer player, BlockPos pos, boolean immersive) {
        var from = player.serverLevel();
        boolean returning = from.dimension() == Bounds.LEVEL;
        var to = from.getServer().getLevel(returning ? Level.OVERWORLD : Bounds.LEVEL);
        if (to == null || !entrance(from, pos)) return false;
        var way = Way.at(from, pos);
        if (way == null || immersive && !way.immersive) return false;
        var peer = RoadExits.get(from).peer(pos);
        BlockPos anchor;
        if (returning) {
            var progress = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            boolean linked = progress.contains(HOME, Tag.TAG_LONG)
                    && (!progress.contains(MARKET, Tag.TAG_LONG) || progress.getLong(MARKET) == pos.asLong());
            anchor = linked ? BlockPos.of(progress.getLong(HOME)) : peer != null ? peer : pos;
        } else if (peer != null) {
            anchor = peer;
        } else {
            double distance = from.getWorldBorder().getDistanceToBorder(pos.getX() + .5, pos.getZ() + .5);
            if (!active(from.getSeed(), pos, distance)) return false;
            anchor = null;
            if (way == Way.ARCH) {
                if (leadsToMarket(from.getSeed(), pos)) anchor = market(to, pos);
                if (anchor == null) anchor = wildTarget(from.getSeed(), pos);
            }
        }
        var target = anchor == null ? RoadExits.themed(to, pos, way)
                : RoadExits.resolve(to, anchor, pos, RoadPassage.normal(from, pos));
        if (target == null) {
            if (!immersive) closed(player);
            return false;
        }
        if (immersive) return Way.at(to, target).immersive && RoadPassage.open(player, pos, to, target);
        var exit = RoadPassage.normal(to, target);
        float yaw = exit.toYRot();
        return transfer(player, pos, to, target.above(), yaw);
    }

    private static boolean closed(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.noonworld.road_blocked"), true);
        return false;
    }

    private static boolean transfer(ServerPlayer player, BlockPos pos, ServerLevel to, BlockPos feet, float yaw) {
        // Forge's teleportTo already fires EntityTravelToDimensionEvent.
        player.teleportTo(to, feet.getX() + .5, feet.getY(), feet.getZ() + .5, yaw, player.getXRot());
        if (player.serverLevel() != to) return false;
        player.fallDistance = 0;
        STEPS.remove(player);
        RETRY.remove(player);
        arrived(player, to.dimension() == Level.OVERWORLD, pos, feet.below());
        return true;
    }

    static void arrived(ServerPlayer player, boolean returning, BlockPos pos, BlockPos destination) {
        var root = player.getPersistentData();
        var progress = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (returning) {
            progress.remove(HOME);
            progress.remove(MARKET);
        } else {
            progress.putLong(HOME, pos.asLong());
            progress.putLong(MARKET, destination.asLong());
        }
        root.put(Player.PERSISTED_NBT_TAG, progress);
    }
}
