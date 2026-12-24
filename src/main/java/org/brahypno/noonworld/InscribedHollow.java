package org.brahypno.noonworld;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import static org.brahypno.noonworld.WoodBlocks.*;

record InscribedHollow(BlockPos center,Direction front) {
    BlockPos at(int x,int y,int z) {
        return center.relative(front,z).relative(front.getClockWise(),x).above(y);
    }

    static InscribedHollow choose(WorldGenLevel world,BlockPos center) {
        var random=RandomSource.create(world.getSeed()^center.asLong()^0x3fc47251L);
        if (random.nextInt(6)!=0 || center.getY()<world.getLevel().getSeaLevel()) return null;
        var dir=Direction.Plane.HORIZONTAL.getRandomDirection(random);
        for (int turn=0;turn<4;turn++,dir=dir.getClockWise()) {
            var hollow=new InscribedHollow(center,dir);
            if (hollow.fits(world)) return hollow;
        }
        return null;
    }

    private boolean fits(WorldGenLevel world) {
        for (int x=-4;x<=4;x++) for (int z=-3;z<=4;z++) {
            if (Math.abs(x)>2 && z!=4) continue;
            var base=at(x,0,z);
            if (!world.getBiome(base).is(InterwovenWood.FOREST)) return false;
            var floor=InterwovenWood.floor(world,base.getX(),base.getZ());
            if (Math.abs(floor.getY()-base.getY())>1 || !soil(world.getBlockState(floor.below()))) return false;
            for (int y=0;y<(z==4?3:6);y++) {
                var state=world.getBlockState(base.above(y));
                if (!state.isAir() && !state.canBeReplaced() && !soil(state)
                        && !(state.getBlock() instanceof LeavesBlock)) return false;
                if (!state.getFluidState().isEmpty()) return false;
            }
        }
        return true;
    }

    void grow(WorldGenLevel world,WoodTrees trees) {
        trees.forest(at(-2,0,-1),false);
        trees.forest(at(2,0,0),false);
        var log=SCARWOOD.log();
        var air=Blocks.AIR.defaultBlockState();
        for (int x=-2;x<=2;x++) for (int z=-3;z<=3;z++) {
            boolean corner=Math.abs(x)==2 && Math.abs(z)==3;
            if (corner) continue;
            world.setBlock(at(x,-1,z),LEAF_MOULD.get().defaultBlockState(),2);
            for (int y=0;y<6;y++) {
                boolean side=Math.abs(x)==2 && z<=2;
                boolean back=z==-2 || z==-3 && (y<=2 || x!=1);
                boolean lip=z>=2 && (x==-1 && (y<2 || y>=3) || x==1 && (y==0 || y>=4)
                        || x==0 && y>=4 && (z==2 || y==4));
                boolean roof=y>=4 && z<=2 || y==3 && Math.abs(x)==1 && z!=-1;
                boolean toe=y==0 && Math.abs(x)==1 && z<=-1;
                world.setBlock(at(x,y,z),side || back || lip || roof || toe?log:air,2);
            }
        }
        world.setBlock(at(-1,2,1),log,2);
        world.setBlock(at(-1,1,1),PAPER_EAR.get().defaultBlockState(),2);
        world.setBlock(at(-1,2,3),SILK_VINE.get().defaultBlockState(),2);
        world.setBlock(at(1,1,3),BOUGH_MOSS.get().defaultBlockState(),2);
        world.setBlock(at(0,5,3),BOUGH_MOSS.get().defaultBlockState(),2);
        // Leave a clear passage across the mouth and a level trail outside.
        for (int x=-4;x<=4;x++) {
            world.setBlock(at(x,-1,4),ROOT_SOIL.get().defaultBlockState(),2);
            for (int y=0;y<=2;y++) world.setBlock(at(x,y,4),air,2);
        }
        world.setBlock(at(0,1,-2),LOOSE_BARK.get().defaultBlockState().setValue(LooseBark.FACING,front),2);
        for (int s:new int[]{-1,1}) {
            world.setBlock(at(s,1,-1),log,2);
            world.setBlock(at(s,0,-1),PAPER_EAR.get().defaultBlockState(),2);
            if (s>0) world.setBlock(at(s,2,1),PAPER_EAR.get().defaultBlockState(),2);
            world.setBlock(at(s,0,0),ROTTING_LITTER.get().defaultBlockState(),2);
            world.setBlock(at(2*s,-1,3),HUMUS.get().defaultBlockState(),2);
            world.setBlock(at(2*s,0,3),log,2);
            world.setBlock(at(2*s,1,3),BOUGH_MOSS.get().defaultBlockState(),2);
        }
    }

    static InscribedHollow fromMark(BlockPos mark,BlockState state) {
        var facing=state.getValue(LooseBark.FACING);
        return new InscribedHollow(mark.relative(facing,2).below(),facing);
    }

    // Give an existing natural spawn a route. Never create an extra monster outside the cap.
    static boolean assign(ServerLevel l,LostDead dead) {
        var sites=InsectLights.nearby(l,dead.blockPosition(),18,s->s.is(LOOSE_BARK.get()));
        for (var mark:sites) {
            var hollow=fromMark(mark,l.getBlockState(mark));
            var route=new ArrayList<BlockPos>();
            int nearest=0;
            for (int x=-4;x<=4;x++) {
                var pos=hollow.at(x,0,4);
                if (!DeadTrail.clear(l,pos)) break;
                if (!route.isEmpty() && dead.blockPosition().distSqr(pos)<dead.blockPosition().distSqr(route.get(nearest)))
                    nearest=route.size();
                route.add(pos);
            }
            if (route.size()!=9 || claimed(l,dead,route)) continue;
            var path=dead.getNavigation().createPath(route.get(nearest),0);
            if (path==null || !path.canReach()) continue;
            dead.approach(route,nearest);
            return true;
        }
        return false;
    }

    private static boolean claimed(ServerLevel l,LostDead dead,List<BlockPos> route) {
        var area=new net.minecraft.world.phys.AABB(route.get(4)).inflate(32);
        return !l.getEntitiesOfClass(LostDead.class,area,other->other!=dead && other.follows(route)).isEmpty();
    }
}
