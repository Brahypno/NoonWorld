package org.brahypno.noonworld;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class StudyGameTests {
    @GameTest(template="empty")
    public static void memoryCord(GameTestHelper helper) {
        var player = helper.makeMockPlayer();
        var journal = new Journal(player);
        helper.assertTrue(journal.capacity()==3, "initial memory slots");
        var quiet=Journal.Memory.SILENCE;
        journal.remember(quiet,20);
        helper.assertTrue(!journal.remember(quiet,60),"duplicate");
        journal.data.putString("pin",quiet.id);
        journal.remember(Journal.Memory.DREAD,60);
        journal.remember(Journal.Memory.DREAM,60);
        journal.remember(Journal.Memory.MEAL,30);
        helper.assertTrue(journal.memories().size()==3 && journal.held(quiet),"pinned memory");
        journal.data.getCompound(quiet.id).putLong("until",journal.now());
        helper.assertTrue(!journal.held(quiet),"expired at deadline");
        journal.remember(Journal.Memory.NIGHTMARE,60);
        helper.assertTrue(!journal.data.contains("pin") && journal.memories().size()==3,"reuse expired slot");
        var base=Aspects.base(player);
        var souls=base.getCompound("souls");
        var wist=new CompoundTag();
        wist.putInt("owned",7);
        wist.putInt("spent",4);
        wist.putInt("sick",3);
        souls.put(Soul.WIST.id,wist);
        base.put("souls",souls);
        base.put("study",journal.data);
        Aspects.store(player,base);
        var saved=new Journal(player);
        helper.assertTrue(saved.capacity()==9 && saved.memories().size()==3,"persist and cap");
        helper.succeed();
    }

    @GameTest(template="empty")
    public static void deskEvidence(GameTestHelper helper) {
        helper.assertTrue(StudyMenu.winter(new ItemStack(Items.COAL),null)>=1,"coal evidence");
        helper.assertTrue(StudyMenu.winter(ItemStack.EMPTY,Soul.WIST)==2,"Wist");
        helper.assertTrue(StudyMenu.winter(ItemStack.EMPTY,Soul.HEALTH)==0,"requires evidence");
        var folio=new ItemStack(WoodBlocks.MEMOIR.get());
        helper.assertTrue(Journal.Memory.in(folio)==null,"unwritten folio");
        for (var m:Journal.Memory.values()) {
            folio.getOrCreateTag().putString("memory",m.id);
            helper.assertTrue(Journal.Memory.in(folio)==m,"folio contents");
        }
        helper.succeed();
    }
}
