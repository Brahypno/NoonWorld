package org.brahypno.noonworld;

import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraft.core.registries.Registries;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class AspectGameTests {
    @GameTest(template = "empty")
    public static void apotheosisThreshold(GameTestHelper helper) {
        var player = helper.makeMockPlayer();
        var key = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "enchanting_discount");
        var discount = player.getAttribute(net.minecraftforge.registries.ForgeRegistries.ATTRIBUTES.getValue(key));
        int[] raw = {0, 15, 30};
        helper.assertTrue(SoulAbilities.apotheosisRequirements(player, raw) == raw, "no discount");
        discount.setBaseValue(.2);
        int[] levels = SoulAbilities.apotheosisRequirements(player, raw);
        helper.assertTrue(levels[0] == 0 && levels[1] == 12 && levels[2] == 24, "discounted thresholds");
        discount.setBaseValue(.8);
        helper.assertTrue(SoulAbilities.apotheosisRequirements(player, raw)[2] == 15,
                "305 XP costs more than level 14 can pay");
        helper.assertTrue(SoulAbilities.requirements(player, raw)[2] == 6 && raw[2] == 30,
                "vanilla levels and original enchanting power stay independent");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void soulModifiers(GameTestHelper helper) {
        var spent = new Soul.State(2, 2, 0, 0);
        var sick = new Soul.State(2, 0, 1, 0);
        helper.assertTrue(SoulEffect.HEALTH.amount(spent) == 20, "exhaustion keeps extra capacity");
        helper.assertTrue(SoulEffect.HEALTH.amount(sick) == 12, "each malady costs eight health");
        for (var effect : SoulEffect.values()) {
            if (effect == SoulEffect.HEALTH) continue;
            helper.assertTrue(effect.amount(spent) == 0, effect + " disabled when spent");
            helper.assertTrue(effect.amount(sick) == effect.amount(new Soul.State(1, 0, 0, 0)),
                    effect + " counts active copies only");
        }
        var many = new Soul.State(64, 0, 0, 0);
        helper.assertTrue(SoulEffect.RESILIENCE.amount(many) == 6, "flat damage reduction cap");
        helper.assertTrue(SoulEffect.SPEED.amount(many) == 2, "attack speed cap");
        helper.assertTrue(SoulEffect.DRAIN.amount(many) == .6, "life steal cap");
        helper.assertTrue(SoulEffect.RETENTION.amount(many) == 1, "retention cap");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wistExperience(GameTestHelper helper) {
        var player = helper.makeMockPlayer();
        for (int level : new int[]{0, 16, 17, 30, 31, 32, 45}) {
            player.experienceLevel = level;
            player.experienceProgress = 0;
            int base = SoulAbilities.points(player);
            int next = player.getXpNeededForNextLevel();
            player.experienceLevel++;
            helper.assertTrue(SoulAbilities.points(player) == base + next, "XP curve at level " + level);
        }
        player.experienceLevel = 30;
        player.experienceProgress = 0;
        player.totalExperience = 0;
        helper.assertTrue(SoulAbilities.points(player) == 1395, "ignore stale total experience");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void playerSouls(GameTestHelper helper) {
        var player = helper.makeMockPlayer();
        helper.assertTrue(Aspects.innate(player, Aspect.HEART) == 0, "no innate player heart");
        for (Soul soul : Soul.values()) {
            int initial = soul == Soul.HEALTH ? 1 : 0;
            helper.assertTrue(soul.state(player).owned() == initial && soul.state(player).active() == initial, soul.id);
        }
        for (Aspect aspect : Aspect.values()) {
            int expected = switch (aspect) {
                case HEART, NECTAR, SCALE -> 1;
                default -> 0;
            };
            helper.assertTrue(Aspects.total(player, aspect) == expected, aspect.id);
        }
        var data = new CompoundTag();
        var souls = new CompoundTag();
        var health = new CompoundTag();
        health.putInt("owned", 0);
        health.putInt("spent", 1);
        souls.put("health", health);
        data.put("souls", souls);
        Aspects.store(player, data);
        helper.assertTrue(Soul.HEALTH.state(player).owned() == 1 && Aspects.total(player, Aspect.HEART) == 0,
                "exhaustion retains the last Health");
        health.putInt("owned", 3);
        helper.assertTrue(Aspects.total(player, Aspect.HEART) == 2, "two available copies");
        health.putInt("sick", 1);
        helper.assertTrue(Aspects.total(player, Aspect.WINTER) == 1 && Aspects.total(player, Aspect.HEART) == 1,
                "sick and available copies contribute independently");
        souls.put("mettle", health);
        helper.assertTrue(Soul.METTLE.state(player).sick() == 0, "Mettle is immune");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void starterSoul(GameTestHelper helper) {
        var player = helper.makeMockPlayer();
        var starter = SoulDiscoveries.takeStarter(player);
        helper.assertTrue(starter != null && starter != Soul.HEALTH, "one non-Health reward");
        helper.assertTrue(SoulDiscoveries.takeStarter(player) == null, "no second reward");
        var restored = helper.makeMockPlayer();
        Aspects.store(restored, Aspects.base(player).copy());
        helper.assertTrue(SoulDiscoveries.takeStarter(restored) == null, "starter flag survives restore");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tristRecovery(GameTestHelper helper) {
        var player = helper.makeMockPlayer();
        helper.assertTrue(SoulRecovery.rate(player) == 1, "default recovery rate");
        helper.assertTrue(SoulEffect.RECOVERY.amount(new Soul.State(1, 1, 0, 0)) == 0, "no self bonus when spent");
        helper.assertTrue(SoulEffect.RECOVERY.amount(new Soul.State(1, 0, 1, 0)) == 0, "no bonus from sick Trist");
        helper.assertTrue(SoulEffect.RECOVERY.amount(new Soul.State(4, 1, 1, 0)) == 0.5, "only two available copies");

        var souls = new CompoundTag();
        var entry = new CompoundTag();
        entry.putInt("spent", 1);
        souls.put(Soul.CHOR.id, entry);
        SoulRecovery.schedule(souls, 0, 1.25);
        helper.assertTrue(entry.getDouble("recovery") == 19200, "one active Trist takes 16 minutes");
        SoulRecovery.schedule(souls, 3200, 1);
        helper.assertTrue(entry.getDouble("recovery") == 23200, "spent Trist keeps completed progress");
        SoulRecovery.schedule(souls, 7200, 2);
        helper.assertTrue(entry.getDouble("recovery") == 15200, "rate changes affect remaining work");
        SoulRecovery.schedule(souls, 7201, 2);
        helper.assertTrue(entry.getDouble("recovery") == 15200, "same rate leaves timer alone");
        helper.succeed();
    }

    private static void checkTag(GameTestHelper helper, Item item, Aspect aspect) {
        helper.assertTrue(Aspects.provided(new ItemStack(item)).getOrDefault(aspect, 0) == 1, aspect.id);
    }

    @GameTest(template = "empty")
    public static void countedIngredients(GameTestHelper helper) {
        var original = net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT, Items.GOLD_INGOT);
        var counted = AspectRecipe.counted(original, 4);
        helper.assertTrue(counted.getItems().length == 2, "retain alternatives");
        for (var stack : counted.getItems()) helper.assertTrue(stack.getCount() == 4, "count per alternative");
        for (var stack : original.getItems()) helper.assertTrue(stack.getCount() == 1, "never mutate recipes");
        helper.succeed();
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
        checkValues(helper, Items.OAK_DOOR, Map.of(Aspect.KNOCK, 1, Aspect.FORGE, 1));
        checkValues(helper, Items.IRON_DOOR, Map.of(Aspect.KNOCK, 1, Aspect.FORGE, 1));
        checkValues(helper, Items.SPAWNER, Map.of());
        checkValues(helper, Items.BEACON, Map.of(Aspect.LANTERN, 7, Aspect.SKY, 4, Aspect.ROSE, 5));
        checkValues(helper, Items.ENDER_PEARL, Map.of(Aspect.KNOCK, 3, Aspect.MOON, 2, Aspect.ROSE, 1));
        checkValues(helper, Items.COMPASS, Map.of(Aspect.KNOCK, 1, Aspect.ROSE, 1));
        checkTag(helper, Items.SOUL_TORCH, Aspect.MOON);
        checkValues(helper, Items.HONEY_BOTTLE, Map.of(Aspect.NECTAR, 3, Aspect.GRAIL, 1));
        checkOnly(helper, Items.SCUTE, Aspect.SCALE, 3);
        helper.succeed();
    }

    private static void checkInstalled(GameTestHelper helper, String mod, String path, Map<Aspect, Integer> expected) {
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(mod, path);
        helper.getLevel().registryAccess().registryOrThrow(Registries.ITEM).getOptional(id)
                .ifPresent(item -> checkValues(helper, item, expected));
    }

    @GameTest(template = "empty")
    public static void optionalRelics(GameTestHelper helper) {
        checkInstalled(helper, "nethersdelight", "rich_soul_soil",
                Map.of(Aspect.WINTER, 1, Aspect.MOON, 2, Aspect.NECTAR, 1));
        checkInstalled(helper, "forbidden_arcanus", "deorum_nugget", Map.of(Aspect.FORGE, 1));
        checkInstalled(helper, "buzzier_bees", "bee_bottle", Aspects.species(EntityType.BEE));
        checkInstalled(helper, "buzzier_bees", "endermite_bottle", Aspects.species(EntityType.ENDERMITE));
        checkInstalled(helper, "buzzier_bees", "silverfish_bottle", Aspects.species(EntityType.SILVERFISH));
        checkInstalled(helper, "enigmaticaddons", "pure_heart", Map.of(Aspect.SCALE, 3, Aspect.LANTERN, 1));
        checkInstalled(helper, "aether", "swet_ball", Map.of(Aspect.HEART, 1, Aspect.MOTH, 2));
        checkInstalled(helper, "callfromthedepth_", "swampblock", Map.of(Aspect.WINTER, 2, Aspect.SKY, 1));
        checkInstalled(helper, "graveyard", "cobblestone_gravestone", Map.of());
        checkInstalled(helper, "aquamirae", "shell_horn", Map.of(Aspect.KNOCK, 4, Aspect.MOON, 3, Aspect.SKY, 2));
        checkInstalled(helper, "cataclysm", "altar_of_fire", Map.of(Aspect.KNOCK, 4, Aspect.FORGE, 4));
        checkInstalled(helper, "tarotcards", "the_sun", Map.of(Aspect.HEART, 3));
        checkInstalled(helper, "celestial_artifacts", "sea_god_crown", Map.of(Aspect.SKY, 6, Aspect.MOON, 2));
        checkInstalled(helper, "endrem", "wither_eye", Map.of(Aspect.KNOCK, 4, Aspect.WINTER, 4));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void optionalFociAndEmbers(GameTestHelper helper) {
        for (String id : new String[]{"ember_grit", "ember_shard", "ember_crystal", "ember_crystal_cluster"}) {
            checkInstalled(helper, "embers", id, Map.of(Aspect.FORGE, 2));
        }
        checkInstalled(helper, "goety", "soul_heal_focus", Map.of(Aspect.HEART, 3, Aspect.MOON, 1));
        checkInstalled(helper, "goety_revelation", "ice_focus", Map.of(Aspect.WINTER, 5, Aspect.MOON, 1));
        checkInstalled(helper, "goety_cataclysm", "death_laser_focus",
                Map.of(Aspect.LANTERN, 3, Aspect.EDGE, 4, Aspect.WINTER, 2, Aspect.SKY, 2));
        checkInstalled(helper, "goety", "biting_focus", Map.of(Aspect.KNOCK, 2, Aspect.EDGE, 2, Aspect.MOON, 1));
        checkInstalled(helper, "aetherworks", "aether_forge", Map.of(Aspect.FORGE, 6, Aspect.SKY, 2));
        checkInstalled(helper, "aetherworks", "forge_heater", Map.of(Aspect.FORGE, 2));
        checkInstalled(helper, "aetherworks", "forge_cooler", Map.of(Aspect.FORGE, 2));
        checkInstalled(helper, "aetherworks", "forge_metal_former", Map.of(Aspect.FORGE, 3, Aspect.SCALE, 2));
        checkInstalled(helper, "embers", "heat_insulation", Map.of(Aspect.FORGE, 2, Aspect.SCALE, 1));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void optionalEndgameEquipment(GameTestHelper helper) {
        checkInstalled(helper, "avaritia", "compressed_crafting_table", Map.of(Aspect.FORGE, 3));
        checkInstalled(helper, "avaritia", "double_compressed_crafting_table", Map.of(Aspect.FORGE, 3));
        checkInstalled(helper, "avaritia", "extreme_crafting_table", Map.of(Aspect.FORGE, 9, Aspect.KNOCK, 4));
        for (String id : new String[]{"infinity_nugget", "infinity_ingot", "infinity"}) {
            checkInstalled(helper, "avaritia", id, Map.of(Aspect.FORGE, 12, Aspect.SCALE, 8, Aspect.SKY, 6));
        }
        checkInstalled(helper, "goety_revelation", "ascension_halo",
                Map.of(Aspect.HEART, 8, Aspect.LANTERN, 4, Aspect.MOTH, 3));
        checkInstalled(helper, "goety_revelation", "halo_of_the_end",
                Map.of(Aspect.HEART, 10, Aspect.WINTER, 6, Aspect.SCALE, 5));
        checkInstalled(helper, "goety_revelation", "bow_of_revelation",
                Map.of(Aspect.EDGE, 7, Aspect.WINTER, 5, Aspect.SKY, 3, Aspect.KNOCK, 3));
        checkInstalled(helper, "avaritia", "infinity_bow", Map.of(Aspect.EDGE, 11, Aspect.SKY, 8));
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
        checkValues(helper, Items.BONE, Map.of(Aspect.WINTER, 1, Aspect.SCALE, 1));
        checkValues(helper, Items.BONE_BLOCK, Map.of(Aspect.NECTAR, 1, Aspect.WINTER, 1, Aspect.SCALE, 1));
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
        checkValues(helper, Items.COD_BUCKET, Aspects.species(EntityType.COD));
        checkValues(helper, Items.SALMON_BUCKET, Aspects.species(EntityType.SALMON));
        checkValues(helper, Items.PUFFERFISH_BUCKET, Aspects.species(EntityType.PUFFERFISH));
        checkValues(helper, Items.TROPICAL_FISH_BUCKET, Aspects.species(EntityType.TROPICAL_FISH));
        checkValues(helper, Items.AXOLOTL_BUCKET, Aspects.species(EntityType.AXOLOTL));
        checkValues(helper, Items.TADPOLE_BUCKET, Aspects.species(EntityType.TADPOLE));
        checkInstalled(helper, "forbidden_arcanus", "edelwood_milk_bucket", Map.of(Aspect.GRAIL, 1));
        checkInstalled(helper, "forbidden_arcanus", "edelwood_bee_bucket", Aspects.species(EntityType.BEE));
        checkInstalled(helper, "aether", "skyroot_cod_bucket", Aspects.species(EntityType.COD));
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
        helper.assertTrue(RecipeAspects.halfForge(9) == 4 && RecipeAspects.halfForge(8) == 4
                && RecipeAspects.halfForge(1) == 1 && RecipeAspects.halfForge(0) == 0, "recipe Forge attenuation");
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
        var items = helper.getLevel().registryAccess().registryOrThrow(Registries.ITEM);
        for (var item : items) {
            // The spawner is explicitly checked for an empty value in the item tests.
            if (item == Items.AIR || item == Items.SPAWNER || !items.getKey(item)
                    .getNamespace().equals("minecraft")) continue;
            helper.assertTrue(!Aspects.provided(item.getDefaultInstance()).isEmpty(), "Missing powers for " + item);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void optionalCompatibility(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ITEM);
        registry.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("malum", "hex_ash"))
                .ifPresent(item -> checkValues(helper, item, Map.of(Aspect.MOON, 1, Aspect.WINTER, 1)));
        registry.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("malum", "tainted_rock_tablet"))
                .ifPresent(item -> checkValues(helper, item, Map.of(Aspect.KNOCK, 1, Aspect.MOON, 2, Aspect.LANTERN, 1)));
        registry.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("farmersrespite", "tea_seeds"))
                .ifPresent(item -> checkValues(helper, item, Map.of(Aspect.NECTAR, 1)));
        registry.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("youkaishomecoming", "apple_basket"))
                .ifPresent(item -> checkValues(helper, item, Aspects.provided(Items.APPLE.getDefaultInstance())));
        registry.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("confluence", "feral_claws"))
                .ifPresent(item -> checkValues(helper, item, Map.of(Aspect.EDGE, 2)));
        registry.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("confluence", "energy_bar"))
                .ifPresent(item -> checkValues(helper, item, Map.of(Aspect.HEART, 2)));
        registry.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("wizards_reborn", "mor_block"))
                .ifPresent(item -> checkValues(helper, item, Map.of(Aspect.GRAIL, 1, Aspect.MOTH, 1, Aspect.NECTAR, 1)));
        checkInstalled(helper, "nethersdelight", "hoglin_hide", Map.of(Aspect.HEART, 2, Aspect.SCALE, 1));
        checkInstalled(helper, "aether_redux", "solar_emblem", Map.of(Aspect.LANTERN, 3, Aspect.FORGE, 2));
        checkInstalled(helper, "ancient_aether", "growth_pendant", Map.of(Aspect.HEART, 2));
        checkInstalled(helper, "enigmaticaddons", "lost_engine", Map.of(Aspect.FORGE, 2, Aspect.SKY, 2));
        checkInstalled(helper, "enigmaticaddons", "revival_leaf", Map.of(Aspect.HEART, 2, Aspect.NECTAR, 2));
        checkInstalled(helper, "enigmaticlegacy", "angel_blessing", Map.of(Aspect.SKY, 4));
        checkInstalled(helper, "grimoireofgaia", "knuckles", Map.of(Aspect.EDGE, 1));
        checkInstalled(helper, "majruszsaccessories", "adventurer_rune", Map.of(Aspect.KNOCK, 2, Aspect.ROSE, 2));
        checkInstalled(helper, "moonstone", "mhead", Map.of(Aspect.WINTER, 2, Aspect.MOON, 2));
        checkInstalled(helper, "apotheosis", "gem", Map.of(Aspect.LANTERN, 1, Aspect.KNOCK, 1));
        checkInstalled(helper, "gateways", "gate_pearl", Map.of(Aspect.KNOCK, 2, Aspect.ROSE, 1));
        checkInstalled(helper, "born_in_chaos_v1", "dark_metal_ingot", Map.of(Aspect.FORGE, 8));
        checkInstalled(helper, "callfromthedepth_", "immemorialpickaxe", Map.of(Aspect.FORGE, 8));
        checkInstalled(helper, "youkaishomecoming", "camellia", Map.of(Aspect.NECTAR, 1, Aspect.WINTER, 1));
        checkInstalled(helper, "stalwart_dungeons", "netherite_hammer", Map.of(Aspect.FORGE, 7));
        checkInstalled(helper, "youkaishomecoming", "raw_tutu_congee", Map.of(Aspect.GRAIL, 1));
        checkInstalled(helper, "wizards_reborn", "black_cargo_carpet", Map.of(Aspect.HEART, 1));
        checkInstalled(helper, "cthulhufishing", "green_gem_ring", Map.of(Aspect.LANTERN, 1, Aspect.KNOCK, 2));
        checkInstalled(helper, "cthulhufishing", "purple_gem_ring",
                Map.of(Aspect.LANTERN, 1, Aspect.KNOCK, 2, Aspect.SCALE, 1));
        checkInstalled(helper, "aquaculture", "goldfish", Map.of(Aspect.MOON, 1));
        checkInstalled(helper, "aquaculture", "jellyfish", Map.of(Aspect.MOON, 1));
        checkInstalled(helper, "aquaculture", "worm", Map.of(Aspect.MOTH, 1, Aspect.SCALE, 1));
        checkInstalled(helper, "born_in_chaos_v1", "dark_ice", Map.of(Aspect.WINTER, 1));
        checkInstalled(helper, "born_in_chaos_v1", "elixir_of_vampirism", Map.of(Aspect.GRAIL, 2));
        for (String painting : java.util.List.of("anglerfish", "aurora", "oxygelium", "tortured_soul")) {
            checkInstalled(helper, "aquamirae", "painting_" + painting, Map.of(Aspect.WINTER, 3, Aspect.MOON, 3));
        }
        checkInstalled(helper, "enigmaticaddons", "astral_potion", Map.of(Aspect.SKY, 2, Aspect.HEART, 2, Aspect.GRAIL, 1));
        checkInstalled(helper, "forbidden_arcanus", "draco_arcanus_scepter", Map.of(Aspect.SKY, 4, Aspect.EDGE, 3, Aspect.SCALE, 2));
        checkInstalled(helper, "illageandspillage", "totem_of_banishment", Map.of(Aspect.KNOCK, 3, Aspect.WINTER, 1));
        checkInstalled(helper, "moonstone", "max_eye", Map.of(Aspect.GRAIL, 3, Aspect.HEART, 4));
        checkInstalled(helper, "mowziesmobs", "umvuthana_mask_bliss", Map.of(Aspect.MOTH, 1, Aspect.SKY, 1));
        checkInstalled(helper, "mowziesmobs", "umvuthana_mask_faith", Map.of(Aspect.MOTH, 1, Aspect.HEART, 2));
        checkInstalled(helper, "mowziesmobs", "umvuthana_mask_fury", Map.of(Aspect.MOTH, 1, Aspect.EDGE, 2));
        checkInstalled(helper, "touhou_little_maid", "smart_slab_has_maid", Map.of(Aspect.KNOCK, 2, Aspect.HEART, 1));
        checkInstalled(helper, "whisperwoods", "ghost_light_electric_blue", Map.of(Aspect.LANTERN, 1, Aspect.WINTER, 1));
        checkInstalled(helper, "wizards_reborn", "alchemy_oil_bucket", Map.of(Aspect.FORGE, 1));
        checkInstalled(helper, "hmag", "wither_sand", Map.of(Aspect.WINTER, 1, Aspect.MOON, 2));
        checkInstalled(helper, "hmag", "evil_crystal", Map.of(Aspect.MOTH, 1, Aspect.MOON, 1, Aspect.SCALE, 1));
        checkInstalled(helper, "wizards_reborn", "alchemy_calx", Map.of(Aspect.FORGE, 1, Aspect.LANTERN, 1));
        checkInstalled(helper, "locusazzurro_icaruswings", "golden_string", Map.of(Aspect.LANTERN, 1, Aspect.HEART, 1));
        for (Item item : new Item[]{Items.STRING, Items.BLACK_WOOL, Items.WHITE_WOOL, Items.RED_CARPET}) {
            checkValues(helper, item, Map.of(Aspect.HEART, 1));
        }
        for (Item item : new Item[]{Items.GLASS, Items.GLASS_PANE, Items.TINTED_GLASS}) {
            checkValues(helper, item, Map.of(Aspect.LANTERN, 1));
        }
        checkInstalled(helper, "distant_worlds", "noarhorn_spike", Map.of(Aspect.SCALE, 2));
        checkInstalled(helper, "born_in_chaos_v1", "fangofthe_hound_leader", Map.of(Aspect.EDGE, 2, Aspect.SCALE, 2));
        for (String color : new String[]{"black", "white", "cyan", "purple", "red"}) {
            checkInstalled(helper, "graveyard", color + "_bone_staff", Map.of(Aspect.WINTER, 3, Aspect.MOON, 1));
        }
        checkValues(helper, Items.LEATHER, Map.of(Aspect.HEART, 1, Aspect.GRAIL, 1, Aspect.SCALE, 1));
        checkValues(helper, Items.GOAT_HORN, Map.of(Aspect.SKY, 3, Aspect.SCALE, 1));
        checkValues(helper, Items.FEATHER, Map.of(Aspect.MOTH, 1, Aspect.SKY, 1));
        checkValues(helper, Items.TURTLE_HELMET, Map.of(Aspect.HEART, 1, Aspect.MOON, 1, Aspect.SCALE, 3));
        checkInstalled(helper, "confluence", "frozen_turtle_shell", Map.of(Aspect.MOON, 1, Aspect.SCALE, 3));
        checkInstalled(helper, "enigmaticlegacy", "astral_dust", Map.of(Aspect.SKY, 2, Aspect.KNOCK, 1));
        checkInstalled(helper, "goety", "night_beacon", Map.of(Aspect.WINTER, 2, Aspect.MOON, 4, Aspect.ROSE, 1));
        checkInstalled(helper, "goety", "terminus_scroll", Map.of(Aspect.EDGE, 2, Aspect.LANTERN, 2, Aspect.WINTER, 2));
        checkInstalled(helper, "enigmaticlegacy", "hunter_guidebook", Map.of(Aspect.KNOCK, 2, Aspect.LANTERN, 2,
                Aspect.WINTER, 1, Aspect.ROSE, 1, Aspect.MOON, 3, Aspect.SCALE, 1));
        checkInstalled(helper, "goety", "hunters_bow", Map.of(Aspect.EDGE, 2, Aspect.SKY, 1, Aspect.ROSE, 1));
        checkInstalled(helper, "stalwart_dungeons", "teleporter_pearl", Map.of(Aspect.KNOCK, 1, Aspect.ROSE, 2));
        checkInstalled(helper, "malum", "astral_weave", Map.of(Aspect.HEART, 1, Aspect.MOON, 1));
        checkInstalled(helper, "crabbersdelight", "pearl", Map.of(Aspect.MOON, 1, Aspect.KNOCK, 1));
        checkInstalled(helper, "grimoireofgaia", "soulfire", Map.of(Aspect.FORGE, 2, Aspect.MOON, 1));
        // Shared material tags cannot increase the vanilla gold or copper baseline.
        checkValues(helper, Items.COPPER_INGOT, Map.of(Aspect.FORGE, 1));
        checkValues(helper, Items.GOLD_INGOT, Map.of(Aspect.FORGE, 1, Aspect.LANTERN, 1));
        checkValues(helper, Items.IRON_INGOT, Map.of(Aspect.FORGE, 2));
        checkValues(helper, Items.SHIELD, Map.of(Aspect.HEART, 2, Aspect.SCALE, 1));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void magicEquipment(GameTestHelper helper) {
        helper.assertTrue(MagicAspectRules.manaLevel(0) == 0 && MagicAspectRules.manaLevel(49) == 1
                && MagicAspectRules.manaLevel(50) == 2 && MagicAspectRules.manaLevel(3500) == 8, "mana thresholds");
        helper.assertTrue(MagicAspectRules.powerLevel(-1) == 0 && MagicAspectRules.powerLevel(.15) == 2
                && MagicAspectRules.powerLevel(.25) == 3 && MagicAspectRules.powerLevel(.5) == 4, "school thresholds");
        helper.assertTrue(MagicAspectRules.school("blood") == Aspect.GRAIL
                && MagicAspectRules.school("geomancy") == Aspect.SCALE
                && MagicAspectRules.school("none") == null, "school mapping");
        var relic = new ItemStack(Items.STICK);
        relic.addAttributeModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier("infinite",
                Double.POSITIVE_INFINITY, AttributeModifier.Operation.ADDITION), EquipmentSlot.MAINHAND);
        helper.assertTrue(Aspects.provided(relic).getOrDefault(Aspect.EDGE, 0) == 49, "infinite attack on non-sword");
        relic.getOrCreateTagElement("noonworld:aspects").putInt("edge", 1);
        helper.assertTrue(Aspects.provided(relic).get(Aspect.EDGE) == 1, "custom overrides infinite attack");
        checkInstalled(helper, "enigmaticlegacy", "the_judgement", Map.of(Aspect.EDGE, 49, Aspect.WINTER, 3));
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
    public static void livingTraits(GameTestHelper helper) {
        var cow = helper.spawn(EntityType.COW, 1, 1, 1);
        var max = cow.getAttribute(Attributes.MAX_HEALTH);
        max.setBaseValue(160);
        cow.setHealth(1);
        helper.assertTrue(Aspects.innate(cow, Aspect.HEART) == 5, "base health, not wounds");
        helper.assertTrue(Aspects.innate(cow, Aspect.GRAIL) == 2, "health must not increase tagged Grail");
        var cat = helper.spawn(EntityType.CAT, 1, 1, 1);
        helper.assertTrue(Aspects.species(EntityType.CAT).getOrDefault(Aspect.GRAIL, 0) == 1, "cat species Grail");
        for (int[] sample : new int[][]{{10, 1}, {20, 1}, {39, 1}, {40, 2}, {159, 2},
                {160, 3}, {320, 3}, {640, 4}, {1280, 4}, {10, 1}}) {
            cat.getAttribute(Attributes.MAX_HEALTH).setBaseValue(sample[0]);
            helper.assertTrue(Aspects.innate(cat, Aspect.HEART) == sample[1]
                    && Aspects.innate(cat, Aspect.GRAIL) == sample[1], "cat at base health " + sample[0]);
        }
        helper.assertTrue(!Aspects.species(EntityType.ENDER_DRAGON).containsKey(Aspect.GRAIL),
                "high health alone must not grant Grail");
        helper.assertTrue(!Aspects.provided(new ItemStack(Items.AXOLOTL_BUCKET)).containsKey(Aspect.GRAIL),
                "bucket must not inherit health-based Grail");
        helper.assertTrue(Aspects.provided(new ItemStack(Items.COD_BUCKET)).getOrDefault(Aspect.GRAIL, 0) == 1,
                "bucket must inherit species-specific Grail");
        max.addTransientModifier(new AttributeModifier("temporary bonus", 500, AttributeModifier.Operation.ADDITION));
        helper.assertTrue(Aspects.innate(cow, Aspect.HEART) == 5, "temporary buffs excluded");
        Aspects.setInnate(cow, Aspect.HEART, 1);
        helper.assertTrue(Aspects.innate(cow, Aspect.HEART) == 1, "individual override");
        Aspects.setInnate(cow, Aspect.HEART, 0);
        helper.assertTrue(Aspects.innate(cow, Aspect.HEART) == 5, "clear override");
        var drowned = helper.spawn(EntityType.DROWNED, 1, 1, 1);
        drowned.getAttribute(Attributes.MAX_HEALTH).setBaseValue(320);
        var powers = Aspects.defaults(drowned);
        helper.assertTrue(powers.get(Aspect.WINTER) == 6 && powers.get(Aspect.MOON) == 2, "aquatic undead");
        helper.assertTrue(!powers.containsKey(Aspect.HEART) && !powers.containsKey(Aspect.GRAIL), "undead");
        helper.assertTrue(!Aspects.species(EntityType.IRON_GOLEM).containsKey(Aspect.GRAIL), "iron golem");
        helper.assertTrue(Aspects.species(EntityType.PLAYER).isEmpty(), "player defaults");
        helper.assertTrue(Aspects.species(EntityType.ARROW).isEmpty(), "projectiles");
        helper.assertTrue(EntityAspectRules.vitality(19) == 1 && EntityAspectRules.vitality(20) == 2
                && EntityAspectRules.vitality(100000) == 8, "vitality thresholds");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void winterVitality(GameTestHelper helper) {
        var zombie = Aspects.species(EntityType.ZOMBIE);
        helper.assertTrue(zombie.containsKey(Aspect.WINTER) && !zombie.containsKey(Aspect.HEART), "undead tag");
        // A mod may report undead only on a particular instance of an otherwise living species.
        var revenant = new Cow(EntityType.COW, helper.getLevel()) {
            @Override public MobType getMobType() { return MobType.UNDEAD; }
        };
        // Cow has an explicit Heart 2 tag. Only the health contribution should change.
        revenant.getAttribute(Attributes.MAX_HEALTH).setBaseValue(320);
        var powers = Aspects.defaults(revenant);
        helper.assertTrue(powers.getOrDefault(Aspect.WINTER, 0) == 6 && powers.getOrDefault(Aspect.HEART, 0) == 2
                && !Aspects.species(EntityType.COW).containsKey(Aspect.WINTER), "individual MobType " + powers);
        var registry = ForgeRegistries.ENTITY_TYPES;
        for (String path : List.of("necromancer", "dead_king_corpse")) {
            var id = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", path);
            if (!registry.containsKey(id)) continue;
            var type = registry.getValue(id);
            var expected = path.equals("necromancer") ? Map.of(Aspect.LANTERN, 3, Aspect.WINTER, 2)
                    : Map.of(Aspect.WINTER, 6);
            helper.assertTrue(Aspects.species(type).equals(expected), id + " species " + Aspects.species(type));
            helper.assertTrue(type.create(helper.getLevel()) instanceof LivingEntity entity
                    && Aspects.defaults(entity).equals(expected), id + " individual");
        }
        helper.succeed();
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
