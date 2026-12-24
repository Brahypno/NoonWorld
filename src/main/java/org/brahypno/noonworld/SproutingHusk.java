package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.ForgeEventFactory;
import static org.brahypno.noonworld.HuskKind.*;

final class SproutingHusk extends Monster {
    enum Phase { BURIED, RISING, HUNT, WINDUP, STRIKE, SNARED, RECOVER, ROOTING, SPENT }
    private static final EntityDataAccessor<Integer> STATE=SynchedEntityData.defineId(SproutingHusk.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OLD=SynchedEntityData.defineId(SproutingHusk.class,EntityDataSerializers.BOOLEAN);
    final HuskKind kind;
    private int ticks, life, cooldown, lost;
    private Vec3 aim=Vec3.ZERO;
    private static final EntityDataAccessor<Boolean> CLAW=SynchedEntityData.defineId(SproutingHusk.class,EntityDataSerializers.BOOLEAN);
    boolean claw() { return entityData.get(CLAW); }
    int changed;

    SproutingHusk(EntityType<? extends Monster> type,Level level,HuskKind kind) {
        super(type,level);
        this.kind=kind;
        life=1800+random.nextInt(1201);
        xpReward=kind==BUTTRESS?9:6;
        if (kind==MIRE) setPathfindingMalus(net.minecraft.world.level.pathfinder.BlockPathTypes.WATER,0);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE,0);
        entityData.define(OLD,false);
        entityData.define(CLAW,false);
    }

