package org.brahypno.noonworld;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class AspectGameTests {
    private static void checkTag(GameTestHelper helper, Item item, Aspect aspect) {
        helper.assertTrue(Aspects.provided(new ItemStack(item)).getOrDefault(aspect, 0) == 1, aspect.id);
    }

    @GameTest(template = "empty")
    public static void defaultTags(GameTestHelper helper) {
        checkTag(helper, Items.TRIPWIRE_HOOK, Aspect.KNOCK);
        checkTag(helper, Items.LANTERN, Aspect.LANTERN);
        checkTag(helper, Items.BLAZE_ROD, Aspect.FORGE);
        checkTag(helper, Items.IRON_SWORD, Aspect.EDGE);
        checkTag(helper, Items.SNOWBALL, Aspect.WINTER);
        checkTag(helper, Items.APPLE, Aspect.HEART);
        checkTag(helper, Items.GLASS_BOTTLE, Aspect.GRAIL);
        checkTag(helper, Items.FEATHER, Aspect.MOTH);
        checkTag(helper, Items.ELYTRA, Aspect.SKY);
        checkTag(helper, Items.COMPASS, Aspect.ROSE);
        checkTag(helper, Items.ENDER_PEARL, Aspect.MOON);
        checkTag(helper, Items.HONEY_BOTTLE, Aspect.NECTAR);
        checkTag(helper, Items.SCUTE, Aspect.SCALE);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void powers(GameTestHelper helper) {
        var mob = helper.spawn(EntityType.ARMOR_STAND, 1, 1, 1);
        Aspects.setInnate(mob, Aspect.EDGE, 2);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(Aspects.total(mob, Aspect.EDGE) == 3, "swords tag");
        var apples = new ItemStack(Items.APPLE, 16);
        mob.setItemSlot(EquipmentSlot.OFFHAND, apples);
        helper.assertTrue(Aspects.total(mob, Aspect.HEART) == 1, "one contribution per slot");
        var custom = apples.getOrCreateTagElement("noonworld:aspects");
        custom.putInt("heart", 0);
        custom.putInt("edge", 4);
        helper.assertTrue(Aspects.total(mob, Aspect.HEART) == 0, "zero disables tag");
        helper.assertTrue(Aspects.total(mob, Aspect.EDGE) == 7, "both hands");
        mob.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        helper.assertTrue(Aspects.total(mob, Aspect.EDGE) == 3, "unequip");
        CompoundTag saved = mob.saveWithoutId(new CompoundTag());
        Aspects.setInnate(mob, Aspect.EDGE, 0);
        mob.load(saved);
        helper.assertTrue(Aspects.innate(mob, Aspect.EDGE) == 2, "saved innate value");
        helper.succeed();
    }
}
