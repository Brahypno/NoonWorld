package org.brahypno.noonworld;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

abstract class WoodlandMob extends Animal {
    private static final java.util.UUID SIZE_DAMAGE = java.util.UUID.fromString("6dcdb784-dbd4-453c-b9cc-8548beb3d08b");
    private static final EntityDataAccessor<Boolean> LARGE =
            SynchedEntityData.defineId(WoodlandMob.class,EntityDataSerializers.BOOLEAN);

    WoodlandMob(EntityType<? extends WoodlandMob> type,Level level) {
        super(type,level);
        if (!level.isClientSide && random.nextInt(5)==0) setLarge(true);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(LARGE,false);
    }

    abstract Aspect largeAspect();

    abstract boolean breeds();

    @Override protected void registerGoals() {
        goalSelector.addGoal(1,new BreedGoal(this,1.05));
    }

    @Override public boolean isFood(ItemStack item) {
        return breeds() && item.is(WoodBlocks.DARK_FRUIT.get().asItem());
    }

    @Override public boolean canMate(Animal other) {
        return breeds() && getType()==other.getType() && super.canMate(other);
    }

    @Override public WoodlandMob getBreedOffspring(ServerLevel level,AgeableMob partner) {
        if (!breeds() || partner.getType()!=getType()) return null;
        var child=(WoodlandMob)getType().create(level);
        if (child!=null) child.setPersistenceRequired();
        return child;
    }

    @Override public boolean removeWhenFarAway(double distance) {
        return !isInLove() && !isBaby();
    }

    boolean large() { return entityData.get(LARGE); }

    void setLarge(boolean large) {
        entityData.set(LARGE,large);
        if (level().isClientSide) return;
        var damage=getAttribute(Attributes.ATTACK_DAMAGE);
        damage.removeModifier(SIZE_DAMAGE);
        if (large) damage.addTransientModifier(new AttributeModifier(SIZE_DAMAGE,"Large woodland animal",
                damage.getBaseValue()==0?1:damage.getBaseValue()*.5,AttributeModifier.Operation.ADDITION));
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(LARGE)) refreshDimensions();
    }

    @Override public float getScale() { return super.getScale()*(large()?1.4f:1); }

    @Override public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putBoolean("Large",entityData.get(LARGE));
    }

    @Override public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        setLarge(t.getBoolean("Large"));
    }
}
