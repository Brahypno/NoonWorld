package org.brahypno.noonworld.bounds;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;

/** The two piers own the same public water route, independent of the walking entrance. */
final class SeaRoad {
    private static final Map<ServerPlayer, SeaRoad> NEAR = new WeakHashMap<>();
    private static final int RANGE = 34;
    private static final int DISTANCE = 14;
    private final Channel here;
    private final Channel there;
    private long checked;
    private Vec3 previous;
    private int boatId = -1;
    private int sync;

    private SeaRoad(Channel here, Channel there, long now) {
        this.here = here;
        this.there = there;
        checked = now;
    }

    record Channel(BlockPos pier, Direction out, BlockPos gate) {
        Vec3 center() {
            return Vec3.atBottomCenterOf(gate);
        }

        boolean crosses(Vec3 before, Vec3 after) {
            if (before == null || before.distanceToSqr(after) > 4) return false;
            var axis = Vec3.atLowerCornerOf(out.getNormal());
            var start = before.subtract(center());
            var end = after.subtract(center());
            double a = start.dot(axis);
            double b = end.dot(axis);
            if (a >= 0 || b < 0) return false;
            var hit = start.lerp(end, -a / (b - a));
            return Math.abs(hit.y) < .8 && Math.abs(hit.dot(Vec3.atLowerCornerOf(out.getClockWise().getNormal()))) < 2.25;
        }

        Vec3 arrival() {
            return center().subtract(Vec3.atLowerCornerOf(out.getNormal()).scale(1.5));
        }

        void prepare(ServerLevel level) {
            // A block lookup alone can miss a boat saved in an unloaded chunk.
            var at = BlockPos.containing(arrival());
            level.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(at), 2, at);
        }

        boolean canLand(ServerLevel level, Boat boat, float rotation) {
            var target = arrival();
            if (!level.getFluidState(BlockPos.containing(target).below()).is(FluidTags.WATER)
                    || !fits(level, boat, target)) return false;
            for (var rider : boat.getPassengers()) {
                var seat = rider.position().subtract(boat.position()).yRot((float) Math.toRadians(-rotation));
                if (!fits(level, rider, target.add(seat))) return false;
            }
            return true;
        }

