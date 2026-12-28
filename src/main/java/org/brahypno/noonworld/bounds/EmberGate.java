package org.brahypno.noonworld.bounds;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

/** Paired crying obsidian thresholds, kept separate from vanilla Nether portal POIs. */
@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class EmberGate extends SavedData {
    private final Map<BlockPos, BlockPos> outbound = new HashMap<>();
    private final Map<BlockPos, BlockPos> inbound = new HashMap<>();

    private final Nearby boundsGates = new Nearby();
    private final Nearby netherGates = new Nearby();

    // A 24-block particle query overlaps at most four 64-block cells.
    private static final class Nearby {
        private final Map<Long, Set<BlockPos>> cells = new HashMap<>();

        void add(BlockPos base) {
            cells.computeIfAbsent(ChunkPos.asLong(base.getX() >> 6, base.getZ() >> 6),
                    key -> new HashSet<>()).add(base);
        }

        void remove(BlockPos base) {
            long key = ChunkPos.asLong(base.getX() >> 6, base.getZ() >> 6);
            var cell = cells.get(key);
            if (cell != null && cell.remove(base) && cell.isEmpty()) cells.remove(key);
        }

        void signal(ServerPlayer player, ServerLevel level) {
            if (cells.isEmpty()) return;
            int px = player.getBlockX(), pz = player.getBlockZ();
            for (int x = (px - 24) >> 6; x <= (px + 24) >> 6; x++) {
                for (int z = (pz - 24) >> 6; z <= (pz + 24) >> 6; z++) {
                    var cell = cells.get(ChunkPos.asLong(x, z));
                    if (cell == null) continue;
                    for (var base : cell) {
                        if (!base.closerToCenterThan(player.position(), 24)
                                || !Bounds.loaded(level, base, 1) || axis(level, base) == null) continue;
                        var c = base.getCenter().add(0, 1.5, 0);
                        level.sendParticles(player, ParticleTypes.REVERSE_PORTAL, true,
                                c.x, c.y, c.z, 26, .23, .61, .23, .015);
                        level.sendParticles(player, ParticleTypes.SOUL_FIRE_FLAME, true,
                                c.x, c.y-.8, c.z, 3, .25, .12, .25, .01);
                    }
                }
            }
        }
    }

    private void pair(BlockPos bounds, BlockPos nether) {
        var old = outbound.put(bounds, nether);
        if (old != null) {
            inbound.remove(old);
            netherGates.remove(old);
        }
        var previous = inbound.put(nether, bounds);
        if (previous != null) {
            outbound.remove(previous);
            boundsGates.remove(previous);
        }
        boundsGates.add(bounds);
        netherGates.add(nether);
    }

    private static EmberGate get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(EmberGate::load, EmberGate::new, "noonworld_ember_gates");
    }

    private static EmberGate load(CompoundTag tag) {
        var data = new EmberGate();
        for (var entry : tag.getList("Pairs", Tag.TAG_COMPOUND)) {
            var pair = (CompoundTag) entry;
            var bounds = BlockPos.of(pair.getLong("Bounds"));
            var nether = BlockPos.of(pair.getLong("Nether"));
            data.pair(bounds, nether);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        var entries = new ListTag();
        outbound.forEach((bounds, nether) -> {
            var pair = new CompoundTag();
            pair.putLong("Bounds", bounds.asLong());
            pair.putLong("Nether", nether.asLong());
            entries.add(pair);
        });
        tag.put("Pairs", entries);
        return tag;
    }

    // The key is the centre of the bottom row. The opening is one block wide and two high.
    private static boolean frame(Level level, BlockPos base, Direction across, boolean requireClear) {
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 3; y++) {
                var pos = base.relative(across, x).above(y);
                if (!level.getWorldBorder().isWithinBounds(pos)) return false;
                if (x == 0 && (y == 1 || y == 2)) {
                    if (requireClear && !level.isEmptyBlock(pos)) return false;
                } else if (!level.getBlockState(pos).is(Blocks.CRYING_OBSIDIAN)) return false;
            }
        }
        return true;
    }

    private static Direction axis(Level level, BlockPos base) {
        if (!level.getBlockState(base).is(Blocks.CRYING_OBSIDIAN)) return null;
        if (frame(level, base, Direction.EAST, true)) return Direction.EAST;
        return frame(level, base, Direction.SOUTH, true) ? Direction.SOUTH : null;
    }

    @SubscribeEvent
    public static void ignite(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        var stack = event.getItemStack();
        if (event.getLevel().dimension() != Bounds.LEVEL || !stack.is(Items.FLINT_AND_STEEL)
                || !player.mayBuild() || event.getFace() != Direction.UP) return;
        var base = event.getPos().immutable();
        if (!event.getLevel().getBlockState(base).is(Blocks.CRYING_OBSIDIAN)) return;
        var across = axis(event.getLevel(), base);
        if (across == null) return;
        event.setCanceled(true);
        if (!(event.getLevel() instanceof ServerLevel level)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        event.setCancellationResult(InteractionResult.FAIL);
        var server = level.getServer();
        var nether = server.getLevel(Level.NETHER);
        if (!server.isNetherEnabled() || nether == null || !level.mayInteract(player, base)) return;
        var data = get(level);
        var old = data.outbound.get(base);
        if (old != null && (frame(nether, old, Direction.EAST, false)
                || frame(nether, old, Direction.SOUTH, false))) return;
        var site = site(nether, base);
        if (site == null) return;
        // Give a walking player room to stop on either side, even above a lava sea.
        for (var p : BlockPos.betweenClosed(site.offset(-2, 0, -2), site.offset(2, 0, 2))) {
            if (nether.isEmptyBlock(p)) nether.setBlockAndUpdate(p, Blocks.BLACKSTONE.defaultBlockState());
        }
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 3; y++) {
                if (x == 0 && (y == 1 || y == 2)) continue;
                nether.setBlockAndUpdate(site.relative(across, x).above(y), Blocks.CRYING_OBSIDIAN.defaultBlockState());
            }
        }
        data.pair(base, site);
        data.setDirty();
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
        level.playSound(null, base, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1, .7f);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static BlockPos site(ServerLevel nether, BlockPos source) {
        var border = nether.getWorldBorder();
        var center = BlockPos.containing((source.getX() + .5) / 8, Mth.clamp(source.getY(), 33, 118),
                (source.getZ() + .5) / 8);
        BlockPos fallback = null;
        for (var column : BlockPos.withinManhattan(center, 16, 0, 16)) {
            if (border.getDistanceToBorder(column.getX() + .5, column.getZ() + .5) < 2.5) continue;
            for (int y = 118; y >= 33; y--) {
                var pos = column.atY(y);
                if (!nether.isEmptyBlock(pos) || !nether.isEmptyBlock(pos.above(3))) continue;
                boolean ground = nether.getBlockState(pos.below()).isFaceSturdy(nether, pos.below(), Direction.UP);
                if (!ground && (fallback != null || y != center.getY())) continue;
                if (!clear(nether, pos)) continue;
                if (ground) return pos;
                fallback = pos;
            }
        }
        return fallback;
    }

    private static boolean clear(ServerLevel level, BlockPos base) {
        for (var p : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, 3, 1)))
            if (!level.isEmptyBlock(p)) return false;
        return level.getEntities(null, new AABB(base).inflate(1, 0, 1).expandTowards(0, 3, 0)).isEmpty();
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.isSpectator() || !player.isAlive() || player.isPassenger() || player.isVehicle()) return;
        var level = player.serverLevel();
        boolean returning = level.dimension() == Level.NETHER;
        if (!returning && level.dimension() != Bounds.LEVEL) return;
        var server = level.getServer();
        if (!server.isNetherEnabled()) return;
        var data = get(level);
        var pairs = returning ? data.inbound : data.outbound;
        if (player.tickCount % 4 == 0) (returning ? data.netherGates : data.boundsGates).signal(player, level);
        var base = player.blockPosition().below();
        var target = pairs.get(base);
        if (target == null || axis(level, base) == null) return;
        if (player.isOnPortalCooldown()) {
            player.setPortalCooldown();
            return;
        }
        if (!player.canChangeDimensions()) return;
        var to = server.getLevel(returning ? Bounds.LEVEL : Level.NETHER);
        if (to == null || axis(to, target) == null) return;
        var feet = target.above().getCenter().add(0, -.5, 0);
        if (!to.noCollision(player.getBoundingBox().move(feet.subtract(player.position())))) return;
        player.teleportTo(to, feet.x, feet.y, feet.z, player.getYRot(), player.getXRot());
        if (player.level() != to) return;
        player.setPortalCooldown();
        player.fallDistance = 0;
        to.playSound(null, target, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, .5f, 1);
    }
}