    Phase phase() { return Phase.values()[entityData.get(STATE)]; }
    boolean old() { return entityData.get(OLD); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key==STATE) changed=tickCount;
    }
    private void enter(Phase next) {
        navigation.stop();
        ticks=0;
        entityData.set(STATE,next.ordinal());
    }

    @Override public MobType getMobType() { return MobType.UNDEAD; }
    @Override public boolean isPushable() { return phase()==Phase.HUNT || phase()==Phase.RECOVER; }
    @Override public boolean canDrownInFluidType(net.minecraftforge.fluids.FluidType type) {
        return !(kind==MIRE && type==net.minecraftforge.common.ForgeMod.WATER_TYPE.get()) && super.canDrownInFluidType(type);
    }
    @Override protected SoundEvent getAmbientSound() {
        if (phase()!=Phase.HUNT) return null;
        return switch(kind) {
            case MIRE -> SoundEvents.DROWNED_AMBIENT_WATER;
            case VINE -> SoundEvents.ZOMBIE_AMBIENT;
            case BUTTRESS -> SoundEvents.RAVAGER_AMBIENT;
            case SPLINTER -> SoundEvents.HUSK_AMBIENT;
        };
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) {
        return kind==MIRE?SoundEvents.DROWNED_HURT:SoundEvents.HUSK_HURT;
    }
    @Override protected SoundEvent getDeathSound() {
        return kind==MIRE?SoundEvents.DROWNED_DEATH:SoundEvents.ZOMBIE_DEATH;
    }
    @Override protected void playStepSound(BlockPos pos,net.minecraft.world.level.block.state.BlockState state) {
        if (phase()==Phase.HUNT) playSound(isInWater()?SoundEvents.PLAYER_SPLASH:SoundEvents.ROOTED_DIRT_STEP,.55f,.8f);
    }

    @Override public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("RootLife",life);
        t.putBoolean("Uprooted",phase()!=Phase.BURIED);
        t.putBoolean("Spent",phase()==Phase.SPENT);
    }
    @Override public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.contains("RootLife")) life=t.getInt("RootLife");
        if (t.getBoolean("Uprooted")) enter(t.getBoolean("Spent")?Phase.SPENT:life<=0?Phase.ROOTING:Phase.HUNT);
    }

    void hearRoot(ServerLevel l,Player player) {
        if (phase()==Phase.BURIED && isAlive() && canAttack(player)) wake(l,player);
    }

    private void wake(ServerLevel l,LivingEntity target) {
        setTarget(target);
        enter(Phase.RISING);
        playSound(SoundEvents.WOOD_BREAK,1,.58f);
        for (var b:l.getEntitiesOfClass(WoodBeast.class,getBoundingBox().inflate(9))) {
            if (b.kind==BeastKind.ROOT_HUNTER) {
                if (b.getTarget()==null) b.getNavigation().moveTo(this,1.1);
            } else if (b.getPose()!=Pose.SITTING) {
                if (b.kind==BeastKind.BLACK_CAT) b.playSound(SoundEvents.CAT_HISS,1,.85f);
                b.setTarget(null);
                b.retreatFrom(this);
            }
        }
        for (var i:l.getEntitiesOfClass(WoodInsect.class,getBoundingBox().inflate(6)))
            if (i.kind==WoodSpecies.SPOTTED || i.kind==WoodSpecies.RIPPLE)
                i.setDeltaMovement(i.position().subtract(position()).normalize().scale(.45).add(0,.47,0));
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        boolean hit=super.hurt(source,amount);
        if (hit && isAlive() && phase()==Phase.BURIED && level() instanceof ServerLevel l
                && source.getEntity() instanceof Player p && canAttack(p)) wake(l,p);
        return hit;
    }

    private boolean notice(Player p) {
        if (!canAttack(p)) return false;
        double d=distanceToSqr(p);
        return d<=(kind==MIRE && isInWater()?49:144) && hasLineOfSight(p)
                || d<=36 && p.onGround() && !p.isSteppingCarefully() && p.walkDist>p.walkDistO;
    }

    private void debris(ServerLevel l) {
        var block=l.getBlockState(blockPosition().below());
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,block),getX(),getY()+.15,getZ(),8,.4,.15,.4,.08);
        if (isInWater()) l.sendParticles(ParticleTypes.BUBBLE,getX(),getY()+.45,getZ(),10,.3,.18,.3,.08);
    }

    private void settle(ServerLevel l) {
        setTarget(null);
        var pos=blockPosition();
        var floor=l.getBlockState(pos.below());
        if (!onGround() || !(WoodBlocks.soil(floor) || floor.is(BlockTags.LOGS) || floor.is(BlockTags.DIRT)
                || floor.is(BlockTags.BASE_STONE_OVERWORLD))) {
            if (ticks%20==0) {
                var sites=InsectLights.nearby(l,pos,6,s->WoodBlocks.soil(s) || s.is(BlockTags.LOGS));
                sites.stream().filter(p->l.isEmptyBlock(p.above())).min(java.util.Comparator.comparingDouble(pos::distSqr))
                        .ifPresent(p->navigation.moveTo(p.getX()+.5,p.getY()+1,p.getZ()+.5,.7));
            }
            if (ticks>200) discard();
            return;
        }
        navigation.stop();
        if (ticks%4==0) debris(l);
        if (ticks<32) return;
        playSound(SoundEvents.ROOTED_DIRT_PLACE,1,.6f);
        enter(Phase.SPENT);
        if (!ForgeEventFactory.getMobGriefingEvent(l,this)) return;
        var growth=switch(kind) {
            case VINE -> WoodBlocks.COIL_FERN;
            case BUTTRESS -> WoodBlocks.ROOT_FUNGUS;
            case MIRE -> WoodBlocks.VELVET_MOSS;
            case SPLINTER -> WoodBlocks.IRON_FERN;
        };
        var plant=growth.get().defaultBlockState();
        if (isInWater()) {
            while (l.isWaterAt(pos)) pos=pos.above();
            plant=WoodBlocks.CRESCENT_PAD.get().defaultBlockState();
        }
        if (l.isEmptyBlock(pos) && plant.canSurvive(l,pos)) l.setBlockAndUpdate(pos,plant);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        var l=(ServerLevel)level();
        ticks++;
        if (phase()==Phase.SPENT) {
            if (ticks>60) discard();
            return;
        }
        if (phase()==Phase.ROOTING) { settle(l); return; }
        if (phase()==Phase.BURIED) {
            if (ticks%5==0) {
                var p=l.getNearestPlayer(getX(),getY(),getZ(),12,e->e instanceof Player player && notice(player));
                if (p!=null) wake(l,p);
            }
            return;
        }
        if (--life<=0) { enter(Phase.ROOTING); return; }
        if (life<300) entityData.set(OLD,true);
        if (phase()==Phase.RISING) {
            if (ticks%3==1) debris(l);
            if (ticks>=20) enter(Phase.HUNT);
            return;
        }
        if (cooldown>0) cooldown--;
        var target=getTarget();
        if (target==null || !canAttack(target) || distanceToSqr(target)>576 || lost>100) {
            setTarget(null);
            lost=0;
            if (phase()!=Phase.HUNT) enter(Phase.HUNT);
            if (ticks%5==0) setTarget(l.getNearestPlayer(getX(),getY(),getZ(),12,
                    e->e instanceof Player p && notice(p)));
            return;
        }
        boolean seen=hasLineOfSight(target);
        lost=seen?0:lost+1;
        if (phase()==Phase.HUNT) {
            lookAt(target,35,35);
            yBodyRot=getYRot();
            double d=distanceTo(target);
            boolean close=d<1.85;
            boolean ready=switch(kind) {
                case VINE -> d<5;
                case BUTTRESS -> d<7;
                case MIRE -> isInWater() && d<4.6;
                case SPLINTER -> d<=12;
            };
            if (seen && (close || ready && cooldown==0)) {
                entityData.set(CLAW,close);
                aim=target.getBoundingBox().getCenter();
                faceAim();
                enter(Phase.WINDUP);
                playSound(close?SoundEvents.HUSK_STEP:warning(),1,.7f);
                if (!close && kind==BUTTRESS) {
                    EchoRoot.strikeBelow(l,blockPosition(),this);
                    var front=position().add(aim.subtract(position()).normalize().scale(3));
                    if (l.getBlockState(BlockPos.containing(front.x,getY()-.2,front.z)).is(BlockTags.LOGS))
                        l.playSound(null,front.x,getY(),front.z,SoundEvents.WOOD_HIT,SoundSource.HOSTILE,1.4f,.55f);
                }
            } else if (ticks%21<(old()?6:13)) {
                if (ticks%21==1 || navigation.isDone()) navigation.moveTo(target,1.28);
            } else navigation.stop();
            return;
        }
        if (phase()==Phase.RECOVER) {
            if (ticks>=recovery) enter(Phase.HUNT);
            return;
        }
        if (phase()==Phase.SNARED) {
            if (!seen || distanceTo(target)>5.6 || ticks>=22) { recover(18); return; }
            if (distanceTo(target)>1.5) {
                target.setDeltaMovement(position().subtract(target.position()).normalize().scale(.28).add(0,.08,0));
                target.hurtMarked=true;
            }
            if (ticks==20 && distanceTo(target)<2) doHurtTarget(target);
            return;
        }
        if (phase()==Phase.WINDUP) {
            faceAim();
            if (ticks<(claw()?7:kind==SPLINTER?23:16)) return;
            if (claw()) {
                if (seen && distanceTo(target)<2.1) doHurtTarget(target);
                recover(17);
                return;
            }
            enter(Phase.STRIKE);
            cooldown=kind==SPLINTER?108:66;
            playSound(switch(kind) {
                case VINE -> SoundEvents.FISHING_BOBBER_THROW;
                case MIRE -> SoundEvents.PLAYER_SPLASH;
                case BUTTRESS -> SoundEvents.RAVAGER_ATTACK;
                case SPLINTER -> SoundEvents.WOOD_BREAK;
            },1,.85f);
        }
        strike(l,target);
    }

    private SoundEvent warning() {
        return switch(kind) {
            case VINE -> SoundEvents.VINE_BREAK;
            case BUTTRESS -> SoundEvents.WOOD_HIT;
            case MIRE -> SoundEvents.DROWNED_AMBIENT_WATER;
            case SPLINTER -> SoundEvents.CROSSBOW_LOADING_START;
        };
    }
    private int recovery;
    private void recover(int duration) {
        enter(Phase.RECOVER);
        recovery=duration;
    }
    private void faceAim() {
        Vec3 delta=aim.subtract(position());
        setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        yBodyRot=getYRot();
        setYHeadRot(yBodyRot);
    }

    private void strike(ServerLevel l,LivingEntity target) {
        if (kind==VINE || kind==SPLINTER) {
            int step=kind==VINE?ticks:ticks%11;
            if (step==0 && kind==SPLINTER) playSound(SoundEvents.CROSSBOW_SHOOT,1,1.35f);
            if (step<8 && ray(l,target,step)) {
                if (kind==VINE) { enter(Phase.SNARED); return; }
            }
            if (ticks>=(kind==VINE?8:30)) recover(kind==VINE?22:32);
            return;
        }
        if (ticks>0 && horizontalCollision) {
            playSound(SoundEvents.WOOD_BREAK,1,.65f);
            recover(42);
            return;
        }
        if (getBoundingBox().inflate(.38).intersects(target.getBoundingBox()) && hasLineOfSight(target)) {
            if (doHurtTarget(target)) {
                if (kind==MIRE) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,32,3));
                else {
                    target.knockback(1.35,getX()-target.getX(),getZ()-target.getZ());
                    target.hurtMarked=true;
                }
            }
            recover(24);
            return;
        }
        if (ticks>=(kind==MIRE?10:14)*(old()?.65:1)) { recover(24); return; }
        if (ticks==0) dash=aim.subtract(position()).multiply(1,0,1).normalize();
        var v=dash.scale(kind==MIRE?.42:.5);
        setDeltaMovement(v.x,kind==MIRE && ticks==0?.42:getDeltaMovement().y,v.z);
        if (ticks%2==0) debris(l);
    }

    private Vec3 dash=Vec3.ZERO;
    private boolean blocked;
    private boolean ray(ServerLevel l,LivingEntity target,int step) {
        if (step==0) blocked=false;
        if (blocked) return false;
        boolean vine=kind==VINE;
        var start=getEyePosition().add(0,-.35,0);
        var v=aim.subtract(start).normalize().scale((vine?5.:12.)/8);
        var a=start.add(v.scale(step));
        var b=a.add(v);
        var hit=l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
        blocked=hit.getType()!=HitResult.Type.MISS;
        b=hit.getLocation();
        var material=vine?Blocks.VINE:Blocks.DARK_OAK_LOG;
        for (int j=0;j<6;j++) {
            var point=a.lerp(b,j/6.);
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,material.defaultBlockState()),
                    point.x,point.y,point.z,2,.018,.018,.018,.01);
        }
        var box=target.getBoundingBox().inflate(.12);
        if (!box.contains(a) && box.clip(a,b).isEmpty()) return false;
        blocked=true;
        if (vine) return !target.isBlocking();
        target.hurt(damageSources().mobProjectile(this,this),4);
        return true;
    }

    @Override public InteractionResult mobInteract(Player player,InteractionHand hand) {
        var tool=player.getItemInHand(hand);
        if (phase()!=Phase.SNARED || !tool.is(Items.SHEARS)) return InteractionResult.PASS;
        if (!level().isClientSide) {
            recover(28);
            tool.hurtAndBreak(1,player,p->p.broadcastBreakEvent(hand));
            playSound(SoundEvents.SHEEP_SHEAR,1,1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
