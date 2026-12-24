package org.brahypno.noonworld;

import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import static org.brahypno.noonworld.WoodSpecies.*;

final class WoodInsect extends WoodlandMob {
    private static final EntityDataAccessor<Boolean> PUPA =
            SynchedEntityData.defineId(WoodInsect.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> POLLEN =
            SynchedEntityData.defineId(WoodInsect.class, EntityDataSerializers.BOOLEAN);
    final WoodSpecies kind;

    @Override boolean breeds() { return !kind.hostile() && !kind.worm(); }

    @Override public WoodlandMob getBreedOffspring(ServerLevel l,net.minecraft.world.entity.AgeableMob partner) {
        if (!breeds() || partner.getType()!=getType()) return null;
        if (kind.bee()) {
            var child=(WoodInsect)super.getBreedOffspring(l,partner);
            if (child!=null) child.home=home;
            return child;
        }
        for (var larva:WoodSpecies.values()) {
            if (larva.adult()!=kind) continue;
            var child=larva.type.get().create(l);
            if (child!=null) child.setPersistenceRequired();
            return child;
        }
        return null;
    }

    // A worm already represents a larval stage and uses its own development clock.
    @Override public void setBaby(boolean baby) {
        if (!kind.worm()) super.setBaby(baby);
    }

    @Override public net.minecraft.world.InteractionResult mobInteract(Player p,net.minecraft.world.InteractionHand hand) {
        var stack=p.getItemInHand(hand);
        if (kind.worm() && !kind.hostile() && !cocoon() && development<11999
                && stack.is(WoodBlocks.DARK_FRUIT.get().asItem())) {
            if (level() instanceof ServerLevel l) {
                usePlayerItem(p,hand,stack);
                development=Math.min(11999,development+Math.max(20,(12000-development)/10));
                l.sendParticles(ParticleTypes.HAPPY_VILLAGER,getX(),getY()+.3,getZ(),5,.2,.1,.2,0);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(p,hand);
    }

    @Override Aspect largeAspect() {
        return switch (kind) {
            case SPOTTED, SILK, PIERCER, LITTER -> Aspect.MOTH;
            case RIPPLE, MUD -> Aspect.MOON;
            case BELL, MOSS -> Aspect.NECTAR;
            case MARROW, PITH, SAW -> Aspect.KNOCK;
        };
    }
    BlockPos home;
    private BlockPos lamp, bloom, lastFlower;
    private int visit, cooldown, attackDelay, anger, development, nectar;
    private Vec3 destination;
    private Vec3 charge;
    private int nextFlight;

    WoodInsect(EntityType<? extends WoodInsect> type, Level level, WoodSpecies kind) {
        super(type,level);
        this.kind = kind;
        if (!kind.worm()) {
            setNoGravity(true);
            moveControl = new FlyingMoveControl(this, 45, true);
            navigation = new FlyingPathNavigation(this,level);
            setPathfindingMalus(BlockPathTypes.DANGER_FIRE,0);
            setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE,0);
            setPathfindingMalus(BlockPathTypes.WATER,-1);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PUPA,false);
        entityData.define(POLLEN,false);
    }

    boolean cocoon() { return entityData.get(PUPA); }
    boolean pollen() { return entityData.get(POLLEN); }
    @Override
    public boolean canDrownInFluidType(net.minecraftforge.fluids.FluidType type) {
        return kind != MUD && kind != RIPPLE && super.canDrownInFluidType(type);
    }

    static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }
    @Override public boolean isPushable() { return kind.worm() && !cocoon(); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource damage) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return kind.hostile(); }

    @Override
    public void addAdditionalSaveData(CompoundTag data) {
        super.addAdditionalSaveData(data);
        data.putInt("Development",development);
        data.putBoolean("Pupa",cocoon());
        data.putInt("Nectar",nectar);
        if (home != null) data.putLong("Nest",home.asLong());
        if (lastFlower != null) data.putLong("PollenSource",lastFlower.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data);
        development = data.getInt("Development");
        entityData.set(PUPA,data.getBoolean("Pupa"));
        nectar = data.getInt("Nectar");
        home = data.contains("Nest") ? BlockPos.of(data.getLong("Nest")) : null;
        lastFlower = data.contains("PollenSource") ? BlockPos.of(data.getLong("PollenSource")) : null;
        entityData.set(POLLEN,lastFlower != null || nectar > 0);
    }

    @Override
    public boolean hurt(DamageSource damage, float amount) {
        boolean hit = super.hurt(damage,amount);
        if (hit && level() instanceof ServerLevel server && damage.getEntity() instanceof LivingEntity attacker) {
            for (var insect : server.getEntitiesOfClass(WoodInsect.class,getBoundingBox().inflate(6),
                    other -> other.kind == kind)) insect.retaliate(attacker);
        }
        return hit;
    }

