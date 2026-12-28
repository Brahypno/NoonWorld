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

    private final class GateWatch extends Goal {
        private Direction forward;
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
            if (forward == null) {
                forward = getDirection();
                for (var direction : Direction.Plane.HORIZONTAL) {
                    if (level().getBlockState(getRestrictCenter().relative(direction, 3)).getBlock() instanceof DoorBlock) {
                        forward = direction.getOpposite();
                        break;
                    }
                }
            }
            returning = true;
            watchUntil = 0;
        }

        @Override
        public void tick() {
            var home = getRestrictCenter();
            // Gate posts are four blocks apart, including in rotated templates.
            boolean offDuty = ((level().getGameTime() / 160 + ((home.getX() + home.getZ()) >> 2)) & 1) == 0;
            var outer = home.relative(forward, 3);
            boolean near = home.closerToCenterThan(position(), 1);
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
                var watch = home.relative(forward, 6);
                getLookControl().setLookAt(watch.getX() + .5, getEyeY(), watch.getZ() + .5);
                return;
            }
            entityData.set(REST, false);
            var point = returning ? home : outer;
            var end = net.minecraft.world.phys.Vec3.atBottomCenterOf(point);
            var delta = end.subtract(position());
            // Wide mobs finish a path at a node corner. Walk the clear, flat last stretch precisely.
            if (delta.lengthSqr() <= 16 && Math.abs(delta.y) < .25
                    && level().noCollision(SabreLeopard.this, getBoundingBox().expandTowards(delta))
                    && level().getBlockState(point.below()).isFaceSturdy(level(), point.below(), Direction.UP)) {
                getNavigation().stop();
                getMoveControl().setWantedPosition(end.x, end.y, end.z, .4);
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
        if (hasRestriction()) tag.putLong("Gate", getRestrictCenter().asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Gate")) restrictTo(BlockPos.of(tag.getLong("Gate")), RADIUS);
    }
}
