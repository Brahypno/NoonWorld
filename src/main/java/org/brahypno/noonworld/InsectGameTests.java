package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class InsectGameTests {
    @GameTest(template = "empty")
    public static void mixedLightWorkers(GameTestHelper helper) {
        var level = helper.getLevel();
        var p=helper.absolutePos(new BlockPos(1,1,1));
        level.setBlockAndUpdate(p.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p,Blocks.TORCH.defaultBlockState());
        for (var kind:WoodSpecies.values()) {
            var mob=kind.type.get().create(level);
            helper.assertTrue(mob!=null && kind.egg.get().isEnabled(level.enabledFeatures()),kind.id());
            if (kind.worm()) continue;
            mob.moveTo(p.getX()+.5,p.getY()+.6,p.getZ()+.5,0,0);
            helper.assertTrue(p.equals(InsectLights.find(mob,level)),kind+" missed torch");
        }
        var group=java.util.stream.Stream.of(WoodSpecies.SPOTTED,WoodSpecies.BELL,WoodSpecies.SILK,
                WoodSpecies.MARROW,WoodSpecies.MOSS).map(k->k.type.get().create(level)).toList();
        for(var insect:group) insect.moveTo(p.getX()+.5,p.getY()+.5,p.getZ()+.5,0,0);
        for(int i=0;i<60;i++){
            int tick=i;
            helper.runAfterDelay(i+1,()->{
                helper.assertTrue(level.getBlockState(p).is(Blocks.TORCH),"Contact cap failed");
                for(var insect:group) InsectLights.touch(level,insect,p);
                if(tick==59){
                    helper.assertTrue(level.isEmptyBlock(p),"Torch survived");
                    helper.succeed();
                }
            });
        }
    }

    @GameTest(template = "empty")
    public static void forestLightTypes(GameTestHelper helper) {
        for (var b:java.util.List.of(Blocks.LANTERN,Blocks.SOUL_LANTERN,Blocks.GLOWSTONE,Blocks.SEA_LANTERN,Blocks.SHROOMLIGHT)) {
            var cover=WaxCoating.cover(b.defaultBlockState());
            helper.assertTrue(cover!=null && cover.defaultBlockState().getLightEmission(helper.getLevel(),BlockPos.ZERO)==0,
                    "Coating "+b);
        }
        var camp=Blocks.CAMPFIRE.defaultBlockState();
        helper.assertTrue(InsectLights.duration(camp)==800 && InsectLights.duration(camp.setValue(CampfireBlock.LIT,false))==0,
                "Campfire state");
        var p=helper.absolutePos(new BlockPos(1,1,1));
        var level=helper.getLevel();
        level.setBlockAndUpdate(p,Blocks.GLASS.defaultBlockState());
        var bug=WoodSpecies.SPOTTED.type.get().create(level);
        bug.moveTo(p.getX()-.15,p.getY()+.25,p.getZ()+.5,0,0);
        helper.assertTrue(InsectLights.clear(bug,p.east(),true) && !InsectLights.clear(bug,p.east(),false),"Glass contact");
        level.setBlockAndUpdate(p,Blocks.STONE.defaultBlockState());
        helper.assertTrue(!InsectLights.clear(bug,p.east(),true),"Solid obstruction");
        level.setBlockAndUpdate(p,Blocks.OAK_PLANKS.defaultBlockState());
        helper.assertTrue(!InsectLights.clear(bug,p.east(),true),"Small moth saw through planks");
        var hunter=WoodSpecies.PIERCER.type.get().create(level);
        hunter.moveTo(bug.getX(),p.getY(),bug.getZ(),0,0);
        helper.assertTrue(InsectLights.clear(hunter,p.east(),true),"Hunter missed planks");
        level.setBlockAndUpdate(p.east(),Blocks.OAK_PLANKS.defaultBlockState());
        helper.assertTrue(!InsectLights.clear(hunter,p.east(2),true),"Hunter saw through double wall");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pupation(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(1,1,1));
        var level=helper.getLevel();
        level.setBlockAndUpdate(pos.below(),WoodBlocks.HUMUS.get().defaultBlockState());
        var larva=WoodSpecies.LITTER.type.get().create(level);
        var tag=new CompoundTag();
        larva.addAdditionalSaveData(tag);
        tag.putInt("Development",11999);
        larva.readAdditionalSaveData(tag);
        larva.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        level.addFreshEntity(larva);
        helper.runAfterDelay(4,()->{
            helper.assertTrue(larva.cocoon(),"Missing cocoon");
            larva.addAdditionalSaveData(tag);
            tag.putInt("Development",2399);
            larva.readAdditionalSaveData(tag);
        });
        helper.runAfterDelay(26,()->{
            var adults=level.getEntitiesOfClass(WoodInsect.class,new AABB(pos).inflate(5),e->e.kind==WoodSpecies.SPOTTED);
            helper.assertTrue(larva.isRemoved() && adults.size()==1,"Expected one moth");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 180)
    public static void interruptedLightContact(GameTestHelper helper) {
        var level=helper.getLevel();
        var pos=helper.absolutePos(new BlockPos(1,1,1));
        level.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos,Blocks.TORCH.defaultBlockState());
        var insect=WoodSpecies.RIPPLE.type.get().create(level);
        insect.moveTo(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,0,0);
        for (int i=1;i<=61;i++) {
            int tick = i;
            helper.runAfterDelay(i<=30 ? i : i+100, () -> {
                for (int worker=0;worker<4;worker++) InsectLights.touch(level,insect,pos);
                if (tick==61) {
                    helper.assertTrue(level.getBlockState(pos).is(Blocks.TORCH),"Old damage survived five seconds");
                    helper.succeed();
                }
            });
        }
    }

    @GameTest(template = "empty")
    public static void insectLifeCycles(GameTestHelper helper) {
        var adults = new java.util.HashSet<WoodSpecies>();
        for (var kind:WoodSpecies.values()) {
            if (kind.worm()) {
                helper.assertTrue(!kind.adult().bee() && !kind.adult().worm() && adults.add(kind.adult()),
                        kind + " needs a distinct adult moth");
            }
            var mob=kind.type.get().create(helper.getLevel());
            helper.assertTrue(mob.getMaxHealth()==kind.health && mob.getAttributeValue(
                    net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)==kind.damage,kind+" attributes");
            var profile=Aspects.species(kind.type.get());
            for (String key:kind.aspects) {
                var parts=key.split("/");
                var aspect=Aspect.valueOf(parts[0].toUpperCase(java.util.Locale.ROOT));
                helper.assertTrue(profile.getOrDefault(aspect,0)==(parts.length==1?1:Integer.parseInt(parts[1])),kind+" "+key);
            }
            var data=new CompoundTag();
            mob.addAdditionalSaveData(data);
            data.putInt("Development",730);
            if (kind.worm()) data.putBoolean("Pupa",true);
            else data.putLong("PollenSource",BlockPos.ZERO.asLong());
            mob.readAdditionalSaveData(data);
            var saved=new CompoundTag();
            mob.addAdditionalSaveData(saved);
            helper.assertTrue(saved.getInt("Development")==730 && (kind.worm()?mob.cocoon():mob.pollen()),
                    kind + " lost its life stage or pollen");
        }
        helper.assertTrue(adults.size()==4,"Four moth species");
        helper.succeed();
    }

    private InsectGameTests() {}
}
