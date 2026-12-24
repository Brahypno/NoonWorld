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
        level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.above(),Blocks.AIR.defaultBlockState());
        var larva=WoodSpecies.LITTER.type.get().create(level);
        larva.setLarge(true);
        larva.setPersistenceRequired();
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
            helper.assertTrue(larva.isRemoved() && adults.size()==1,"Expected one moth, found "+adults.size()
                    +", larva removed="+larva.isRemoved()+", age="+larva.tickCount+", pos="+larva.blockPosition());
            helper.assertTrue(adults.get(0).getScale()>1,"Large larva must become a large moth");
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
            helper.assertTrue(mob.getMaxHealth()==kind.health && mob.getAttributeBaseValue(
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

    @GameTest(template="empty")
    public static void woodlandWormDrops(GameTestHelper h) {
        var level=h.getLevel();
        var p=h.absolutePos(new BlockPos(1,1,1));
        var bodies=new java.util.HashSet<net.minecraft.world.item.Item>();
        for (var species:WoodSpecies.values()) {
            if (!species.worm()) continue;
            var worm=species.type.get().create(level);
            worm.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            var params=new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY,worm)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,worm.position())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DAMAGE_SOURCE,level.damageSources().generic())
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ENTITY);
            var table=level.getServer().getLootData().getLootTable(worm.getType().getDefaultLootTable());
            var items=table.getRandomItems(params);
            h.assertTrue(items.size()==1 && items.get(0).is(species.body.get()) && items.get(0).getCount()==1,
                    "Unexpected worm loot "+species);
            var expected=switch(species) {
                case LITTER -> Aspect.MOTH;
                case MUD -> Aspect.MOON;
                case PITH -> Aspect.KNOCK;
                case SAW -> Aspect.EDGE;
                default -> throw new IllegalStateException(species.id());
            };
            h.assertTrue(Aspects.provided(items.get(0)).equals(java.util.Map.of(expected,1)),species+" body aspect");
            bodies.add(species.body.get());
        }
        h.assertTrue(bodies.size()==4,"Distinct worm bodies");
        h.succeed();
    }

    private InsectGameTests() {}
}
