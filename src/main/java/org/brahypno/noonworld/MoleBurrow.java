package org.brahypno.noonworld;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

// A dry nest between two sloping entrances. The wet outlet is lower than the nest.
final class MoleBurrow {
    final BlockPos start;
    final Direction facing;
    final List<BlockPos> path = new ArrayList<>();
    final BlockPos nest, exit;
    int dug, rest, blocked;
    boolean leaving;

    MoleBurrow(BlockPos start, Direction facing, boolean wet) {
        this.start=start;
        this.facing=facing;
        int depth=wet?1:2;
        for (int i=1;i<=6;i++) {
            var column=start.relative(facing,i);
            int floor=wet ? (i<5?1:2) : (i==1 || i==6?1:2);
            if (i==2 && !wet || i==5 && wet) path.add(column.below());
            path.add(column.below(floor));
            if (i==5 && !wet) path.add(column.below());
        }
        nest=start.relative(facing,3).below(depth);
        exit=path.get(path.size()-1);
    }

    static MoleBurrow plan(ServerLevel l,BlockPos pos,boolean wet) {
        for (var dir:Direction.Plane.HORIZONTAL) {
            var b=new MoleBurrow(pos,dir,wet);
            if (!WoodInsect.loaded(l,b.exit) || !WoodInsect.loaded(l,b.exit.relative(dir))) continue;
            if (wet && (!l.isWaterAt(b.exit.relative(dir)) || l.isWaterAt(b.exit.above()))) continue;
            if (!wet && !l.getBlockState(b.exit.above()).getCollisionShape(l,b.exit.above()).isEmpty()) continue;
            if (b.path.stream().anyMatch(p->!WoodBlocks.soil(l.getBlockState(p)))) continue;
            if (!WoodBlocks.soil(l.getBlockState(b.nest.below()))) continue;
            if (!wet && !WoodBlocks.soil(l.getBlockState(b.nest.above()))) continue;
            if (wet && !l.isEmptyBlock(b.nest.above()) && !l.getBlockState(b.nest.above()).isSolidRender(l,b.nest.above())) continue;
            if (!l.getBlockState(b.path.get(0).above()).getCollisionShape(l,b.path.get(0).above()).isEmpty()) continue;
            return b;
        }
        return null;
    }

    void save(CompoundTag t) {
        t.putLong("Mouth",start.asLong());
        t.putInt("TunnelDirection",facing.get2DDataValue());
        t.putInt("Excavated",dug);
        t.putInt("Rest",rest);
        t.putBoolean("Leaving",leaving);
    }

    static MoleBurrow read(CompoundTag t,boolean wet) {
        if (!t.contains("Mouth")) return null;
        var b=new MoleBurrow(BlockPos.of(t.getLong("Mouth")),Direction.from2DDataValue(t.getInt("TunnelDirection")),wet);
        b.dug=Math.max(0,Math.min(t.getInt("Excavated"),b.path.size()));
        b.rest=t.getInt("Rest");
        b.leaving=t.getBoolean("Leaving");
        return b;
    }

    boolean complete() { return dug==path.size(); }

    // Follow the stepped floor. Ordinary ground navigation can reject a one-block tunnel.
    private void follow(WoodBeast m,BlockPos target) {
        if (m.kind==BeastKind.STAR_NOSED_MOLE && target.equals(nest)) {
            var offset=m.position().subtract(Vec3.atCenterOf(exit));
            if (offset.x*facing.getStepX()+offset.z*facing.getStepZ()>-.8)
                target=exit.relative(facing.getOpposite());
        }
        if (m.distanceToSqr(Vec3.atBottomCenterOf(target))>100 || !path.contains(m.blockPosition())
                && !m.blockPosition().equals(start) && !m.blockPosition().equals(exit.relative(facing))) {
            m.walk(target,1);
            return;
        }
        m.getNavigation().stop();
        var d=Vec3.atBottomCenterOf(target).subtract(m.position());
        var flat=d.multiply(1,0,1);
        if (flat.lengthSqr()>.002) {
            m.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
            m.yBodyRot=m.getYRot();
        }
        double rise=m.getDeltaMovement().y;
        if (m.isInWater()) rise=Math.max(-.11,Math.min(.18,d.y*.22+.01));
        if (m.isInWater() && m.horizontalCollision && d.y>0) rise=.46;
        if ((m.onGround() || m.isInWater()) && m.horizontalCollision && d.y>=-.1) rise=.445;
        m.setDeltaMovement(flat.normalize().scale(Math.min(.145,flat.length())).add(0,rise,0));
    }

    void tick(ServerLevel l,WoodBeast m) {
        if (!WoodInsect.loaded(l,start) || !WoodInsect.loaded(l,exit)) return;
        boolean wet=m.kind==BeastKind.STAR_NOSED_MOLE;
        if (!complete()) {
            var p=path.get(dug);
            var prev=dug==0?start:path.get(dug-1);
            if (dug>=2 && path.get(dug-2).equals(prev.below())) prev=prev.below();
            if (m.distanceToSqr(Vec3.atBottomCenterOf(prev))>.26) {
                if (++blocked>150) m.abandon();
                else follow(m,prev);
                return;
            }
            m.getNavigation().stop();
            m.getLookControl().setLookAt(p.getX()+.5,p.getY()+.3,p.getZ()+.5);
            var s=l.getBlockState(p);
            if (s.isAir() || wet && l.isWaterAt(p)) { dug++; return; }
            if (!WoodBlocks.soil(s) || !ForgeEventFactory.getMobGriefingEvent(l,m)
                    || !s.canEntityDestroy(l,p,m)) { m.abandon(); return; }
            if (m.tickCount%5==0) {
                m.playSound(SoundEvents.GRAVEL_HIT,.65f,.8f);
                var dirt=new BlockParticleOption(ParticleTypes.BLOCK,s);
                l.sendParticles(dirt,m.getX(),m.getY()+.24,m.getZ(),8,.26,.12,.26,.05);
                l.sendParticles(dirt,p.getX()+.5,start.getY()+.06,p.getZ()+.5,5,.19,.05,.19,.025);
            }
            if (m.tickCount%20==0) {
                if (ForgeEventFactory.onEntityDestroyBlock(m,p,s) && l.destroyBlock(p,false,m)) {
                    if (wet && p.equals(nest) && l.isEmptyBlock(p.above()) && l.isUnobstructed(s,p.above(),
                            net.minecraft.world.phys.shapes.CollisionContext.empty()))
                        l.setBlockAndUpdate(p.above(),s);
                    dug++;
                    blocked=0;
                } else m.abandon();
            }
            return;
        }
        if (wet && m.tickCount%10==0 && l.isWaterAt(exit))
            l.sendParticles(ParticleTypes.BUBBLE,exit.getX()+.5,exit.getY()+.5,exit.getZ()+.5,4,.16,.12,.16,.04);
        if (leaving) {
            var out=wet?exit.relative(facing):exit.above().relative(facing);
            if (m.distanceToSqr(Vec3.atBottomCenterOf(out))<.8 || ++blocked>130) {
                leaving=false;
                blocked=0;
                m.roam=180;
            } else follow(m,out);
        } else if (m.distanceToSqr(Vec3.atBottomCenterOf(nest))<.45) {
            m.getNavigation().stop();
            blocked=0;
            if (++rest>=100) {
                rest=0;
                leaving=true;
            }
        } else if (++blocked>220) m.abandon();
        else follow(m,nest);
    }
}
