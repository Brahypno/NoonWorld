package org.brahypno.noonworld.dream;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.brahypno.noonworld.DreamWay;
import org.brahypno.noonworld.Noonworld;

import static org.brahypno.noonworld.dream.LetterDelivery.finishNight;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class LetterTests {
    @GameTest(template = "empty")
    public static void delivery(GameTestHelper h) {
        var progress = new CompoundTag();
        h.assertTrue(!finishNight(progress, 20), "first miss");
        h.assertTrue(!finishNight(progress, 50), "second miss");
        h.assertTrue(finishNight(progress, 99), "third night guarantee");
        h.assertTrue(!finishNight(progress.copy(), 0), "no duplicate after reload");
        h.assertTrue(finishNight(new CompoundTag(), 19), "first night");
        var other = new CompoundTag();
        h.assertTrue(!finishNight(other, 90) && finishNight(other, 49), "second night");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyFinishedNights(GameTestHelper h) {
        h.assertTrue(LetterDelivery.skippedNight(14000, 24000), "normal skip");
        h.assertTrue(LetterDelivery.skippedNight(46000, 48000), "later night");
        h.assertTrue(!LetterDelivery.skippedNight(6000, 24000), "daytime storm");
        h.assertTrue(!LetterDelivery.skippedNight(14000, 14000), "no time change");
        h.assertTrue(!LetterDelivery.skippedNight(14000, 15000), "still night");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void heldGuides(GameTestHelper h) {
        var empty = ItemStack.EMPTY;
        h.assertTrue(!LetterDelivery.holdsGuide(empty, empty), "empty hands");
        h.assertTrue(!LetterDelivery.holdsGuide(new ItemStack(Items.SNOWBALL), empty), "winter alone");
        for (var item : java.util.List.of(Items.TORCH, Items.FEATHER, Items.OAK_DOOR)) {
            var held = new ItemStack(item);
            h.assertTrue(LetterDelivery.holdsGuide(held, empty), "main hand " + item);
            h.assertTrue(LetterDelivery.holdsGuide(empty, held), "offhand " + item);
            h.assertTrue(held.getCount() == 1, "no consumption");
        }
        var dark = new ItemStack(Items.TORCH);
        dark.getOrCreateTagElement("noonworld:aspects").putInt("lantern", 0);
        h.assertTrue(!LetterDelivery.holdsGuide(dark, empty), "use actual aspects");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void learning(GameTestHelper h) {
        var player = h.makeMockPlayer();
        LetterDelivery.learnFromHands(player);
        h.assertTrue(!DreamWay.WOOD.knownBy(player), "empty hands keep the Wood locked");
        var feather = new ItemStack(Items.FEATHER);
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, feather);
        LetterDelivery.learnFromHands(player);
        h.assertTrue(DreamWay.WOOD.knownBy(player) && feather.getCount() == 1, "learn without consuming");
        var other = h.makeMockPlayer();
        h.assertTrue(!DreamWay.WOOD.knownBy(other), "personal discovery");
        other.getPersistentData().merge(player.getPersistentData().copy());
        h.assertTrue(DreamWay.WOOD.knownBy(other), "discovery survives restore");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void ink(GameTestHelper h) {
        var paper = DreamLetter.write("M");
        h.assertTrue(DreamLetter.phase(11499).equals("day"), "blank");
        h.assertTrue(DreamLetter.phase(11500).equals("dusk"), "bleed");
        h.assertTrue(DreamLetter.phase(12500).equals("night"), "readable");
        h.assertTrue(DreamLetter.phase(23000).equals("day"), "dawn");
        h.assertTrue(DreamLetter.phase(37000).equals("night"), "next night");
        h.assertTrue("M".equals(paper.getTag().getString("author")), "signed by original recipient");
        h.succeed();
    }
}
