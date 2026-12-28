package org.brahypno.noonworld.bounds;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

public final class SabreLeopard extends PathfinderMob {
    static final RegistryObject<EntityType<SabreLeopard>> TYPE = MarketGuard.ENTITIES.register("sabre_leopard",
            () -> EntityType.Builder.of(SabreLeopard::new, MobCategory.CREATURE)
                    .sized(1.35F, 1.42F).clientTrackingRange(10).build("noonworld:sabre_leopard"));

    static final int RADIUS = 12;
    private static final EntityDataAccessor<Boolean> REST = SynchedEntityData.defineId(
            SabreLeopard.class, EntityDataSerializers.BOOLEAN);
    private int alert;
    private int strikeTicks;
    private static final int STRIKE_DURATION = 16;
    private static final int CONTACT = 7;

    @Override
    public void handleEntityEvent(byte event) {
        if (event == EntityEvent.START_ATTACKING) strikeTicks = STRIKE_DURATION;
        else super.handleEntityEvent(event);
    }

    float strikeTime(float partial) {
        return strikeTicks == 0 ? 0 : STRIKE_DURATION - strikeTicks + partial;
    }

    private final class Maul extends MeleeAttackGoal {
        private LivingEntity prey;
        private int windup;

        Maul() {
            super(SabreLeopard.this, 1.1, true);
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target, double distance) {
            // Leave room for the muzzle and paws instead of pathing into the victim.
            if (distance <= 2.35 * 2.35 && hasLineOfSight(target)) {
                getNavigation().stop();
                lookAt(target, 45, 25);
                setYBodyRot(getYRot());
            }
            if (windup > 0) {
                if (--windup == 0 && prey == target && distance <= getAttackReachSqr(target)
                        && inReach(target) && hasLineOfSight(target)) {
                    doHurtTarget(target);
                }
            } else if (isTimeToAttack() && distance <= getAttackReachSqr(target) && hasLineOfSight(target)) {
                resetAttackCooldown();
                prey = target;
                windup = CONTACT;
                level().broadcastEntityEvent(SabreLeopard.this, EntityEvent.START_ATTACKING);
                playSound(SoundEvents.CAT_HISS, .85F, .55F);
            }
        }

        @Override
        public void stop() {
            super.stop();
            prey = null;
            windup = 0;
        }
    }
    private float lying;
    private float lastLying;

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(REST, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (strikeTicks > 0) strikeTicks--;
        lastLying = lying;
        lying = Math.max(0, Math.min(1, lying + (entityData.get(REST) ? .08F : -.2F)));
    }

    float restPose(float partial) {
        return lastLying + (lying - lastLying) * partial;
    }

