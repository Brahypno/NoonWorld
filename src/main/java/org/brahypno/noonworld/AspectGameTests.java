package org.brahypno.noonworld;

import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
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
        checkTag(helper, Items.TORCH, Aspect.LANTERN);
        checkTag(helper, Items.BLAZE_ROD, Aspect.FORGE);
        checkTag(helper, Items.WOODEN_SWORD, Aspect.EDGE);
        checkTag(helper, Items.SNOWBALL, Aspect.WINTER);
        checkTag(helper, Items.APPLE, Aspect.HEART);
        checkTag(helper, Items.GLASS_BOTTLE, Aspect.GRAIL);
        checkTag(helper, Items.FEATHER, Aspect.MOTH);
        checkValues(helper, Items.ELYTRA, Map.of(Aspect.SKY, 5, Aspect.ROSE, 4));
        checkValues(helper, Items.COMPASS, Map.of(Aspect.KNOCK, 1, Aspect.ROSE, 1));
        checkTag(helper, Items.SOUL_TORCH, Aspect.MOON);
        checkValues(helper, Items.HONEY_BOTTLE, Map.of(Aspect.NECTAR, 3, Aspect.GRAIL, 1));
        checkOnly(helper, Items.SCUTE, Aspect.SCALE, 3);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void metalsAndSwords(GameTestHelper helper) {
        checkOnly(helper, Items.COPPER_INGOT, Aspect.FORGE, 1);
        checkOnly(helper, Items.IRON_INGOT, Aspect.FORGE, 2);
        checkOnly(helper, Items.NETHERITE_SCRAP, Aspect.FORGE, 6);
        checkOnly(helper, Items.NETHERITE_INGOT, Aspect.FORGE, 7);
        checkOnly(helper, Items.WOODEN_SWORD, Aspect.EDGE, 1);
        checkOnly(helper, Items.GOLDEN_SWORD, Aspect.EDGE, 1);
        checkOnly(helper, Items.STONE_SWORD, Aspect.EDGE, 2);
        checkOnly(helper, Items.IRON_SWORD, Aspect.EDGE, 3);
        checkOnly(helper, Items.DIAMOND_SWORD, Aspect.EDGE, 4);
        checkOnly(helper, Items.NETHERITE_SWORD, Aspect.EDGE, 5);
        var sword = new ItemStack(Items.NETHERITE_SWORD);
        sword.getOrCreateTagElement("noonworld:aspects").putInt("edge", 1);
        helper.assertTrue(Aspects.provided(sword).get(Aspect.EDGE) == 1, "custom edge overrides tier");
        helper.succeed();
    }

    private static void checkOnly(GameTestHelper helper, Item item, Aspect aspect, int amount) {
        checkValues(helper, item, Map.of(aspect, amount));
    }

    @GameTest(template = "empty")
    public static void multiAspectItems(GameTestHelper helper) {
        checkValues(helper, Items.GOLD_INGOT, Map.of(Aspect.FORGE, 1, Aspect.LANTERN, 1));
        checkValues(helper, Items.SOUL_TORCH, Map.of(Aspect.FORGE, 1, Aspect.LANTERN, 1, Aspect.MOON, 1));
        checkValues(helper, Items.SOUL_LANTERN, Map.of(Aspect.FORGE, 1, Aspect.LANTERN, 2, Aspect.MOON, 1));
        checkValues(helper, Items.SOUL_CAMPFIRE, Map.of(Aspect.FORGE, 2, Aspect.MOON, 1));
        checkValues(helper, Items.COMPASS, Map.of(Aspect.KNOCK, 1, Aspect.ROSE, 1));
        checkOnly(helper, Items.DANDELION, Aspect.NECTAR, 1);
        checkOnly(helper, Items.LILAC, Aspect.NECTAR, 2);
        checkOnly(helper, Items.COOKIE, Aspect.GRAIL, 1);
        checkOnly(helper, Items.BREAD, Aspect.GRAIL, 1);
        checkOnly(helper, Items.COOKED_BEEF, Aspect.GRAIL, 2);
        checkValues(helper, Items.GOLDEN_CARROT, Map.of(Aspect.GRAIL, 2, Aspect.LANTERN, 1, Aspect.NECTAR, 1));
        checkValues(helper, Items.APPLE, Map.of(Aspect.GRAIL, 1, Aspect.HEART, 1, Aspect.NECTAR, 1));
        var normal = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING);
        var strong = PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), Potions.STRONG_HEALING);
        helper.assertTrue(Aspects.provided(normal).get(Aspect.HEART) == 2, "healing");
        helper.assertTrue(Aspects.provided(strong).get(Aspect.HEART) == 3, "strong healing");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void materialProperties(GameTestHelper helper) {
        checkValues(helper, Items.BUDDING_AMETHYST, Map.of(Aspect.LANTERN, 1, Aspect.SKY, 3));
        checkValues(helper, Items.AMETHYST_BLOCK, Map.of(Aspect.LANTERN, 1, Aspect.SKY, 2));
        checkOnly(helper, Items.GLOWSTONE_DUST, Aspect.LANTERN, 1);
        checkOnly(helper, Items.GLOWSTONE, Aspect.LANTERN, 2);
        checkValues(helper, Items.SLIME_BLOCK, Map.of(Aspect.HEART, 2, Aspect.MOTH, 2, Aspect.SKY, 1));
        checkValues(helper, Items.HONEY_BLOCK, Map.of(Aspect.HEART, 1, Aspect.GRAIL, 1, Aspect.NECTAR, 3));
        checkValues(helper, Items.MAGMA_BLOCK, Map.of(Aspect.FORGE, 2, Aspect.MOTH, 1, Aspect.MOON, 1));
        checkValues(helper, Items.DRIED_KELP_BLOCK, Map.of(Aspect.GRAIL, 1, Aspect.NECTAR, 1, Aspect.FORGE, 1));
        checkOnly(helper, Items.BONE, Aspect.WINTER, 1);
        checkValues(helper, Items.BONE_BLOCK, Map.of(Aspect.NECTAR, 1, Aspect.WINTER, 1));
        checkOnly(helper, Items.COPPER_BLOCK, Aspect.FORGE, 1);
        checkValues(helper, Items.WAXED_COPPER_BLOCK, Map.of(Aspect.FORGE, 1, Aspect.HEART, 1));
        checkValues(helper, Items.EXPOSED_COPPER, Map.of(Aspect.FORGE, 1, Aspect.MOTH, 1));
        checkValues(helper, Items.WAXED_OXIDIZED_CUT_COPPER_SLAB, Map.of(Aspect.FORGE, 1, Aspect.MOTH, 1, Aspect.HEART, 1));
        checkOnly(helper, Items.SNOW_BLOCK, Aspect.WINTER, 1);
        helper.assertTrue(Aspects.species(EntityType.SNOW_GOLEM).getOrDefault(Aspect.HEART, 0) == 1, "snow golem");
        helper.assertTrue(Aspects.species(EntityType.IRON_GOLEM).getOrDefault(Aspect.HEART, 0) == 4, "iron golem");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void recipeAndSpecies(GameTestHelper helper) {
        checkOnly(helper, Items.MILK_BUCKET, Aspect.GRAIL, 1);
        checkValues(helper, Items.CAKE, Map.of(Aspect.GRAIL, 2, Aspect.NECTAR, 2, Aspect.HEART, 1));
        checkOnly(helper, Items.IRON_BLOCK, Aspect.FORGE, 2);
        checkOnly(helper, Items.NETHERITE_BLOCK, Aspect.FORGE, 7);
        checkValues(helper, Items.HAY_BLOCK, Map.of(Aspect.NECTAR, 1, Aspect.HEART, 1));
        checkOnly(helper, Items.ICE, Aspect.WINTER, 1);
        checkOnly(helper, Items.PACKED_ICE, Aspect.WINTER, 2);
        checkOnly(helper, Items.BLUE_ICE, Aspect.WINTER, 3);
        checkValues(helper, Items.DIAMOND_BLOCK, Map.of(Aspect.SCALE, 4, Aspect.LANTERN, 2));
        checkValues(helper, Items.GOLD_BLOCK, Map.of(Aspect.FORGE, 1, Aspect.LANTERN, 1));
        checkValues(helper, Items.REDSTONE_BLOCK, Map.of(Aspect.FORGE, 2, Aspect.SKY, 1));
        checkValues(helper, Items.CARROT_ON_A_STICK, Map.of(Aspect.GRAIL, 1, Aspect.ROSE, 1, Aspect.MOON, 1, Aspect.NECTAR, 1));
        checkValues(helper, Items.WARPED_FUNGUS_ON_A_STICK, Map.of(Aspect.MOTH, 1, Aspect.ROSE, 1, Aspect.MOON, 1, Aspect.NECTAR, 2));
        checkValues(helper, Items.FLINT_AND_STEEL, Map.of(Aspect.FORGE, 2, Aspect.EDGE, 1, Aspect.SCALE, 1));
        var ordinary = RecipeAspects.Process.CRAFTING;
        helper.assertTrue(RecipeAspects.quality(1, 9, 1, ordinary) == 2, "nine flowers");
        helper.assertTrue(RecipeAspects.quality(2, 8, 1, ordinary) == 3, "four quality flowers");
        helper.assertTrue(RecipeAspects.quality(4, 6, 1, ordinary) == 4, "weak ingredients");
        helper.assertTrue(RecipeAspects.quality(1, 6, 3, ordinary) == 1, "multiple outputs");
        helper.assertTrue(RecipeAspects.quality(2, 18, 1, RecipeAspects.Process.COMPRESSION) == 2, "packing");
        helper.assertTrue(RecipeAspects.quality(2, 6, 1, RecipeAspects.Process.REFINING) == 4, "refining");
        helper.assertTrue(RecipeAspects.quality(50, 450, 1, ordinary) == 50, "cap");
        helper.assertTrue(Aspects.species(EntityType.BEE).get(Aspect.NECTAR) == 3, "bee tag overlap");
        helper.assertTrue(Aspects.species(EntityType.SKELETON).get(Aspect.WINTER) == 3, "skeleton tag");
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (item == Items.AIR || !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item)
                    .getNamespace().equals("minecraft")) continue;
            helper.assertTrue(!Aspects.provided(item.getDefaultInstance()).isEmpty(), "Missing powers for " + item);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void modifiedSword(GameTestHelper helper) {
        var sword = new ItemStack(Items.STONE_SWORD);
        sword.addAttributeModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier("test", 299, AttributeModifier.Operation.ADDITION), EquipmentSlot.MAINHAND);
        helper.assertTrue(Aspects.provided(sword).get(Aspect.EDGE) == 15, "300 attack damage");
        sword.addAttributeModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier("double", 1, AttributeModifier.Operation.MULTIPLY_TOTAL), EquipmentSlot.MAINHAND);
        helper.assertTrue(Aspects.provided(sword).get(Aspect.EDGE) == 17, "600 attack damage");
        var custom = sword.getOrCreateTagElement("noonworld:aspects");
        custom.putInt("edge", 999);
        helper.assertTrue(Aspects.provided(sword).get(Aspect.EDGE) == 50, "item cap");
        custom.putInt("edge", 0);
        helper.assertTrue(!Aspects.provided(sword).containsKey(Aspect.EDGE), "zero disables dynamic value");
        helper.succeed();
    }

    private static void checkValues(GameTestHelper helper, Item item, Map<Aspect, Integer> expected) {
        var actual = Aspects.provided(new ItemStack(item));
        helper.assertTrue(actual.equals(expected), item + " gave " + actual);
    }

    @GameTest(template = "empty")
    public static void powers(GameTestHelper helper) {
        var mob = helper.spawn(EntityType.ARMOR_STAND, 1, 1, 1);
        Aspects.setInnate(mob, Aspect.EDGE, 2);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(Aspects.total(mob, Aspect.EDGE) == 5, "swords tag");
        var apples = new ItemStack(Items.APPLE, 16);
        mob.setItemSlot(EquipmentSlot.OFFHAND, apples);
        helper.assertTrue(Aspects.total(mob, Aspect.HEART) == 2, "one contribution per slot");
        var custom = apples.getOrCreateTagElement("noonworld:aspects");
        custom.putInt("heart", 0);
        custom.putInt("edge", 4);
        helper.assertTrue(Aspects.total(mob, Aspect.HEART) == 1, "zero disables tag");
        helper.assertTrue(Aspects.total(mob, Aspect.EDGE) == 9, "both hands");
        mob.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        helper.assertTrue(Aspects.total(mob, Aspect.EDGE) == 5, "unequip");
        CompoundTag saved = mob.saveWithoutId(new CompoundTag());
        Aspects.setInnate(mob, Aspect.EDGE, 0);
        mob.load(saved);
        helper.assertTrue(Aspects.innate(mob, Aspect.EDGE) == 2, "saved innate value");
        helper.succeed();
    }
}