        private static boolean fits(ServerLevel level, Entity entity, Vec3 target) {
            // Include the short drop as the hull settles into the surface water.
            var box = entity.getBoundingBox().move(target.subtract(entity.position())).expandTowards(0, -.5, 0);
            var border = level.getWorldBorder();
            return box.minX >= border.getMinX() && box.maxX <= border.getMaxX()
                    && box.minZ >= border.getMinZ() && box.maxZ <= border.getMaxZ()
                    && ChunkPos.rangeClosed(new ChunkPos(BlockPos.containing(box.minX, box.minY, box.minZ)),
                            new ChunkPos(BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
                            .allMatch(chunk -> level.areEntitiesLoaded(chunk.toLong()))
                    && level.noCollision(box)
                    && level.getEntities((Entity) null, box, other -> other.isAlive()
                            && (other.isPickable() || other.blocksBuilding)).isEmpty();
        }
    }

    static Channel channel(ServerLevel level, BlockPos pier) {
        var outward = Way.PIER.outward(level, pier).getOpposite();
        return new Channel(pier, outward, pier.relative(outward, DISTANCE).atY(level.getSeaLevel()));
    }

    private static boolean valid(ServerLevel level, BlockPos pier) {
        if (!level.getWorldBorder().isWithinBounds(pier) || Way.at(level, pier) != Way.PIER
                || !BoundsRoad.registered(level, pier)) return false;
        double distance = level.getWorldBorder().getDistanceToBorder(pier.getX() + .5, pier.getZ() + .5);
        return level.dimension() == Bounds.LEVEL || BoundsRoad.active(level.getSeed(), pier, distance);
    }

    static void approach(ServerPlayer player, BlockPos pier, ServerLevel to, BlockPos target) {
        var from = player.serverLevel();
        var now = from.getGameTime();
        var old = NEAR.get(player);
        if (old != null && old.here.pier.equals(pier) && old.there.pier.equals(target)
                && now - old.checked < 40) {
            if (player.getVehicle() instanceof Boat) old.there.prepare(to);
            return;
        }
        if (target != null && valid(to, target)) {
            var a = channel(from, pier);
            var b = channel(to, target);
            if (player.getVehicle() instanceof Boat) b.prepare(to);
            if (old != null && old.here.equals(a) && old.there.equals(b)) old.checked = now;
            else NEAR.put(player, new SeaRoad(a, b, now));
        } else {
            NEAR.remove(player);
        }
    }

    static void tick(ServerPlayer player) {
        var road = NEAR.get(player);
        if (road == null) return;
        var level = player.serverLevel();
        var boat = player.getVehicle() instanceof Boat vessel ? vessel : null;
        if (boat != null && road.sync > 0 && --road.sync == 0 && boat.getId() == road.boatId)
            player.connection.send(new ClientboundSetPassengersPacket(boat));
        if (!player.isAlive() || player.isSpectator() || !Bounds.allowsRoad(level.dimension())
                || !road.here.pier.closerToCenterThan(player.position(), RANGE)
                || level.getGameTime() - road.checked > 60 || Way.at(level, road.here.pier) != Way.PIER) {
            NEAR.remove(player);
            return;
        }
        road.signal(level, player);
        if (boat == null || boat.getControllingPassenger() != player) {
            road.previous = null;
            return;
        }
        var pos = boat.position();
        var last = road.boatId == boat.getId() ? road.previous : null;
        road.previous = pos;
        road.boatId = boat.getId();
        if (boat.isInWater() && road.here.crosses(last, pos)) road.cross(level, boat);
    }

    private void signal(ServerLevel level, ServerPlayer player) {
        long time = level.getGameTime();
        if (time % 4 != 0) return;
        var fog = here.center().add(0, .8, 0);
        boolean alongX = here.out.getAxis() == Direction.Axis.X;
        particles(level, player, ParticleTypes.CLOUD, fog, 38, alongX ? .55 : 1.65, .55, alongX ? 1.65 : .55);
        var approach = here.pier.relative(here.out.getOpposite()).getCenter().add(0, 1, 0);
        particles(level, player, ParticleTypes.CLOUD, approach, 4, .75, .3, .75);
        if (time % 100 >= 20) return;
        var lamp = here.pier.relative(here.out.getOpposite(), 8).relative(here.out.getCounterClockWise(), 7).above(16);
        if (level.dimension() == Bounds.LEVEL || !level.getBlockState(lamp).is(Blocks.SEA_LANTERN))
            lamp = here.pier.relative(here.out.getClockWise(), 2).above(3);
        var light = lamp.getCenter();
        int count = (int) (light.distanceTo(fog) * 2);
        for (int i = 1; i <= count; i++)
            particles(level, player, ParticleTypes.END_ROD, light.lerp(fog, (double) i / count), 1, .06, .06, .06);
    }

    private static void particles(ServerLevel level, ServerPlayer player, ParticleOptions effect,
                                  Vec3 at, int count, double dx, double dy, double dz) {
        level.sendParticles(player, effect, true, at.x, at.y, at.z, count, dx, dy, dz, .005);
    }

    private void cross(ServerLevel from, Boat boat) {
        boolean returning = from.dimension() == Bounds.LEVEL;
        var to = from.getServer().getLevel(returning ? Level.OVERWORLD : Bounds.LEVEL);
        if (to == null || !valid(from, here.pier) || !valid(to, there.pier)) return;
        var shore = returning ? here.pier : there.pier;
        var home = returning ? there.pier : here.pier;
        if (!home.equals(RoadExits.get(returning ? from : to).peer(shore))) return;
        float rotation = there.out.getOpposite().toYRot() - here.out.toYRot();
        if (!there.canLand(to, boat, rotation)) return;
        var riders = List.copyOf(boat.getPassengers());
        var moved = transfer(from, to, boat, riders, there.arrival(), rotation);
        if (moved == null) return;
        for (var entity : riders) {
            if (!(entity instanceof ServerPlayer player)) continue;
            BoundsRoad.arrived(player, returning, here.pier, there.pier);
            var reverse = new SeaRoad(there, here, to.getGameTime());
            reverse.boatId = moved.getId();
            reverse.sync = 6;
            NEAR.put(player, reverse);
        }
    }

    // Stage non-player copies first. Remove the originals only once all riders can join.
    // CHANGED_DIMENSION retains the cargo and suppresses chest-boat drops.
    static Boat transfer(ServerLevel from, ServerLevel to, Boat boat, List<Entity> riders,
                                 Vec3 target, float rotation) {
        if (!ForgeHooks.onTravelToDimension(boat, to.dimension())) return null;
        var originals = new ArrayList<Entity>();
        originals.add(boat);
        originals.addAll(riders);
        var moved = new ArrayList<Entity>();
        for (var entity : originals) {
            if (to.getEntity(entity.getUUID()) != null || !entity.isAlive()
                    || entity != boat && (entity.isVehicle() || entity instanceof Mob mob && mob.isLeashed()))
                return null;
            if (entity instanceof ServerPlayer) {
                moved.add(entity);
                continue;
            }
            if (entity != boat && !ForgeHooks.onTravelToDimension(entity, to.dimension())) return null;
            var copy = entity.getType().create(to);
            if (copy == null) return null;
            copy.restoreFrom(entity);
            copy.moveTo(target.x, target.y, target.z, entity.getYRot() + rotation, entity.getXRot());
            copy.setDeltaMovement(entity.getDeltaMovement().yRot((float) Math.toRadians(-rotation)));
            moved.add(copy);
        }
        var staged = new ArrayList<Entity>();
        for (var copy : moved) {
            if (copy instanceof ServerPlayer) continue;
            if (!to.addFreshEntity(copy)) {
                staged.forEach(e -> e.remove(Entity.RemovalReason.CHANGED_DIMENSION));
                return null;
            }
            staged.add(copy);
        }
        boat.ejectPassengers();
        for (var rider : riders) {
            if (!(rider instanceof ServerPlayer player)) continue;
            player.teleportTo(to, target.x, target.y, target.z, player.getYRot() + rotation, player.getXRot());
            if (player.level() != to) {
                staged.forEach(e -> e.remove(Entity.RemovalReason.CHANGED_DIMENSION));
                for (var passenger : riders) {
                    if (passenger instanceof ServerPlayer other && other.level() == to)
                        other.teleportTo(from, boat.getX(), boat.getY(), boat.getZ(),
                                other.getYRot() - rotation, other.getXRot());
                    passenger.startRiding(boat, true);
                }
                return null;
            }
        }
        var result = (Boat) moved.get(0);
        for (var original : originals)
            if (!(original instanceof ServerPlayer)) original.remove(Entity.RemovalReason.CHANGED_DIMENSION);
        for (int i = 1; i < moved.size(); i++) moved.get(i).startRiding(result, true);
        return result;
    }
}