    private SabreLeopard(EntityType<? extends SabreLeopard> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    static net.minecraft.world.entity.ai.attributes.AttributeSupplier attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 44).add(Attributes.ARMOR, 4)
                .add(Attributes.MOVEMENT_SPEED, .36).add(Attributes.FOLLOW_RANGE, 14)
                .add(Attributes.ATTACK_DAMAGE, 8).build();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MoveTowardsRestrictionGoal(this, 1.15));
        goalSelector.addGoal(2, new LeapAtTargetGoal(this, .36F) {
            @Override
            public boolean canUse() {
                return getTarget() != null && distanceToSqr(getTarget()) > 12 && super.canUse();
            }
        });
        goalSelector.addGoal(3, new Maul());
        goalSelector.addGoal(4, new GateWatch());
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    private boolean inReach(LivingEntity target) {
        return target.isAlive() && target.level() == level() && canAttack(target) && !isAlliedTo(target)
                && !(target instanceof Creeper) && isWithinRestriction(target.blockPosition());
    }

    void assist(LivingEntity attacker) {
        if (inReach(attacker) && hasLineOfSight(attacker)) {
            entityData.set(REST, false);
            setTarget(attacker);
            alert = 400;
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!hasRestriction()) restrictTo(blockPosition(), RADIUS);
        // A surviving reserve can take over even when spawning is disabled. A recruit
        // must first finish walking from the chamber to the reserve post.
        if (outerPost && departure == 0 && outward != null && (tickCount + getId()) % 5 == 0) {
            var gatePost = getRestrictCenter().relative(outward, -3).relative(flank(), -8);
            if (MarketRoster.get((ServerLevel) level()).coverGate(this, gatePost)) {
                outerPost = false;
                restrictTo(gatePost, RADIUS);
                entityData.set(REST, false);
                getNavigation().stop();
                departure = 3;
            }
        }
        if (alert > 0) alert--;
        var target = getTarget();
        if (target != null && (!inReach(target) || !isWithinRestriction() || alert == 0)) setTarget(null);
        if (getTarget() == null && (tickCount + getId()) % 10 == 0 && isWithinRestriction()) {
            var rule = TargetingConditions.forCombat().range(14)
                    .selector(other -> other instanceof Enemy && inReach(other));
            var threat = level().getNearestEntity(Mob.class, rule, this, getX(), getY(), getZ(),
                    getBoundingBox().inflate(14, 6, 14));
            if (threat != null) {
                assist(threat);
                MarketGuard.rally((ServerLevel) level(), this, threat);
            }
        }
    }

    // Signed offset from the gate centre, relative to the outward direction after template rotation.
    private int wing;
    private boolean outerPost;
    private boolean oldTower;
    private Direction outward;
    private int departure;

    void savePost(CompoundTag data) {
        data.putByte("GateWing", (byte) wing);
        data.putBoolean("OuterPost", outerPost);
        data.putBoolean("OldTower", oldTower);
        if (outward != null) data.putInt("GateFacing", outward.get2DDataValue());
    }

    private void loadPost(CompoundTag data) {
        wing = data.getByte("GateWing");
        outerPost = data.getBoolean("OuterPost");
        oldTower = data.getBoolean("OldTower");
        outward = data.contains("GateFacing") ? Direction.from2DDataValue(data.getInt("GateFacing")) : null;
    }

    private Direction flank() {
        return wing > 0 ? outward.getCounterClockWise() : outward.getClockWise();
    }

    private void orient() {
        if (outward != null) return;
        var post = getRestrictCenter();
        for (var dir : Direction.Plane.HORIZONTAL) {
            var side = wing > 0 ? dir.getCounterClockWise() : dir.getClockWise();
            var behind = outerPost ? post.relative(dir, -7).relative(side, -3) : post.relative(dir, -3);
            var state = level().getBlockState(behind);
            if (outerPost ? state.is(Legion.DEN_VEIL.get()) : state.getBlock() instanceof DoorBlock) {
                outward = dir;
                return;
            }
        }
    }

    private BlockPos threshold() {
        var post = getRestrictCenter();
        return outerPost ? post.relative(outward, -2).relative(flank(), -2)
                : post.relative(outward).relative(flank(), 6);
    }

    private BlockPos curtain() {
        return threshold().relative(outward, -5).relative(flank(), -1);
    }

    boolean emerge(ServerLevel level, CompoundTag job) {
        loadPost(job);
        if (!Bounds.loaded(level, getRestrictCenter(), 9)) return false;
        orient();
        if (outward == null) return false;
        // Old forts have open towers instead of curtains. Start out of sight in the side aisle.
        if (wing == 0) {
            oldTower = true;
            var door = getRestrictCenter().relative(outward, -3);
            wing = level.getBlockState(door.relative(outward.getClockWise())).getBlock() instanceof DoorBlock ? 1 : -1;
        }
        var gate = oldTower ? threshold() : curtain();
        if (!oldTower && !level.getBlockState(gate).is(Legion.DEN_VEIL.get())) return false;
        var origin = oldTower ? Vec3.atBottomCenterOf(gate.relative(outward, -4).relative(flank(), 2))
                : Vec3.atBottomCenterOf(gate).relative(flank(), -1.5);
        var feet = BlockPos.containing(origin);
        if (!level.isPositionEntityTicking(feet) || !level.getWorldBorder().isWithinBounds(feet)
                || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) return false;
        float yaw = (oldTower ? outward : flank()).toYRot();
        moveTo(origin.x, origin.y, origin.z, yaw, 0);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        var lane = oldTower ? getBoundingBox() : getBoundingBox()
                .expandTowards(Vec3.atBottomCenterOf(gate.relative(flank(), 2)).subtract(origin));
        if (!level.noCollision(this, lane)
                || !level.getEntities(this, lane, entity -> entity.isAlive() && entity.isPushable()).isEmpty()) return false;
        departure = oldTower ? 2 : 1;
        if (!level.addFreshEntity(this)) return false;
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, gate.getX()+.5, gate.getY()+1.4, gate.getZ()+.5,
                64, .55, .8, .55, .025);
        level.playSound(null, gate, SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 1, .6F);
        return true;
    }

    private final class GateWatch extends Goal {
        private boolean returning;
        private int watchUntil;

        GateWatch() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return hasRestriction() && isWithinRestriction() && getTarget() == null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            orient();
            if (outward == null) outward = getDirection();
            returning = true;
            watchUntil = 0;
        }

        @Override
        public void tick() {
            var home = getRestrictCenter();
            // Step out of the side alcove, turn through the tower, then follow the wall to the post.
            if (departure != 0) {
                var point = switch (departure) {
                    case 1 -> curtain().relative(flank(), 2);
                    case 2 -> threshold().relative(outward, 2);
                    case 3 -> home.relative(outward, 3);
                    default -> home;
                };
                // The two-block-wide aisle runs half a block off the centre of the doorway.
                var waypoint = Vec3.atBottomCenterOf(point);
                if (departure == 2 && !oldTower) waypoint = waypoint.relative(flank(), .5);
                if (position().distanceToSqr(waypoint) > .36) {
                    walkTo(waypoint);
                    return;
                }
                departure++;
                if (departure == 3 && outerPost) departure++;
                if (departure > 4) departure = 0;
                return;
            }
            // Paired posts on each flank alternate, even in rotated templates.
            boolean offDuty = ((level().getGameTime() / 160 + ((home.getX() + home.getZ()) >> 2)) & 1) == 0;
            if (wing != 0) offDuty = ((level().getGameTime() / 160 & 1) == 0) ^ (wing < 0) ^ outerPost;
            var outer = outerPost ? home.relative(flank(), -4) : home.relative(outward, 3);
            // Leave a full body width clear in front of the curtain during the resting shift.
            boolean near = home.closerToCenterThan(position(), outerPost ? .65 : 1);
            if (!returning && outer.closerToCenterThan(position(), .8)) {
                returning = true;
                watchUntil = tickCount + 28;
            }
            if (offDuty) returning = true;
            else if (near) returning = false;
            if (!offDuty && tickCount < watchUntil) {
                getNavigation().stop();
                return;
            }
            if (offDuty && near) {
                getNavigation().stop();
                entityData.set(REST, onGround());
                var watch = home.relative(outward, 6);
                getLookControl().setLookAt(watch.getX() + .5, getEyeY(), watch.getZ() + .5);
                return;
            }
            entityData.set(REST, false);
            walkTo(Vec3.atBottomCenterOf(returning ? home : outer));
        }

        private void walkTo(Vec3 end) {
            var point = BlockPos.containing(end);
            var delta = end.subtract(position());
            // Wide mobs finish a path at a node corner. Walk the clear, flat last stretch precisely.
            if (delta.lengthSqr() <= 49 && Math.abs(delta.y) < .25
                    && level().noCollision(SabreLeopard.this, getBoundingBox().expandTowards(delta))
                    && level().getBlockState(point.below()).isFaceSturdy(level(), point.below(), Direction.UP)) {
                getNavigation().stop();
                getMoveControl().setWantedPosition(end.x, end.y, end.z, departure == 0 ? .4 : .75);
            } else if (getNavigation().isDone() && tickCount % 10 == 0) {
                getNavigation().moveTo(end.x, end.y, end.z, .65);
            }
        }

        @Override
        public void stop() {
            entityData.set(REST, false);
            getNavigation().stop();
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.CAT_HISS;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        savePost(tag);
        tag.putInt("DenDeparture", departure);
        if (hasRestriction()) tag.putLong("Gate", getRestrictCenter().asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        loadPost(tag);
        departure = tag.getInt("DenDeparture");
        if (tag.contains("Gate")) restrictTo(BlockPos.of(tag.getLong("Gate")), RADIUS);
    }
}
