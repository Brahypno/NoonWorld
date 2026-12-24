package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static org.brahypno.noonworld.WoodBlocks.*;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class EchoHallGameTests {
    private EchoHallGameTests() {}

    @GameTest(template="empty")
    public static void hallRegistration(GameTestHelper h) {
        var access=h.getLevel().registryAccess();
        var hall=access.registryOrThrow(Registries.STRUCTURE).getOrThrow(EchoHallStructure.KEY);
        h.assertTrue(hall instanceof EchoHallStructure && hall.biomes().size()==1
                && hall.biomes().get(0).is(InterwovenWood.ROOTS),"Rootwood structure");
        var set=access.registryOrThrow(Registries.STRUCTURE_SET).get(EchoHallStructure.KEY.location());
        h.assertTrue(set!=null && set.structures().size()==1 && set.structures().get(0).structure().value()==hall,
                "Echo hall placement");
        var chunk=new ChunkPos(-7,3);
        var target=set.placement().getLocatePos(chunk);
        h.assertTrue(target.getX()==chunk.getMiddleBlockX() && target.getZ()==chunk.getMiddleBlockZ(),
                "Locate the hall center");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void scrapeOnce(GameTestHelper h) {
        var l=h.getLevel();
        var p=h.makeMockSurvivalPlayer();
        var pos=h.absolutePos(new BlockPos(1,1,1));
        l.setBlockAndUpdate(pos,MARROW_ROOT.get().defaultBlockState());
        var axe=new ItemStack(Items.IRON_AXE);
        p.setItemInHand(InteractionHand.MAIN_HAND,axe);
        EchoRoot.scrape(l,pos,p,InteractionHand.OFF_HAND);
        h.assertTrue(l.getBlockState(pos).is(MARROW_ROOT.get()),"Empty hand left the root intact");
        EchoRoot.scrape(l,pos,p,InteractionHand.MAIN_HAND);
        int count=p.getInventory().countItem(ROOT_MARROW.get());
        h.assertTrue(count>=1 && count<=2 && l.getBlockState(pos).is(SCRAPED_ROOT.get()),"Root marrow loot");
        EchoRoot.scrape(l,pos,p,InteractionHand.MAIN_HAND);
        h.assertTrue(p.getInventory().countItem(ROOT_MARROW.get())==count && axe.getDamageValue()==1,"Spent root");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void brokenConduit(GameTestHelper h) {
        var l=h.getLevel();
        var pos=h.absolutePos(new BlockPos(1,1,1));
        var root=ECHO_ROOT.get().defaultBlockState();
        for (int x=0;x<5;x++) l.setBlockAndUpdate(pos.east(x),root);
        EchoRoot.sound(l,pos,h.makeMockSurvivalPlayer(),true);
        h.assertTrue(!EchoRoot.ringing(l,pos.east(2)),"Sound must travel over time");
        l.removeBlock(pos.east(3),false);
        h.runAfterDelay(10,()->{
            h.assertTrue(EchoRoot.ringing(l,pos.east(2)),"Connected segment");
            h.assertTrue(!EchoRoot.ringing(l,pos.east(4)),"Sound crossed a gap");
            h.succeed();
        });
    }
}
