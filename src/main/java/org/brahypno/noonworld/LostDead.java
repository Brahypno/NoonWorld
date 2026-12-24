package org.brahypno.noonworld;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class LostDead extends Monster {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Noonworld.MODID);
    static final RegistryObject<EntityType<LostDead>> TYPE=TYPES.register("lost_dead",()->
            EntityType.Builder.of(LostDead::new,MobCategory.MONSTER).sized(.62f,1.9f)
                    .clientTrackingRange(9).build(Noonworld.MODID+":lost_dead"));

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        TYPES.register(bus);
        items.register("lost_dead_spawn_egg",()->new ForgeSpawnEggItem(TYPE,0x292634,0x918e9b,new Item.Properties()));
        bus.addListener(LostDead::attributes);
        bus.addListener(DeadTrail::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(TYPE.get(),createMonsterAttributes().add(Attributes.MAX_HEALTH,26)
                .add(Attributes.ATTACK_DAMAGE,7).add(Attributes.MOVEMENT_SPEED,.26)
                .add(Attributes.FOLLOW_RANGE,24).build());
    }

    enum Phase { PATROL, READ, CHASE, RAISE, DASH, RECOVER, RETURN }
    private static final Phase[] PHASES=Phase.values();
    private static final EntityDataAccessor<Integer> STATE=SynchedEntityData.defineId(LostDead.class,EntityDataSerializers.INT);
    private List<BlockPos> trail=List.of();
    private BlockPos inscription;
    private int index, direction=1, ticks, unseen, readDelay, stalled;
    private Vec3 charge=Vec3.ZERO;
    int changed;

    private LostDead(EntityType<? extends LostDead> type,Level level) {
        super(type,level);
        xpReward=5;
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE,0);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key==STATE) changed=tickCount;
    }
    Phase phase() { return PHASES[entityData.get(STATE)]; }
    private void enter(Phase state) {
        navigation.stop();
        stalled=ticks=0;
        entityData.set(STATE,state.ordinal());
    }

    @Override public MobType getMobType() { return MobType.UNDEAD; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SOUL_ESCAPE; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.VEX_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.VEX_DEATH; }
    @Override protected void playStepSound(BlockPos pos,BlockState state) {
        playSound(SoundEvents.SOUL_SAND_STEP,.25f,.7f);
    }

    void patrol(List<BlockPos> route,int start) {
        trail=List.copyOf(route);
        index=start;
        direction=1;
    }

    boolean follows(List<BlockPos> route) { return trail.equals(route); }

    void approach(List<BlockPos> route,int start) {
        patrol(route,start);
        enter(Phase.RETURN);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLongArray("Trail",trail.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putInt("Waypoint",index);
        tag.putBoolean("Reverse",direction<0);
        tag.putBoolean("OffTrail",getTarget()!=null || phase()==Phase.RETURN);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        trail=java.util.Arrays.stream(tag.getLongArray("Trail")).limit(32).mapToObj(BlockPos::of).toList();
        index=Math.max(0,Math.min(tag.getInt("Waypoint"),trail.size()-1));
        direction=tag.getBoolean("Reverse")?-1:1;
        if (tag.getBoolean("OffTrail")) enter(Phase.RETURN);
    }

    private void face(Vec3 delta) {
        float angle=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        setYRot(angle);
        setYHeadRot(angle);
        yBodyRot=angle;
    }

    private void reverse() {
        direction=-direction;
        int next=index+direction;
        if (next>=0 && next<trail.size()) index=next;
        enter(Phase.PATROL);
    }

    private void wander(ServerLevel level) {
        if (phase()==Phase.READ) {
            if (ticks>=42 || !level.getBlockState(inscription).is(WoodBlocks.INSCRIBED_BARK.get())) enter(Phase.PATROL);
            else face(Vec3.atCenterOf(inscription).subtract(position()));
            return;
        }
        if (phase()==Phase.PATROL && readDelay==0 && tickCount%6==0) {
            for (var p:BlockPos.betweenClosed(blockPosition().offset(-2,-1,-2),blockPosition().offset(2,3,2))) {
                if (!level.getBlockState(p).is(WoodBlocks.INSCRIBED_BARK.get())) continue;
                inscription=p.immutable();
                readDelay=160;
                enter(Phase.READ);
                playSound(SoundEvents.BOOK_PAGE_TURN,.5f,.65f);
                return;
            }
        }
        if (trail.isEmpty()) return;
        var point=trail.get(index);
        if (distanceToSqr(Vec3.atBottomCenterOf(point))<.36) {
            if (phase()==Phase.RETURN) enter(Phase.PATROL);
            stalled=0;
            if (trail.size()==1) return;
            if (index+direction<0 || index+direction>=trail.size()) reverse();
            else index+=direction;
            point=trail.get(index);
        }
        if (phase()==Phase.PATROL && !DeadTrail.clear(level,point)) {
            reverse();
            return;
        }
        if (++stalled>(phase()==Phase.RETURN?160:42)) {
            reverse();
            return;
        }
        // The coordinate overload accepts a one-block miss, which skips adjacent waypoints.
        if (navigation.isDone() || ticks%16==0) navigation.moveTo(navigation.createPath(point,0),.78);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        var l=(ServerLevel)level();
        ticks++;
        if (readDelay>0) readDelay--;
        if (trail.isEmpty() && onGround() && !InscribedHollow.assign(l,this)) {
            var path=DeadTrail.trace(l,blockPosition(),getDirection());
            patrol(path,path.indexOf(blockPosition()));
        }
        var target=getTarget();
        if (target==null && tickCount%4==0) {
            target=l.getNearestPlayer(getX(),getY(),getZ(),10,e->e instanceof LivingEntity living
                    && canAttack(living) && hasLineOfSight(living));
            if (target!=null) {
                setTarget(target);
                unseen=0;
                enter(Phase.CHASE);
                playSound(SoundEvents.VEX_AMBIENT,.7f,.58f);
            }
        }
        if (target==null) { wander(l); return; }
        boolean visible=hasLineOfSight(target);
        unseen=visible?0:unseen+1;
        if (!canAttack(target) || unseen>=100 || distanceToSqr(target)>32*32) {
            setTarget(null);
            enter(Phase.RETURN);
            return;
        }
        if (phase()==Phase.RECOVER) {
            if (ticks>=26) enter(Phase.CHASE);
            return;
        }
        if (phase()==Phase.CHASE) {
            if (!visible) {
                navigation.stop();
                return;
            }
            lookAt(target,35,35);
            if (distanceToSqr(target)<=5.5*5.5 && onGround()) {
                charge=target.position().subtract(position()).multiply(1,0,1).normalize();
                enter(Phase.RAISE);
                face(charge);
                playSound(SoundEvents.VEX_CHARGE,.85f,.62f);
            } else if (navigation.isDone() || ticks%8==0) navigation.moveTo(target,1.18);
            return;
        }
        face(charge);
        if (phase()==Phase.RAISE) {
            if (ticks<14) return;
            enter(Phase.DASH);
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP,1,.75f);
        }
        if (visible && getBoundingBox().inflate(.38,.12,.38).intersects(target.getBoundingBox())) {
            doHurtTarget(target);
            enter(Phase.RECOVER);
            return;
        }
        var ahead=BlockPos.containing(position().add(charge.scale(.55)));
        if (ticks>=10 || horizontalCollision || !DeadTrail.clear(l,ahead)) {
            enter(Phase.RECOVER);
            return;
        }
        setDeltaMovement(charge.scale(.55).add(0,getDeltaMovement().y,0));
    }
}