    boolean heavyBite() { return kind == PIERCER || kind == MARROW; }

    @Override
    protected SoundEvent getAmbientSound() {
        if (cocoon() || random.nextInt(4)!=0) return null;
        return kind.worm() ? SoundEvents.SILVERFISH_AMBIENT :
                kind.bee() ? SoundEvents.BEE_POLLINATE : SoundEvents.BAT_LOOP;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return kind.worm() ? SoundEvents.SILVERFISH_HURT :
                kind.bee() ? SoundEvents.BEE_HURT : SoundEvents.BAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return kind.worm() ? SoundEvents.SILVERFISH_DEATH :
                kind.bee() ? SoundEvents.BEE_DEATH : SoundEvents.BAT_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * Math.max(.55f,1.25f-kind.size*.27f);
    }

    void retaliate(LivingEntity attacker) {
        if (canAttack(attacker) && level().getDifficulty() != Difficulty.PEACEFUL) {
            if (attacker == getTarget()) return;
            charge = null;
            setTarget(attacker);
            anger = 160;
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        var level = (ServerLevel) level();
        if (attackDelay > 0) attackDelay--;
        if (cooldown > 0) cooldown--;
        if (kind.worm() && develop(level)) return;
        if (combat(level)) return;
        if (isInLove()) return;
        if (kind.worm()) {
            if (tickCount % 70 == 0) {
                var to = blockPosition().offset(random.nextInt(7)-3,0,random.nextInt(7)-3);
                if (WoodHabitat.substrate(kind,level.getBlockState(to.below())))
                    navigation.moveTo(to.getX()+.5,to.getY(),to.getZ()+.5,.8);
            }
            return;
        }
        if ((tickCount + getId()) % 30 == 0 || tickCount == 1) lamp = InsectLights.find(this,level);
        if (lamp != null && (!loaded(level,lamp) || InsectLights.duration(level.getBlockState(lamp)) == 0))
            lamp = null;
        if (lamp != null) {
            visit = 0;
            bloom = null;
            var obstacle = InsectLights.breach(level,this,lamp);
            if (obstacle != null) {
                steer(obstacle);
                return;
            }
            flyTo(lamp, true);
            InsectLights.touch(level,this,lamp);
            return;
        }
        if (home != null && (!loaded(level,home) || !level.getBlockState(home).is(Blocks.BEE_NEST))) {
            home = null;
            nectar = 0;
            entityData.set(POLLEN,lastFlower != null);
        }
        if (home != null && (nectar > 0 || kind == MOSS && closed(level))) {
            flyTo(home,false);
            if (distanceToSqr(Vec3.atCenterOf(home)) < 2 && InsectLights.clear(this,home,false)) {
                var hive = level.getBlockState(home);
                if (nectar > 0 && hive.is(Blocks.BEE_NEST) && hive.getValue(BeehiveBlock.HONEY_LEVEL) < 5
                        && ForgeEventFactory.getMobGriefingEvent(level,this))
                    level.setBlockAndUpdate(home,hive.cycle(BeehiveBlock.HONEY_LEVEL));
                nectar = 0;
                entityData.set(POLLEN,false);
            }
            return;
        }
        if (kind != PIERCER && forage(level)) return;
        if (tickCount >= nextFlight || destination == null) {
            nextFlight = tickCount + 35 + random.nextInt(50);
            BlockPos origin = home == null ? blockPosition() : home;
            var to = origin.offset(random.nextInt(11)-5,random.nextInt(5)-2,random.nextInt(11)-5);
            if (loaded(level,to) && level.isEmptyBlock(to)) destination = Vec3.atCenterOf(to);
        }
        if (destination != null) steer(destination);
    }

    private void flyTo(BlockPos pos, boolean light) {
        var center = Vec3.atCenterOf(pos);
        double phase = tickCount*.11 + getId()*2.4;
        double rise = .24 + Math.sin(phase)*.1;
        if (light && (kind == BELL || kind == SILK)) rise += .24;
        if (light && kind == PIERCER) rise += Math.max(0,Math.sin(phase*.5))*.45;
        if (!light && (level().getBlockState(pos).is(WoodBlocks.BELL_BLOOM.get())
                || level().getBlockState(pos).is(WoodBlocks.DARK_FRUIT.get()))) rise = -.25;
        if (InsectLights.clear(this,pos,false)) {
            Vec3 aim = center.add(.43*Math.cos(phase),rise,.43*Math.sin(phase));
            var state = level().getBlockState(pos);
            if (state.is(Blocks.BEE_NEST)) {
                aim = center.relative(state.getValue(BeehiveBlock.FACING),.92);
            } else if (!state.getCollisionShape(level(),pos).isEmpty()) {
                double y = level().isEmptyBlock(pos.above()) ? .58 : -.68;
                aim = center.add(.63*Math.cos(phase),y+.06*Math.sin(phase),.63*Math.sin(phase));
                if (!level().isEmptyBlock(pos.above()) && !level().isEmptyBlock(pos.below())) {
                    var face = Direction.getNearest(getX()-center.x,0,getZ()-center.z);
                    aim = center.relative(face,.92);
                }
            }
            if ((kind == RIPPLE || kind == MOSS) && distanceToSqr(center)>9 && level().isWaterAt(blockPosition().below()))
                aim = new Vec3(aim.x,getY(),aim.z);
            steer(aim);
        } else if (tickCount % 15 == 0 || navigation.isDone() && tickCount % 5 == 0) {
            var path = navigation.createPath(pos,0);
            if (path != null) navigation.moveTo(path,1.1);
        }
    }

    private void steer(Vec3 goal) {
        navigation.stop();
        Vec3 delta = goal.subtract(position());
        double speed = kind == PIERCER ? .32 : kind.bee() ? .22 : .19;
        Vec3 velocity = delta.scale(Math.min(.38,speed/Math.max(.01,delta.length())));
        setDeltaMovement(getDeltaMovement().scale(.42).add(velocity.scale(.58)));
        if (delta.horizontalDistanceSqr()>.015) {
            setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
            yBodyRot = getYRot();
            setYHeadRot(getYRot());
        }
    }

    private boolean closed(ServerLevel level) {
        return level.getMoonPhase() == 0 && level.getDayTime()%24000 >= 13000;
    }

    private boolean forage(ServerLevel level) {
        if (cooldown > 0) return false;
        if (bloom != null && (!loaded(level,bloom) || !food(level.getBlockState(bloom))
                || level.getBlockState(bloom).is(WoodBlocks.WATER_CUP.get()) && closed(level))) bloom = null;
        if (bloom == null && (tickCount+getId())%25 == 0) {
            var options = InsectLights.nearby(level,blockPosition(),16,this::food);
            bloom = options.stream().filter(p -> !p.equals(lastFlower))
                    .filter(p -> !level.getBlockState(p).is(WoodBlocks.WATER_CUP.get()) || !closed(level))
                    .filter(p -> InsectLights.clear(this,p,false))
                    .min(Comparator.comparingDouble(p -> blockPosition().distSqr(p)
                            - (pollen() && level.getBlockState(p).getBlock() instanceof DarkFruit ? 300 : 0)))
                    .orElse(null);
            visit = 0;
        }
        if (bloom == null) return false;
        flyTo(bloom,false);
        if (distanceToSqr(Vec3.atCenterOf(bloom)) > 1.5 || !InsectLights.clear(this,bloom,false)) {
            visit = 0;
            if (tickCount % 140 == 0) bloom = null;
            return true;
        }
        if (++visit < 24) return true;
        var state = level.getBlockState(bloom);
        if (lastFlower == null) {
            lastFlower = bloom;
            entityData.set(POLLEN,true);
        } else {
            if (ForgeEventFactory.getMobGriefingEvent(level,this)) {
                if (state.getBlock() instanceof DarkFruit) {
                    level.setBlockAndUpdate(bloom,state.setValue(DarkFruit.AGE,state.getValue(DarkFruit.AGE)+1));
                } else if (random.nextInt(5)==0) {
                    var pos = bloom.relative(Direction.Plane.HORIZONTAL.getRandomDirection(random));
                    if (level.isEmptyBlock(pos) && state.canSurvive(level,pos)) level.setBlockAndUpdate(pos,state);
                }
            }
            lastFlower = null;
            nectar = kind.bee() && home != null ? 1 : 0;
            entityData.set(POLLEN,nectar > 0);
        }
        level.sendParticles(ParticleTypes.FALLING_NECTAR,bloom.getX()+.5,bloom.getY()+.55,bloom.getZ()+.5,14,.25,.17,.25,.025);
        bloom = null;
        destination = null;
        cooldown = pollen() ? 12 : 60;
        return true;
    }

    private boolean food(BlockState state) {
        if (!kind.accepts(state.getBlock())) return false;
        return !(state.getBlock() instanceof DarkFruit) || lastFlower != null && state.getValue(DarkFruit.AGE)<DarkFruit.RIPE;
    }

    private boolean combat(ServerLevel level) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || cocoon()) return false;
        if (kind.hostile() && tickCount%10==0 && getTarget()==null && attackDelay==0) {
            int range = kind==MUD ? 4 : kind==SAW ? 11 : 15;
            var victim = level.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(range),
                    e -> !(e instanceof WoodInsect) && (e instanceof Player || e instanceof net.minecraft.world.entity.animal.Animal)
                            && canAttack(e) && hasLineOfSight(e) && (kind!=MUD || e.isInWater())
                            && (kind!=SAW || distanceToSqr(e)<25 || e.getDeltaMovement().horizontalDistanceSqr()>.001 || e.walkDist>e.walkDistO)
                            && (kind!=PIERCER || e.getHealth()<e.getMaxHealth() || distanceToSqr(e)<100))
                    .stream().min(Comparator.comparingDouble(e -> distanceToSqr(e)
                            - (e.getHealth()<e.getMaxHealth()?120:0))).orElse(null);
            if (victim!=null) retaliate(victim);
        }
        var target = getTarget();
        if (target == null) return false;
        if (--anger<=0 || !target.isAlive() || !canAttack(target) || distanceToSqr(target)>225
                || (kind==MUD && !target.isInWater())) {
            setTarget(null);
            return false;
        }
        if (kind.worm()) {
            if (kind==SAW && anger>143) {
                if (anger==159) playSound(SoundEvents.RAVAGER_ROAR,1,.65f);
                navigation.stop();
                level.sendParticles(ParticleTypes.POOF,getX(),getY(),getZ(),1,.2,0,.2,0);
                return true;
            }
            if (tickCount%8==0) navigation.moveTo(target,kind==SAW ? 1.85 : 1.45);
        } else if (kind == PIERCER) {
            navigation.stop();
            if (anger>145) {
                if (anger==159) playSound(SoundEvents.PHANTOM_SWOOP,1,.75f);
                getLookControl().setLookAt(target,45,45);
                setDeltaMovement(0,.035,0);
                return true;
            }
            if (charge==null) charge=target.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter()).normalize().scale(.65);
            if (anger<120 || horizontalCollision) {
                setTarget(null);
                attackDelay=25;
                return false;
            }
            setYRot((float)Math.toDegrees(Math.atan2(-charge.x,charge.z)));
            yBodyRot=getYRot();
            setDeltaMovement(charge);
        } else {
            steer(target.getEyePosition().add(0,-.3,0));
        }
        if (distanceToSqr(target) < (kind==SAW ? 4 : 2.3) && attackDelay==0 && hasLineOfSight(target)) {
            playSound(kind.bee() ? SoundEvents.BEE_STING : kind.worm() ? SoundEvents.FOX_BITE : SoundEvents.PHANTOM_BITE,
                    .85f,getVoicePitch());
            if (kind.damage==0 && large()) doHurtTarget(target);
            if (kind==SPOTTED) target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,45));
            else if (kind==SILK) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,70,1));
            else if (kind==RIPPLE) target.knockback(.38,getX()-target.getX(),getZ()-target.getZ());
            else {
                // mobAttack already scales incoming damage in Player.hurt.
                if (doHurtTarget(target) && (kind==SAW || kind==PIERCER))
                    target.knockback(kind==SAW ? .9 : .55,getX()-target.getX(),getZ()-target.getZ());
                if (kind==MUD) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,50));
            }
            attackDelay = kind.hostile() ? 36 : 55;
            setTarget(null);
        }
        return true;
    }

    private boolean develop(ServerLevel level) {
        if (!cocoon()) {
            if (getTarget()!=null || !WoodHabitat.substrate(kind,level.getBlockState(blockPosition().below()))) return false;
            if (++development < (kind==SAW ? 24000 : 12000)) return false;
            entityData.set(PUPA,true);
            development=0;
            navigation.stop();
        }
        if (++development >= 2400 && tickCount%20==0) {
            var adult = kind.adult().type.get().create(level);
            if (adult == null) return true;
            adult.setLarge(large());
            var pos = blockPosition();
            for (int i=0;i<4 && !level.isEmptyBlock(pos);i++) pos = pos.above();
            adult.moveTo(pos.getX()+.5,pos.getY()+.2,pos.getZ()+.5,getYRot(),0);
            if (!level.noCollision(adult) || !level.isEmptyBlock(pos)) return true;
            if (hasCustomName()) adult.setCustomName(getCustomName());
            if (isPersistenceRequired()) adult.setPersistenceRequired();
            if (level.addFreshEntity(adult)) {
                level.sendParticles(ParticleTypes.POOF,getX(),getY()+.2,getZ(),8,.2,.2,.2,.02);
                playSound(SoundEvents.BEE_POLLINATE,.6f,1.4f);
                discard();
            }
        }
        return true;
    }
}
