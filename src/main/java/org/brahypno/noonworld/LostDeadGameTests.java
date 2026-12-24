package org.brahypno.noonworld;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class LostDeadGameTests {
    private LostDeadGameTests() {}

    @GameTest(template="empty")
    public static void lostDeadProfile(GameTestHelper h) {
        var m=LostDead.TYPE.get().create(h.getLevel());
        h.assertTrue(m.getMobType()==MobType.UNDEAD && m.getMaxHealth()==26 &&
                m.getAttributeValue(Attributes.ATTACK_DAMAGE)==7,"Lost dead attributes");
        var traits=Map.of(Aspect.WINTER,2,Aspect.EDGE,1,Aspect.MOON,3,Aspect.ROSE,2);
        h.assertTrue(Aspects.species(m.getType()).equals(traits) && Aspects.defaults(m).equals(traits),
                "Lost dead aspects "+Aspects.defaults(m));
        var bark=WoodBlocks.INSCRIBED_BARK.get();
        var stack=new ItemStack(bark);
        h.assertTrue(bark.defaultBlockState().is(BlockTags.LOGS) && stack.is(ItemTags.LOGS),"Inscribed log tags");
        h.assertTrue(Aspects.provided(stack).equals(Map.of(Aspect.EDGE,1,Aspect.NECTAR,1)),
                "Inscribed log traits "+Aspects.provided(stack));
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=90)
    public static void walkToNextPoint(GameTestHelper h) {
        var l=h.getLevel();
        var center=h.absolutePos(new BlockPos(2,4,2));
        var path=List.of(center.west(),center,center.east());
        for (var p:path) l.setBlockAndUpdate(p.below(),WoodBlocks.ROOT_SOIL.get().defaultBlockState());
        var m=LostDead.TYPE.get().create(l);
        m.setPos(Vec3.atBottomCenterOf(path.get(0)));
        m.patrol(path,0);
        l.addFreshEntity(m);
        h.succeedWhen(()->{
            h.assertTrue(m.getX()>center.getX()+.8,"Reach the far end along adjacent waypoints");
            m.discard();
        });
    }

    @GameTest(template="empty")
    public static void monsterSpawning(GameTestHelper h) {
        var type=LostDead.TYPE.get();
        h.assertTrue(type.getCategory()==net.minecraft.world.entity.MobCategory.MONSTER,
                "Lost dead use the shared monster cap");
        h.assertTrue(net.minecraft.world.entity.SpawnPlacements.getPlacementType(type)
                ==net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,"Natural ground placement");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void narrowTrail(GameTestHelper h) {
        var l=h.getLevel();
        var center=h.absolutePos(new BlockPos(2,4,2));
        for (int i=-1;i<=1;i++) l.setBlockAndUpdate(center.below().east(i),WoodBlocks.ROOT_SOIL.get().defaultBlockState());
        var route=DeadTrail.trace(l,center,Direction.EAST);
        h.assertTrue(route.equals(List.of(center.west(),center,center.east())),"Avoid drop "+route);
        l.setBlockAndUpdate(center.east(),Blocks.STONE.defaultBlockState());
        h.assertTrue(!DeadTrail.clear(l,center.east()),"Reject obstructed steps");
        var m=LostDead.TYPE.get().create(l);
        m.setPos(Vec3.atBottomCenterOf(center));
        m.patrol(route,1);
        var save=new CompoundTag();
        m.addAdditionalSaveData(save);
        var restored=LostDead.TYPE.get().create(l);
        restored.readAdditionalSaveData(save);
        var check=new CompoundTag();
        restored.addAdditionalSaveData(check);
        h.assertTrue(java.util.Arrays.equals(save.getLongArray("Trail"),check.getLongArray("Trail"))
                && check.getInt("Waypoint")==1,"Remember original route");
        h.succeed();
    }
}
