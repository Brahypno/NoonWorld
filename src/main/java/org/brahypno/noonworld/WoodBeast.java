package org.brahypno.noonworld;

import java.util.Comparator;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import static org.brahypno.noonworld.BeastKind.*;
import static org.brahypno.noonworld.WoodBlocks.*;

final class WoodBeast extends WoodlandMob implements OwnableEntity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(WoodBeast.class,EntityDataSerializers.OPTIONAL_UUID);
    private boolean orderedSit, following, handFed;

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OWNER,Optional.empty());
    }

    @Override public UUID getOwnerUUID() { return entityData.get(OWNER).orElse(null); }

    @Override public boolean isAlliedTo(Entity e) {
        UUID owner=getOwnerUUID();
        return owner!=null && (owner.equals(e.getUUID()) ||
                e instanceof OwnableEntity pet && owner.equals(pet.getOwnerUUID())) || super.isAlliedTo(e);
    }

    @Override boolean breeds() { return kind!=ROOT_HUNTER; }

    @Override public boolean canFallInLove() {
        return !orderedSit && chew==0 && getTarget()==null && super.canFallInLove();
    }

    private void command(boolean sitHere) {
        orderedSit=sitHere;
        following=!sitHere;
        setTarget(null);
        setShiftKeyDown(false);
        setSprinting(false);
        navigation.stop();
        flee=crouch=lunge=distracted=0;
        standUp();
        if (sitHere) {
            resetLove();
            if (onGround() && !isInWater()) setPose(Pose.SITTING);
        }
    }

    private boolean obeyOwner(ServerLevel l) {
        if (orderedSit) {
            navigation.stop();
            setPose(onGround() && !isInWater()?Pose.SITTING:Pose.STANDING);
            if (isInWater()) getJumpControl().jump();
            return true;
        }
        var owner=getOwner();
        if (owner==null || !owner.isAlive() || owner.isSpectator() || isLeashed() || isPassenger()) return false;
        double distance=distanceToSqr(owner);
        if (distance<6.25) {
            if (following) navigation.stop();
            following=false;
        }
        if (distance>36) following=true;
        if (!following) return false;
        standUp();
        setTarget(null);
        setShiftKeyDown(false);
        getLookControl().setLookAt(owner,30,30);
        if (tickCount%10==0) {
            if (distance>144) {
                for (int i=0;i<10;i++) {
                    var p=owner.blockPosition().offset(random.nextInt(7)-3,random.nextInt(3)-1,random.nextInt(7)-3);
                    if (p.distSqr(owner.blockPosition())<4 || !WoodInsect.loaded(l,p)
                            || !l.getWorldBorder().isWithinBounds(p)
                            || net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getBlockPathTypeStatic(l,p.mutable())
                                !=BlockPathTypes.WALKABLE) continue;
                    Vec3 dest=Vec3.atBottomCenterOf(p);
                    if (!l.noCollision(this,getBoundingBox().move(dest.subtract(position())))) continue;
                    navigation.stop();
                    teleportTo(dest.x,dest.y,dest.z);
                    return true;
                }
            }
            navigation.moveTo(owner,1.18);
        }
        return true;
    }

    final BeastKind kind;
    @Override Aspect largeAspect() {
        return switch (kind) {
            case BLACK_CAT, STAR_NOSED_MOLE -> Aspect.MOON;
            case ROOT_MOLE -> Aspect.KNOCK;
            case FRUIT_BEAST -> Aspect.NECTAR;
            case ROOT_HUNTER -> Aspect.EDGE;
        };
    }
    MoleBurrow den;
    int roam;
    private int retry, attackDelay, pursuit, flee, trust, carrying, lunge, distracted;
    private UUID friend;
    private UUID feeder;
    private int chew, crouch;
    private static final byte SWAT=80;
    private int pawTicks, swatDelay;
    private LivingEntity pawTarget;

    @Override public void handleEntityEvent(byte event) {
        if (event==SWAT) pawTicks=12;
        else super.handleEntityEvent(event);
    }

    float pawPhase(float partial) {
        return pawTicks>0?(12-pawTicks+partial)/12f:0;
    }

    boolean smallEnough(LivingEntity e) {
        var box=e.getBoundingBox();
        var cat=getBoundingBox();
        return box.getXsize()*box.getYsize()*box.getZsize()*2<=cat.getXsize()*cat.getYsize()*cat.getZsize();
    }

    private boolean withinPaw(LivingEntity e) {
        return e.isAlive() && !isAlliedTo(e) && getBoundingBox().inflate(.68*getScale()).intersects(e.getBoundingBox())
                && smallEnough(e) && hasLineOfSight(e);
    }

    private void startSwat(LivingEntity e) {
        pawTarget=e;
        swatDelay=5;
        navigation.stop();
        setShiftKeyDown(false);
        float angle=(float)Math.toDegrees(Math.atan2(getZ()-e.getZ(),getX()-e.getX()))+90;
        setYRot(angle);
        yBodyRot=angle;
        setYHeadRot(angle);
        level().broadcastEntityEvent(this,SWAT);
    }

    private void finishSwat() {
        var e=pawTarget;
        pawTarget=null;
        attackDelay=22;
        if (!withinPaw(e)) return;
        playSound(SoundEvents.PLAYER_ATTACK_WEAK,.65f,1.45f);
        if (getTarget()==e && doHurtTarget(e) && !e.isAlive()) {
            setTarget(null);
            heal(4);
        } else e.knockback(.3,getX()-e.getX(),getZ()-e.getZ());
    }
    private int idleTicks, sittingTicks;
    private float previousSit, sit;

    @Override public void tick() {
        super.tick();
        if (kind==BLACK_CAT && level().isClientSide) {
            if (pawTicks>0) pawTicks--;
            previousSit=sit;
            sit=Math.max(0,Math.min(1,sit+(getPose()==Pose.SITTING?.125f:-.25f)));
        }
    }

    float sitAmount(float partial) {
        return net.minecraft.util.Mth.lerp(partial,previousSit,sit);
    }

    private void standUp() {
        idleTicks=0;
        sittingTicks=0;
        if (getPose()==Pose.SITTING) setPose(Pose.STANDING);
    }

    private boolean restCat() {
        if (!onGround() || isInWater() || !navigation.isDone() || getDeltaMovement().horizontalDistanceSqr()>.001) {
            standUp();
            return false;
        }
        if (sittingTicks>0) {
            if (--sittingTicks==0) standUp();
            return true;
        }
        if (++idleTicks<50) return false;
        sittingTicks=80+random.nextInt(101);
        setPose(Pose.SITTING);
        return true;
    }
    private BlockPos refuge;
    private BlockPos cache;
    private boolean moss;
    private Vec3 retreat;

    WoodBeast(EntityType<? extends WoodBeast> type,Level level,BeastKind kind) {
        super(type,level);
        this.kind=kind;
        if (kind==STAR_NOSED_MOLE) setPathfindingMalus(BlockPathTypes.WATER,0);
        else getNavigation().setCanFloat(true);
    }

    @Override public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (getOwnerUUID()!=null) t.putUUID("Owner",getOwnerUUID());
        t.putBoolean("OrderedSit",orderedSit);
        t.putBoolean("HandFed",handFed);
        if (den!=null) den.save(t);
        if (friend!=null) t.putUUID("Friend",friend);
        if (refuge!=null) t.putLong("Refuge",refuge.asLong());
        if (cache!=null) t.putLong("Cache",cache.asLong());
        t.putBoolean("Moss",moss);
        t.putInt("Trust",trust);
        t.putInt("Chew",chew);
        if (feeder!=null) t.putUUID("Feeder",feeder);
        t.putInt("FruitTime",carrying);
        t.putInt("Roam",roam);
    }

    @Override public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (kind==BLACK_CAT) {
            entityData.set(OWNER,t.hasUUID("Owner")?Optional.of(t.getUUID("Owner")):Optional.empty());
            orderedSit=getOwnerUUID()!=null && t.getBoolean("OrderedSit");
            handFed=t.getBoolean("HandFed");
        }
        if (kind.mole()) den=MoleBurrow.read(t,kind==STAR_NOSED_MOLE);
        friend=t.hasUUID("Friend")?t.getUUID("Friend"):null;
        refuge=t.contains("Refuge")?BlockPos.of(t.getLong("Refuge")):null;
        cache=t.contains("Cache")?BlockPos.of(t.getLong("Cache")):null;
        moss=t.getBoolean("Moss");
        trust=t.getInt("Trust");
        chew=t.getInt("Chew");
        feeder=t.hasUUID("Feeder")?t.getUUID("Feeder"):null;
        carrying=t.getInt("FruitTime");
        roam=t.getInt("Roam");
    }

    @Override protected SoundEvent getAmbientSound() {
        return switch(kind) {
            case BLACK_CAT -> getOwnerUUID()!=null || trust>=3?SoundEvents.CAT_PURR:SoundEvents.CAT_AMBIENT;
            case ROOT_HUNTER -> SoundEvents.WOLF_GROWL;
            case FRUIT_BEAST -> SoundEvents.FOX_AMBIENT;
            case STAR_NOSED_MOLE -> SoundEvents.AXOLOTL_IDLE_WATER;
            case ROOT_MOLE -> SoundEvents.RABBIT_AMBIENT;
        };
    }
    @Override protected SoundEvent getHurtSound(DamageSource d) {
        return switch(kind) {
            case BLACK_CAT -> SoundEvents.CAT_HURT;
            case ROOT_HUNTER -> SoundEvents.WOLF_HURT;
            case FRUIT_BEAST -> SoundEvents.FOX_HURT;
            default -> SoundEvents.RABBIT_HURT;
        };
    }
    @Override protected SoundEvent getDeathSound() {
        return switch(kind) {
            case BLACK_CAT -> SoundEvents.CAT_DEATH;
            case ROOT_HUNTER -> SoundEvents.WOLF_DEATH;
            case FRUIT_BEAST -> SoundEvents.FOX_DEATH;
            default -> SoundEvents.RABBIT_DEATH;
        };
    }
    @Override public float getVoicePitch() { return super.getVoicePitch()*(kind==ROOT_HUNTER?.55f:kind.mole()?1.35f:1); }

    private boolean bait(ItemStack item) {
        return switch (kind) {
            case BLACK_CAT -> item.is(Items.COD)||item.is(Items.SALMON);
            case ROOT_MOLE -> item.is(WoodSpecies.LITTER.body.get()) || item.is(WoodSpecies.PITH.body.get());
            case STAR_NOSED_MOLE -> item.is(WoodSpecies.MUD.body.get());
            default -> item.is(DARK_FRUIT.get().asItem());
        };
    }

    private void takeFood(ItemStack stack,UUID owner) {
        if (kind!=BLACK_CAT) {
            eat(owner);
            return;
        }
        standUp();
        navigation.stop();
        setTarget(null);
        setShiftKeyDown(false);
        setItemSlot(EquipmentSlot.MAINHAND,stack.copyWithCount(1));
        setDropChance(EquipmentSlot.MAINHAND,2);
        feeder=owner;
        chew=54;
    }

    private void chewFish(ServerLevel l) {
        navigation.stop();
        var fish=getMainHandItem();
        if (!bait(fish)) { chew=0; feeder=null; handFed=false; return; }
        if (--chew==0) {
            setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            eat(feeder);
            feeder=null;
            handFed=false;
        } else if (chew<=36 && chew%7==0) {
            playSound(SoundEvents.CAT_EAT,.65f,.86f+random.nextFloat()*.27f);
            var mouth=position().add(Vec3.directionFromRotation(0,yBodyRot).scale(.61*getScale()))
                    .add(0,.32*getScale(),0);
            l.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM,fish),
                    mouth.x,mouth.y,mouth.z,4,.065,.045,.065,.035);
        }
    }

    private void eat(UUID owner) {
        if (kind==BLACK_CAT && owner!=null && getOwnerUUID()==null) {
            trust=owner.equals(friend)?Math.min(3,trust+1):1;
            friend=owner;
            var player=level().getPlayerByUUID(owner);
            if (handFed && player!=null) {
                if ((trust>=3 || random.nextInt(3)==0) && !ForgeEventFactory.onAnimalTame(this,player)) {
                    entityData.set(OWNER,Optional.of(owner));
                    setPersistenceRequired();
                    command(false);
                    ((ServerLevel)level()).sendParticles(ParticleTypes.HEART,getX(),getY()+getBbHeight(),getZ(),7,.24,.18,.24,.01);
                } else ((ServerLevel)level()).sendParticles(ParticleTypes.SMOKE,getX(),getEyeY(),getZ(),6,.2,.15,.2,.01);
            }
        }
        heal(3);
        playSound(kind==BLACK_CAT?SoundEvents.CAT_EAT:SoundEvents.FOX_EAT,.8f,getVoicePitch());
        setTarget(null);
        distracted=kind==ROOT_HUNTER?90:32;
    }

    @Override public InteractionResult mobInteract(Player p,InteractionHand hand) {
        var item=p.getItemInHand(hand);
        if (item.is(DARK_FRUIT.get().asItem())) {
            if (!breeds() || orderedSit && !isBaby()) return InteractionResult.PASS;
            var result=super.mobInteract(p,hand);
            if (!level().isClientSide && isInLove() && kind==BLACK_CAT) standUp();
            return result;
        }
        if (kind==BLACK_CAT && p.getUUID().equals(getOwnerUUID()) && hand==InteractionHand.MAIN_HAND
                && item.isEmpty() && !bait(p.getOffhandItem()) && !p.getOffhandItem().is(DARK_FRUIT.get().asItem())) {
            if (!level().isClientSide) command(!orderedSit);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (kind==ROOT_HUNTER || !bait(item)) return super.mobInteract(p,hand);
        if (chew>0 || getOwnerUUID()!=null && !p.getUUID().equals(getOwnerUUID())) return InteractionResult.PASS;
        if (!level().isClientSide) {
            handFed=kind==BLACK_CAT;
            takeFood(item,p.getUUID());
            if (!p.getAbilities().instabuild) item.shrink(1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private <T extends Entity> T nearest(Class<T> type,int range,Predicate<T> filter) {
        return level().getEntitiesOfClass(type,getBoundingBox().inflate(range),
                e->e!=this && e.isAlive() && !e.isSpectator() && filter.test(e))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private void hunt(LivingEntity e) {
        if (kind==BLACK_CAT) standUp();
        setTarget(e);
        pursuit=150;
    }

    void defend(LivingEntity e) {
        if (orderedSit || isAlliedTo(e)) return;
        if (level().getDifficulty()==Difficulty.PEACEFUL || !canAttack(e)) return;
        hunt(e);
        if (kind==FRUIT_BEAST) {
            playSound(SoundEvents.FOX_SCREECH,1,1.25f);
            for (var b:level().getEntitiesOfClass(WoodBeast.class,getBoundingBox().inflate(7),b->b.kind==FRUIT_BEAST)) {
                b.hunt(e);
                b.attackDelay=b.getId()%3*7;
            }
        }
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        boolean hit=super.hurt(source,amount);
        if (hit && !level().isClientSide && source.getEntity() instanceof LivingEntity attacker) defend(attacker);
        return hit;
    }

    boolean prey(LivingEntity e) {
        if (e instanceof WoodInsect i && !i.cocoon()) return switch(kind) {
            case BLACK_CAT -> !i.kind.bee() && !i.kind.worm() && i.getY()-getY()<1.4;
            case ROOT_MOLE -> i.kind==WoodSpecies.LITTER || i.kind==WoodSpecies.PITH;
            case STAR_NOSED_MOLE -> i.kind==WoodSpecies.MUD;
            default -> false;
        };
        if (e instanceof WoodBeast b) return kind==BLACK_CAT && b.kind==ROOT_MOLE
                || kind==ROOT_HUNTER && b.kind==FRUIT_BEAST;
        if (kind!=ROOT_HUNTER || !(e instanceof Player p) || p.isCreative()) return false;
        double range=p.isShiftKeyDown()?3:p.getBlockStateOn().is(VELVET_MOSS.get())?5:p.isSprinting()?16:10;
        return distanceToSqr(p)<range*range;
    }

    private void retreatFrom(Entity e) {
        if (kind==BLACK_CAT) standUp();
        setTarget(null);
        retreat=position().subtract(e.position()).horizontalDistanceSqr()<.01?new Vec3(1,0,0):
                position().subtract(e.position()).multiply(1,0,1).normalize();
        flee=52;
        if (kind==BLACK_CAT && e instanceof LivingEntity enemy && enemy.getMobType()==MobType.UNDEAD) {
            for (int height=3;height>0;height--) {
                var high=BlockPos.containing(position().add(retreat.scale(4))).above(height);
                if (level().isEmptyBlock(high) && level().getBlockState(high.below()).isSolidRender(level(),high.below())) {
                    retreat=Vec3.atBottomCenterOf(high).subtract(position()).scale(.2);
                    break;
                }
            }
        }
        if (den!=null && den.complete()) {
            den.leaving=distanceToSqr(Vec3.atCenterOf(den.exit))>distanceToSqr(Vec3.atCenterOf(den.start));
            den.blocked=0;
            roam=0;
        }
    }

    private boolean danger() {
        if (kind==ROOT_HUNTER) return false;
        var threat=nearest(LivingEntity.class,6,e -> switch(kind) {
            case BLACK_CAT -> e.getMobType()==MobType.UNDEAD || getOwnerUUID()==null && e instanceof Player p && p.isSprinting()
                    && !(trust>=3 && p.getUUID().equals(friend));
            case ROOT_MOLE -> e instanceof WoodBeast b && b.kind==BLACK_CAT ||
                    e instanceof WoodInsect i && i.kind==WoodSpecies.SAW;
            case STAR_NOSED_MOLE -> e.isInWater() && e.getMobType()==MobType.UNDEAD;
            case FRUIT_BEAST -> e instanceof WoodBeast b && b.kind==ROOT_HUNTER;
            default -> false;
        });
        if (threat==null) return false;
        if (kind==BLACK_CAT) playSound(SoundEvents.CAT_HISS,.8f,1);
        retreatFrom(threat);
        return true;
    }

    void walk(BlockPos pos,double speed) {
        var to=Vec3.atBottomCenterOf(pos);
        if (isInWater() && kind==STAR_NOSED_MOLE && distanceToSqr(to)<16) {
            swim(to);
        } else if (distanceToSqr(to)<1.8 && Math.abs(to.y-getY())<.55) {
            navigation.stop();
            getMoveControl().setWantedPosition(to.x,to.y,to.z,speed);
        } else if (tickCount%8==0 || navigation.isDone()) navigation.moveTo(to.x,to.y,to.z,speed);
    }

    private void swim(Vec3 to) {
        navigation.stop();
        var d=to.subtract(position());
        setDeltaMovement(d.normalize().scale(.16).add(0,.018,0));
        setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        yBodyRot=getYRot();
    }

    void abandon() {
        den=null;
        retry=160;
        navigation.stop();
    }

    private void pursue(ServerLevel l,LivingEntity target) {
        double d=distanceToSqr(target);
        if (!target.isAlive() || --pursuit<=0 || !canAttack(target) || d>400
                || kind==FRUIT_BEAST && d>36 || target instanceof Player && l.getDifficulty()==Difficulty.PEACEFUL) {
            setTarget(null);
            navigation.stop();
            return;
        }
        getLookControl().setLookAt(target,45,45);
        if (kind==BLACK_CAT && onGround() && attackDelay==0 && withinPaw(target)) {
            startSwat(target);
            return;
        }
        if (kind==BLACK_CAT && lunge==0 && attackDelay==0 && onGround() && !isInWater()) {
            setShiftKeyDown(d>2);
            if (d>2 && d<=23 && hasLineOfSight(target)) {
                navigation.stop();
                if (++crouch<9) return;
                crouch=0;
                var delta=target.position().add(target.getDeltaMovement().scale(3)).subtract(position());
                var flat=delta.multiply(1,0,1);
                setShiftKeyDown(false);
                setSprinting(true);
                setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
                yBodyRot=getYRot();
                setDeltaMovement(flat.normalize().scale(Math.min(.78,flat.length()/6.8))
                        .add(0,.44+Math.min(.09,Math.max(0,delta.y*.1)),0));
                playSound(SoundEvents.CAT_HISS,.38f,1.24f);
                lunge=16;
            } else crouch=0;
        }
        if (kind==ROOT_HUNTER && lunge==0 && attackDelay==0 && onGround() && d>4 && d<40 && hasLineOfSight(target)) {
            playSound(SoundEvents.WOLF_GROWL,1,.55f);
            var direction=target.position().add(target.getDeltaMovement().scale(5)).subtract(position()).multiply(1,0,1).normalize();
            navigation.stop();
            setDeltaMovement(direction.scale(.82).add(0,.36,0));
            lunge=14;
            for (var i:l.getEntitiesOfClass(WoodInsect.class,getBoundingBox().inflate(6),i->i.kind==WoodSpecies.SPOTTED))
                i.setDeltaMovement(i.position().subtract(position()).normalize().add(0,.65,0));
        }
        if (lunge==0) {
            if (kind==STAR_NOSED_MOLE && isInWater()) swim(target.position());
            else if (kind==STAR_NOSED_MOLE && target.isInWater() && d<12) walk(target.blockPosition(),1.3);
            else if (tickCount%6==0 || navigation.isDone()) navigation.moveTo(target,isShiftKeyDown()?.84:1.32);
        }
        double reach=(getBbWidth()+target.getBbWidth())*.5+.65;
        if (getBoundingBox().inflate(.62).intersects(target.getBoundingBox()) && d<reach*reach+1
                && attackDelay==0 && hasLineOfSight(target)) {
            playSound(kind==BLACK_CAT?SoundEvents.CAT_HISS:SoundEvents.FOX_BITE,.85f,getVoicePitch());
            if (doHurtTarget(target) && !target.isAlive()) {
                heal(4);
                setTarget(null);
                roam=0;
                if (den!=null) den.leaving=false;
                l.sendParticles(ParticleTypes.POOF,getX(),getY()+.3,getZ(),4,.15,.1,.15,.02);
            } else if (kind!=ROOT_HUNTER && kind!=FRUIT_BEAST && !prey(target)) retreatFrom(target);
            lunge=0;
            attackDelay=kind==ROOT_HUNTER?38:19;
        }
    }

    private boolean droppedFood(ServerLevel l) {
        if (!ForgeEventFactory.getMobGriefingEvent(l,this) || kind==BLACK_CAT && !getMainHandItem().isEmpty()) return false;
        var item=nearest(ItemEntity.class,10,e->bait(e.getItem()) && hasLineOfSight(e));
        if (item==null) return false;
        if (kind==BLACK_CAT) standUp();
        if (distanceToSqr(item)<1.8) {
            var stack=item.getItem().copy();
            takeFood(stack,item.getOwner()==null?null:item.getOwner().getUUID());
            stack.shrink(1);
            if (stack.isEmpty()) item.discard();
            else item.setItem(stack.copy());
        } else navigation.moveTo(item,1.2);
        return true;
    }

    boolean guards(BlockPos p) { return kind==FRUIT_BEAST && p.equals(cache); }

    private void mend(ServerLevel l) {
        if (!ForgeEventFactory.getMobGriefingEvent(l,this)) return;
        if (moss && distanceToSqr(Vec3.atCenterOf(den.nest))<2) {
            var rim=den.start;
            var cover=VELVET_MOSS.get().defaultBlockState();
            if (l.isEmptyBlock(rim) && cover.canSurvive(l,rim) && l.setBlockAndUpdate(rim,cover)) {
                moss=false;
                playSound(SoundEvents.MOSS_PLACE,.6f,1.2f);
            }
        } else if (!moss && isInWater() && l.isEmptyBlock(den.start)) {
            var stem=nearest(ItemEntity.class,2,i->i.getItem().is(VELVET_MOSS.get().asItem()) && hasLineOfSight(i));
            if (stem!=null) {
                var stack=stem.getItem().copy();
                stack.shrink(1);
                if (stack.isEmpty()) stem.discard();
                else stem.setItem(stack);
                moss=true;
                roam=0;
                den.leaving=false;
            }
        }
    }

    private boolean fruit(ServerLevel l) {
        if (carrying>0) {
            if (--carrying==0) {
                boolean planted=false;
                if (ForgeEventFactory.getMobGriefingEvent(l,this)) {
                    for (var p:BlockPos.betweenClosed(blockPosition().offset(-1,0,-1),blockPosition().offset(1,2,1))) {
                        if (!l.isEmptyBlock(p) || !DARK_FRUIT.get().defaultBlockState().canSurvive(l,p)) continue;
                        if (l.setBlockAndUpdate(p,DARK_FRUIT.get().defaultBlockState().setValue(DarkFruit.AGE,0))) {
                            cache=p.immutable();
                            planted=true;
                            break;
                        }
                    }
                }
                if (!planted) spawnAtLocation(DARK_FRUIT.get().asItem());
                setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            } else if (refuge!=null) walk(refuge,1);
            return true;
        }
        if (tickCount%25!=0 || !ForgeEventFactory.getMobGriefingEvent(l,this)) return false;
        for (var pos:InsectLights.nearby(l,blockPosition(),8,s->s.is(DARK_FRUIT.get()) && s.getValue(DarkFruit.AGE)==DarkFruit.RIPE)) {
            if (guards(pos)) continue;
            if (distanceToSqr(Vec3.atCenterOf(pos))<3 && l.getBlockState(pos).is(DARK_FRUIT.get())
                    && ForgeEventFactory.onEntityDestroyBlock(this,pos,l.getBlockState(pos))) {
                l.setBlockAndUpdate(pos,l.getBlockState(pos).setValue(DarkFruit.AGE,0));
                carrying=120;
                setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(DARK_FRUIT.get()));
                playSound(SoundEvents.FOX_EAT,.8f,1);
            } else walk(pos,1.1);
            return true;
        }
        return false;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        var l=(ServerLevel)level();
        if (refuge==null) refuge=blockPosition();
        if (retry>0) retry--;
        if (roam>0) roam--;
        if (attackDelay>0) attackDelay--;
        if (lunge>0 && --lunge==0) attackDelay=24;
        if (kind==BLACK_CAT) {
            if (pawTarget!=null) {
                if (orderedSit || isInLove() || chew>0 || !onGround()) pawTarget=null;
                else {
                    if (--swatDelay<=0) finishSwat();
                    return;
                }
            }
            if (onGround() && isSprinting() && lunge<15) {
                setSprinting(false);
                lunge=0;
            }
            if (getTarget()==null) crouch=0;
            if (chew>0 && getTarget()==null && flee==0) { chewFish(l); return; }
            if (getOwnerUUID()!=null && (orderedSit || !isInLove()) && obeyOwner(l)) return;
        }
        if (isInLove()) return;
        if (distracted>0) { distracted--; navigation.stop(); return; }
        if (isInWater() && kind!=STAR_NOSED_MOLE) getJumpControl().jump();
        if (kind==STAR_NOSED_MOLE && isInWater() && getAirSupply()<80) { swim(position().add(0,2,0)); return; }
        if (tickCount%8==0 && (kind==ROOT_HUNTER || kind==FRUIT_BEAST && getTarget()!=null) && droppedFood(l)) {
            setTarget(null);
            return;
        }
        if (kind==STAR_NOSED_MOLE && den!=null && den.complete() && tickCount%10==0) mend(l);
        if (flee>0) {
            flee--;
            if (den!=null && den.complete()) walk(den.leaving?den.exit:den.start,1.45);
            else if (tickCount%8==0) walk(BlockPos.containing(position().add(retreat.scale(5))),1.48);
            return;
        }
        if (getTarget()!=null) {
            if (getTarget() instanceof WoodInsect && tickCount%10==0 && danger()) return;
            pursue(l,getTarget());
            return;
        }
        setShiftKeyDown(false);
        if (tickCount%10==0) {
            if (danger() || droppedFood(l)) return;
            if (kind==STAR_NOSED_MOLE && den!=null && den.complete() && roam>0 && !isInWater()) {
                var mud=nearest(WoodInsect.class,8,i->i.kind==WoodSpecies.MUD && i.isInWater());
                if (mud!=null) { walk(mud.blockPosition(),1.2); return; }
            }
            if (!isBaby() && kind!=FRUIT_BEAST && (kind!=ROOT_HUNTER || l.getDifficulty()!=Difficulty.PEACEFUL)) {
                var victim=nearest(LivingEntity.class,16,e->prey(e) && canAttack(e) && hasLineOfSight(e));
                if (victim!=null) { hunt(victim); return; }
                if (kind==BLACK_CAT && attackDelay==0 && onGround() && tickCount%40==0) {
                    var tiny=nearest(LivingEntity.class,2,e->!(e instanceof Player) && !e.isBaby()
                            && !(e instanceof OwnableEntity owned && owned.getOwnerUUID()!=null)
                            && !(e instanceof WoodInsect i && i.cocoon()) && withinPaw(e));
                    if (tiny!=null) { standUp(); startSwat(tiny); return; }
                }
            }
        }
        if (kind==BLACK_CAT && restCat()) return;
        if (kind.mole()) {
            if (den==null && retry==0 && onGround() && ForgeEventFactory.getMobGriefingEvent(l,this)) {
                den=MoleBurrow.plan(l,blockPosition(),kind==STAR_NOSED_MOLE);
                retry=50;
            }
            if (den!=null && roam==0) { den.tick(l,this); return; }
        }
        if (kind==FRUIT_BEAST && fruit(l)) return;
        if (tickCount%70==0 && navigation.isDone()) {
            var to=net.minecraft.world.entity.ai.util.DefaultRandomPos.getPos(this,6,3);
            if (to!=null) navigation.moveTo(to.x,to.y,to.z,.85);
        }
    }
}
