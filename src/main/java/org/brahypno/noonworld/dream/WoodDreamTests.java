package org.brahypno.noonworld.dream;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.brahypno.noonworld.Aspect;
import org.brahypno.noonworld.Noonworld;

import static org.brahypno.noonworld.dream.WoodDream.Outcome.*;
import static org.brahypno.noonworld.dream.WoodDream.finishNight;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class WoodDreamTests {
    @GameTest(template = "empty")
    public static void discovery(GameTestHelper h) {
        ItemStack empty = ItemStack.EMPTY;
        for (var item : new net.minecraft.world.item.Item[]{Items.TORCH, Items.FEATHER, Items.OAK_DOOR}) {
            var progress = new CompoundTag();
            ItemStack held = new ItemStack(item);
            h.assertTrue(finishNight(progress, held, empty, 20) == NOTHING, "first miss");
            h.assertTrue(finishNight(progress, held, empty, 50) == NOTHING, "second miss");
            h.assertTrue(finishNight(progress, held, empty, 99) == LETTER, "third night guarantee");
            h.assertTrue(finishNight(progress, empty, empty, 0) == NOTHING, "no replacement or empty-hand unlock");
            h.assertTrue(finishNight(progress, empty, held, 0) == LEARNED, "offhand without paper");
            h.assertTrue(finishNight(progress.copy(), held, empty, 0) == NOTHING, "permanent progress");
            h.assertTrue(held.getCount() == 1, "no consumption");
        }
        var other = new CompoundTag();
        h.assertTrue(finishNight(other, empty, empty, 19) == LETTER, "first night");
        h.assertTrue(finishNight(other, new ItemStack(Items.TORCH), empty, 0) == LEARNED, "main hand");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyFinishedNights(GameTestHelper h) {
        h.assertTrue(WoodDream.skippedNight(14000, 24000), "normal skip");
        h.assertTrue(WoodDream.skippedNight(46000, 48000), "later night");
        h.assertTrue(!WoodDream.skippedNight(6000, 24000), "daytime storm");
        h.assertTrue(!WoodDream.skippedNight(14000, 14000), "no time change");
        h.assertTrue(!WoodDream.skippedNight(14000, 15000), "still night");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void ink(GameTestHelper h) {
        var paper = DreamLetter.write("M", Aspect.MOTH);
        h.assertTrue(DreamLetter.phase(paper, 11499).equals("day"), "blank");
        h.assertTrue(DreamLetter.phase(paper, 11500).equals("dusk"), "bleed");
        h.assertTrue(DreamLetter.phase(paper, 12500).equals("night"), "readable");
        h.assertTrue(DreamLetter.phase(paper, 23000).equals("day"), "dawn");
        h.assertTrue(DreamLetter.phase(paper, 37000).equals("night"), "next night");
        paper.getOrCreateTag().putBoolean("remembered", true);
        h.assertTrue(DreamLetter.phase(paper, 24000).equals("memory"), "permanent");
        h.succeed();
    }
}
