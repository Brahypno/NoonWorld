package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
public final class HollowGameTests {
    private HollowGameTests() {}

    @GameTest(template="empty")
    public static void brushAndRub(GameTestHelper h) {
        var l=h.getLevel();
        var p=h.makeMockSurvivalPlayer();
        var brush=new ItemStack(Items.BRUSH);
        var paper=new ItemStack(Items.PAPER,3);
        p.setItemInHand(InteractionHand.MAIN_HAND,brush);
        p.setItemInHand(InteractionHand.OFF_HAND,paper);
        var pos=h.absolutePos(new BlockPos(1,1,1));
        var state=LOOSE_BARK.get().defaultBlockState().setValue(LooseBark.FACING,Direction.WEST);
        l.setBlockAndUpdate(pos,state);
        LooseBark.rub(l,pos,p,InteractionHand.OFF_HAND);
        LooseBark.brush(l,pos,Direction.EAST,p,InteractionHand.MAIN_HAND);
        h.assertTrue(l.getBlockState(pos)==state && paper.getCount()==3,"Back and unbrushed face");
        for (int i=0;i<4;i++) LooseBark.brush(l,pos,Direction.WEST,p,InteractionHand.MAIN_HAND);
        h.assertTrue(brush.getDamageValue()==1 && l.getBlockState(pos).getValue(LooseBark.STAGE)==LooseBark.OPEN,
                "Reveal once");
        LooseBark.rub(l,pos,p,InteractionHand.OFF_HAND);
        LooseBark.rub(l,pos,p,InteractionHand.OFF_HAND);
        h.assertTrue(paper.getCount()==2 && p.getInventory().countItem(RUBBING.get())==1,"Take one rubbing only");
        h.assertTrue(l.getBlockState(pos)==state.setValue(LooseBark.STAGE,LooseBark.SPENT),"Keep inscription");
        var other=h.makeMockSurvivalPlayer();
        other.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.PAPER));
        LooseBark.rub(l,pos,other,InteractionHand.MAIN_HAND);
        h.assertTrue(other.getMainHandItem().is(Items.PAPER),"Do not reroll for another player");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void routeOrientation(GameTestHelper h) {
        for (var dir:Direction.Plane.HORIZONTAL) {
            var site=new InscribedHollow(new BlockPos(4,70,6),dir);
            var mark=site.at(0,1,-2);
            var state=LOOSE_BARK.get().defaultBlockState().setValue(LooseBark.FACING,dir);
            h.assertTrue(site.equals(InscribedHollow.fromMark(mark,state)),"Rotate marker and trail together");
            h.assertTrue(mark.relative(dir,6).below().equals(site.at(0,0,4)),"Track across entrance");
        }
        h.succeed();
    }
}
