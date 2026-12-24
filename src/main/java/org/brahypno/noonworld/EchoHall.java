package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import static org.brahypno.noonworld.WoodBlocks.*;

/** Coordinates are relative to the lowest walkable point of the central basin. */
record EchoHall(WorldGenLevel world,BlockPos center,RandomSource random,BoundingBox clip,
                int north,int south) {
    static final int REACH=22;

    private void put(int x,int y,int z,BlockState state) {
        var pos=center.offset(x,y,z);
        if (clip.isInside(pos)) world.setBlock(pos,state,2);
    }

    void generate() {
        // The Wood terrain has no cave carvers. Shape the two root hills and their shared
        // cavity together, preserving a cap of soil above the vaulted wooden ceiling.
        var bases=new BlockPos[2];
        for (int x=-16;x<=16;x++) for (int z=-18;z<=18;z++) {
            double r=x*x/240.0+z*z/306.0+.05*Math.sin(x*.8+z*.4);
            if (r>1.05) continue;
            int floor=ground(x,z);
            int top=13-(int)(r*6)+random.nextInt(2);
            int hill=top+2+Math.max(0,4-(Math.abs(Math.abs(x)-8)+Math.abs(z)/2)/2);
            if (Math.abs(x)==8 && z==0) bases[x<0?0:1]=center.offset(x,hill+1,z);
            for (int y=floor-2;y<=hill;y++) {
                if (y<floor) {
                    put(x,y,z,r>.7 || random.nextInt(4)!=0?ROOT_SOIL.get().defaultBlockState():HUMUS.get().defaultBlockState());
                } else if (y>=top || r>.94) {
                    put(x,y,z,y<top+2 && (r>.82 || random.nextInt(4)!=0)?ARCHROOT.log():ROOT_SOIL.get().defaultBlockState());
                } else put(x,y,z,Blocks.AIR.defaultBlockState());
            }
            if (r<.84 && Math.abs(x)>2 && Math.abs(z)>2 && random.nextInt(6)==0)
                put(x,floor,z,(random.nextBoolean()?ROOT_FUNGUS:VELVET_MOSS).get().defaultBlockState());
        }
        // Use the mound heights even when the adjoining chunk has not yet been decorated.
        new WoodTrees(world,random,center).hallTrees(bases,clip);
        for (int i=-1;i<=1;i++) bridge(i);
        sides();
        for (int s:new int[]{-1,1}) entrance(s);
        // An open central junction connects both rising conduits. The transverse root
        // ends beneath the guard, so a distant strike can reach it without line of sight.
        for (int x=-9;x<=10;x++) {
            put(x,-1,0,ECHO_ROOT.get().defaultBlockState());
            for (int y=0;y<3;y++) put(x,y,0,Blocks.AIR.defaultBlockState());
        }
        for (int z=-8;z<=8;z++) {
            put(0,-1,z,ECHO_ROOT.get().defaultBlockState());
            for (int y=0;y<3;y++) put(0,y,z,Blocks.AIR.defaultBlockState());
        }
        for (int s:new int[]{-1,1}) {
            for (int x=5;x<=11;x++) {
                int z=s*(3+(x-5)/3);
                put(s*x,ground(x,z)-1,z,MARROW_ROOT.get().defaultBlockState());
                put(s*x,ground(x,z),z,Blocks.AIR.defaultBlockState());
                var cup=center.offset(s*x,ground(x,z),z+s);
                if (x%3==0 && clip.isInside(cup)) WoodLandscape.plant(world,cup,MARROW_CUP.get());
            }
            for (int z=3;z<=5;z++) for (int y=0;y<=5;y++) {
                put(12*s,y,z*s,ARCHROOT.log());
                if (z==4 && y<=2) put(11*s,y,z*s,MARROW_ROOT.get().defaultBlockState());
            }
            for (int x=7;x<=9;x++) {
                put(-s*x,0,s*5,ARCHROOT.log());
                put(-s*x,1,s*5,Blocks.AIR.defaultBlockState());
            }
        }
        residents();
    }

    private static int ground(int x,int z) {
        return Math.max(0,(Math.abs(x)+Math.abs(z)-9)/4);
    }

    private static int bridgeZ(int x,int i) {
        return i*8+(int)Math.round(1.35*Math.sin(x*.29+i));
    }

    private static int bridgeY(int x,int i) {
        return 4+(int)Math.round((1-x*x/196.0)*(i==0?4:2));
    }

    // Walkable hollow arches. Their floors rise by at most one block per step.
    private void bridge(int i) {
        for (int x=-14;x<=14;x++) {
            int z=bridgeZ(x,i),y=bridgeY(x,i);
            for (int dz=-2;dz<=2;dz++) for (int dy=-1;dy<=3;dy++) {
                boolean rim=Math.abs(dz)==2;
                if (rim && (dy==-1 || dy==3)) continue;
                boolean window=rim && Math.abs(x)<9 && (x+i*3+12)%7<3 && dy>=1;
                boolean hollow=dy>=0 && dy<3 && !rim;
                var state=ARCHROOT.log();
                if (hollow || window) state=Blocks.AIR.defaultBlockState();
                else if (dy==-1 && dz==0) state=ECHO_ROOT.get().defaultBlockState();
                put(x,y+dy,z+dz,state);
            }
            if (Math.abs(x)<=10 && x%5==0) put(x,y-2,z,BEARD_FUNGUS.get().defaultBlockState());
            if (Math.abs(x)==7 && i!=0) {
                put(x,y-2,z-i,BINDING_VINE.get().defaultBlockState());
                put(x,y-3,z-i,BINDING_VINE.get().defaultBlockState());
            }
        }
        for (int x=-13;x<=14;x++) {
            int z=bridgeZ(x,i), prev=bridgeZ(x-1,i);
            int y=bridgeY(x,i)-1, old=bridgeY(x-1,i)-1;
            if (y>=old) put(x,old,prev,ECHO_ROOT.get().defaultBlockState());
            if (y<old) put(x-1,y,z,ECHO_ROOT.get().defaultBlockState());
            if (y!=old && z!=prev) put(y>old?x:x-1,Math.min(y,old),y>old?z:prev,ECHO_ROOT.get().defaultBlockState());
        }
    }

    private void sides() {
        for (int s:new int[]{-1,1}) {
            for (int z=-10;z<=10;z++) {
                int x=s*13;
                for (int dx=-1;dx<=1;dx++) {
                    put(x+dx,3,z,dx==0?ECHO_ROOT.get().defaultBlockState():ARCHROOT.log());
                    for (int y=4;y<=6;y++) put(x+dx,y,z,Blocks.AIR.defaultBlockState());
                }
            }
            for (int a=0;a<=4;a++) {
                int x=s*(8+a);
                put(x,a-1,-3,ARCHROOT.log());
                for (int dy=0;dy<3;dy++) put(x,a+dy,-3,Blocks.AIR.defaultBlockState());
            }
        }
    }

    private void entrance(int s) {
        int rise=s<0?north:south;
        int last=0;
        for (int d=9;d<=REACH;d++) {
            int y=Math.round((d-8)*rise/14f);
            for (int x=-2;x<=2;x++) {
                for (int dy=-3;dy<0;dy++) put(x,y+dy,s*d,ROOT_SOIL.get().defaultBlockState());
                for (int dy=0;dy<(d>=17?10:5);dy++)
                    put(x,y+dy,s*d,Math.abs(x)==2 && dy<4?ARCHROOT.log():Blocks.AIR.defaultBlockState());
                if (d<17) put(x,y+4,s*d,ARCHROOT.log());
            }
            for (int h=last-1;h<y;h++) put(0,h,s*d,ECHO_ROOT.get().defaultBlockState());
            last=y;
        }
    }

    private void residents() {
        if (world.getDifficulty()==Difficulty.PEACEFUL || !world.getLevel().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        var level=world.getLevel();
        var husk=clip.isInside(center.offset(9,0,0))?HuskKind.BUTTRESS.type.get().create(level):null;
        if (husk!=null) {
            husk.moveTo(center.getX()+9.5,center.getY(),center.getZ()+.5,90,0);
            husk.setPersistenceRequired();
            world.addFreshEntity(husk);
        }
        for (int x=7;x<=8;x++) {
            if (!clip.isInside(center.offset(-x,1,5))) continue;
            var worm=WoodSpecies.PITH.type.get().create(level);
            if (worm!=null) {
                worm.moveTo(center.getX()-x+.5,center.getY()+1,center.getZ()+5.5,0,0);
                world.addFreshEntity(worm);
            }
        }
    }
}
