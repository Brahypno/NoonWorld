package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

public final class SabreLeopard extends PathfinderMob {
    static final RegistryObject<EntityType<SabreLeopard>> TYPE = MarketGuard.ENTITIES.register("sabre_leopard",
            () -> EntityType.Builder.of(SabreLeopard::new, MobCategory.CREATURE)
                    .sized(1.35F, 1.42F).clientTrackingRange(10).build("noonworld:sabre_leopard"));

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
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, MarketGuard.class, SabreLeopard.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, false,
                mob -> mob instanceof Enemy && !(mob instanceof Creeper) && isWithinRestriction(mob.blockPosition())));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!hasRestriction()) restrictTo(blockPosition(), 12);
        if (getTarget() != null && !isWithinRestriction(getTarget().blockPosition())) setTarget(null);
        if (getTarget() == null && !getRestrictCenter().closerToCenterThan(position(), 1.7)
                && getNavigation().isDone() && tickCount % 20 == 0) {
            var home = getRestrictCenter();
            getNavigation().moveTo(home.getX() + .5, home.getY(), home.getZ() + .5, 1);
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
        if (tag.contains("Gate")) restrictTo(BlockPos.of(tag.getLong("Gate")), 12);
    }
}
