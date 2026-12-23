package org.brahypno.noonworld;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class WoodGameTests {
    private static Block block(String name) {
        return net.minecraftforge.registries.ForgeRegistries.BLOCKS.getHolder(
                ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, name)).orElseThrow().value();
    }

    private static void craft(GameTestHelper helper, CraftingMenu menu, Item material, String result,
                              int count, String... rows) {
        var grid = new TransientCraftingContainer(menu, 3, 3);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                char key = rows[y].charAt(x);
                if (key != ' ') grid.setItem(y * 3 + x, new ItemStack(key == 'S' ? Items.STICK : material));
            }
        }
        var level = helper.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .orElseThrow(() -> new IllegalStateException("No recipe for " + result));
        var output = recipe.assemble(grid, level.registryAccess());
        helper.assertTrue(output.is(block(result).asItem()) && output.getCount() == count,
                "Unexpected output for " + result + " from " + material + ": " + output);
    }

    @GameTest(template = "empty")
    public static void timberFamilies(GameTestHelper helper) {
        var player = helper.makeMockPlayer();
        var menu = new CraftingMenu(0, player.getInventory());
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        for (var prefix : List.of("scarwood_", "tierwood_", "archroot_", "rootling_",
                "veilwood_", "stiltwood_", "windpine_", "cliffwood_")) {
            for (var base : List.of(prefix, "stripped_" + prefix)) {
                var log = block(base + "log").asItem();
                craft(helper, menu, log, base + "wood", 3, "##", "##");
                craft(helper, menu, log, prefix + "planks", 4, "#");
                craft(helper, menu, block(base + "wood").asItem(), prefix + "planks", 4, "#");
            }
            var planks = block(prefix + "planks").asItem();
            craft(helper, menu, planks, prefix + "stairs", 4, "#", "##", "###");
            craft(helper, menu, planks, prefix + "slab", 6, "###");
            craft(helper, menu, planks, prefix + "fence", 3, "#S#", "#S#");
            craft(helper, menu, planks, prefix + "fence_gate", 1, "S#S", "S#S");
            craft(helper, menu, planks, prefix + "door", 3, "##", "##", "##");
            craft(helper, menu, planks, prefix + "trapdoor", 2, "###", "###");
            craft(helper, menu, planks, prefix + "button", 1, "#");
            craft(helper, menu, planks, prefix + "pressure_plate", 1, "##");

            var door = block(prefix + "door").defaultBlockState();
            var upper = door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
            helper.assertTrue(Block.getDrops(door, level, pos, null).size() == 1
                    && Block.getDrops(upper, level, pos, null).isEmpty(), "Door drop mismatch: " + prefix);
            var slab = block(prefix + "slab").defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
            helper.assertTrue(Block.getDrops(slab, level, pos, null).get(0).getCount() == 2, "Double slab: " + prefix);
            level.setBlockAndUpdate(pos, block(prefix + "wood").defaultBlockState());
            var axe = new ItemStack(Items.DIAMOND_AXE);
            player.setItemInHand(InteractionHand.MAIN_HAND, axe);
            axe.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
            helper.assertTrue(level.getBlockState(pos).is(block("stripped_" + prefix + "wood")), "Strip wood: " + prefix);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stripForestLogs(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var player = helper.makeMockPlayer();
        var axe = new ItemStack(Items.DIAMOND_AXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        for (var tree : List.of(WoodBlocks.SCARWOOD, WoodBlocks.TIERWOOD, WoodBlocks.ARCHROOT,
                WoodBlocks.ROOTLING, WoodBlocks.VEILWOOD, WoodBlocks.STILTWOOD, WoodBlocks.WINDPINE, WoodBlocks.CLIFFWOOD)) {
            for (var log : List.of(tree.log(), tree.stem().get().defaultBlockState())) {
                for (var axis : Direction.Axis.values()) {
                    level.setBlockAndUpdate(pos, log.setValue(RotatedPillarBlock.AXIS, axis));
                    int wear = axe.getDamageValue();
                    axe.useOn(context);
                    var result = level.getBlockState(pos);
                    helper.assertTrue(result.is(tree.stripped().get())
                            && result.getValue(RotatedPillarBlock.AXIS) == axis, "Wrong stripped log or axis");
                    axe.useOn(context);
                    helper.assertTrue(axe.getDamageValue() == wear + 1, "Stripping should cost one durability");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void forestBiomes(GameTestHelper helper) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "wood"));
        var wood = helper.getLevel().getServer().getLevel(key);
        helper.assertTrue(wood != null && wood.dimensionType().hasFixedTime(), "The Wood must have permanent night");
        var biomes = wood.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
        var expected = List.of(InterwovenWood.FOREST, InterwovenWood.ROOTS,
                InterwovenWood.MARSH, InterwovenWood.RIDGE);
        helper.assertTrue(biomes.size() == expected.size(), "Unexpected biome in the Wood");
        for (var biome : expected) {
            helper.assertTrue(biomes.stream().anyMatch(b -> b.is(biome)), "Missing " + biome.location());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void shearKnot(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var state = BranchKnot.BLOCK.get().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var player = helper.makeMockPlayer();
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var hand = InteractionHand.MAIN_HAND;
        state.use(level, player, hand, hit);
        helper.assertTrue(level.getBlockState(pos).is(BranchKnot.BLOCK.get()), "Bare hands removed the knot");
        var shears = new ItemStack(Items.SHEARS);
        player.setItemInHand(hand, shears);
        state.use(level, player, hand, hit);
        helper.assertTrue(level.isEmptyBlock(pos), "Knot remained after shearing");
        helper.assertTrue(shears.getDamageValue() == 1, "Wrong shear wear");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1));
        int count = drops.stream().map(ItemEntity::getItem).filter(i -> i.is(Items.STRING))
                .mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(count == 2, "Expected two string");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void groundCoverPlacement(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var player = helper.makeMockPlayer();
        level.setBlockAndUpdate(pos.below(), WoodBlocks.HUMUS.get().defaultBlockState());
        for (var name : WoodData.LAYERS) {
            var cover = block(name);
            level.removeBlock(pos, false);
            var stack = new ItemStack(cover, 4);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            double last = 0;
            for (int i = 1; i <= 3; i++) {
                var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos).add(0, last, 0),
                        Direction.UP, i == 1 ? pos.below() : pos, false);
                stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                var state = level.getBlockState(pos);
                helper.assertTrue(state.is(cover) && state.getValue(WoodBlocks.GroundCover.DEPTH) == i, "Stack " + name);
                var bounds = state.getShape(level, pos).bounds();
                helper.assertTrue(bounds.minX == 0 && bounds.minZ == 0 && bounds.maxX == 1 && bounds.maxZ == 1
                        && bounds.maxY > last && state.getOffset(level, pos).equals(Vec3.ZERO), "Bounds " + name);
                last = bounds.maxY;
                helper.assertTrue(Block.getDrops(state, level, pos, null).get(0).getCount() == i, "Drop count " + name);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void floatingPlants(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var pad = WoodBlocks.CRESCENT_PAD.get().defaultBlockState();
        var flower = WoodBlocks.WATER_CUP.get().defaultBlockState();
        var vanilla = net.minecraft.world.level.block.Blocks.LILY_PAD.defaultBlockState();
        for (var base : List.of(net.minecraft.world.level.block.Blocks.WATER, net.minecraft.world.level.block.Blocks.ICE,
                WoodBlocks.HUMUS.get())) {
            level.setBlockAndUpdate(pos.below(), base.defaultBlockState());
            helper.assertTrue(pad.canSurvive(level, pos) == vanilla.canSurvive(level, pos), "Lily pad support");
            helper.assertTrue(flower.canSurvive(level, pos) == (base == net.minecraft.world.level.block.Blocks.WATER),
                    "Water cup support");
        }
        helper.assertTrue(pad.getCollisionShape(level, pos).bounds().equals(vanilla.getCollisionShape(level, pos).bounds()),
                "Lily pad collision");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void velvetMossDepth(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(pos.below(), WoodBlocks.LEAF_MOULD.get().defaultBlockState());
        int depth = 1;
        for (int pixels : new int[]{2, 5, 8}) {
            var moss = WoodBlocks.VELVET_MOSS.get().defaultBlockState()
                    .setValue(WoodBlocks.GroundCover.DEPTH, depth++);
            helper.assertTrue(moss.canSurvive(level, pos), "Moss requires a supported floor");
            var shape = moss.getCollisionShape(level, pos);
            helper.assertTrue(shape.max(Direction.Axis.Y) == pixels / 16.0, "Moss collision height");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void saplingStages(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(pos.below(), WoodBlocks.HUMUS.get().defaultBlockState());
        for (var name : WoodData.SPECIES) {
            var sapling = (WoodSapling) block(name + "_sapling");
            level.setBlockAndUpdate(pos, sapling.defaultBlockState());
            sapling.performBonemeal(level, level.random, pos, level.getBlockState(pos));
            var ready = level.getBlockState(pos);
            helper.assertTrue(ready.getValue(SaplingBlock.STAGE) == 1, name + " first growth stage");
            var obstacle = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            level.setBlockAndUpdate(pos.above(), obstacle);
            sapling.performBonemeal(level, level.random, pos, ready);
            helper.assertTrue(level.getBlockState(pos) == ready && level.getBlockState(pos.above()) == obstacle,
                    name + " must preserve a blocked sapling");
            level.removeBlock(pos.above(), false);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void forestLeafDrops(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var silk = new ItemStack(Items.DIAMOND_HOE);
        silk.enchant(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH, 1);
        for (var name : WoodData.SPECIES) {
            var leaf = block(name + "_leaves").defaultBlockState();
            for (var tool : List.of(silk, new ItemStack(Items.SHEARS))) {
                var drops = Block.getDrops(leaf, level, pos, null, null, tool);
                helper.assertTrue(drops.size() == 1 && drops.get(0).is(leaf.getBlock().asItem()),
                        name + " intact leaves");
            }
            helper.assertTrue(block(name + "_log").defaultBlockState().is(net.minecraft.tags.BlockTags.LOGS),
                    name + " must support leaf distance");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void forestLeafSupport(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var leaf = WoodBlocks.SCARWOOD.leaves();
        level.setBlockAndUpdate(pos, WoodBlocks.SCARWOOD.log());
        level.setBlockAndUpdate(pos.above(), leaf);
        level.setBlockAndUpdate(pos.above(2), leaf.setValue(LeavesBlock.PERSISTENT, true));
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(level.getBlockState(pos.above()).getValue(LeavesBlock.DISTANCE) == 1, "Attached leaf");
            level.removeBlock(pos, false);
        });
        helper.runAfterDelay(18, () -> {
            for (int i = 1; i <= 2; i++) {
                var p = pos.above(i);
                var state = level.getBlockState(p);
                if (state.isRandomlyTicking()) state.randomTick(level, p, level.random);
            }
            helper.assertTrue(level.isEmptyBlock(pos.above()), "Unsupported leaf should decay");
            helper.assertTrue(level.getBlockState(pos.above(2)).is(leaf.getBlock()), "Placed leaf must persist");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void timberAspects(GameTestHelper helper) {
        for (var item : List.of(Items.OAK_LOG, Items.STRIPPED_OAK_WOOD, Items.SPRUCE_LOG, Items.CRIMSON_STEM)) {
            var values = Aspects.provided(item.getDefaultInstance());
            helper.assertTrue(values.containsKey(Aspect.NECTAR) && !values.containsKey(Aspect.SCALE), item.toString());
        }
        var traits = List.of(Aspect.EDGE, Aspect.SKY, Aspect.SCALE, Aspect.MOTH,
                Aspect.MOON, Aspect.HEART, Aspect.ROSE, Aspect.SCALE);
        for (int i = 0; i < traits.size(); i++) {
            String name = WoodData.SPECIES.get(i);
            for (var suffix : List.of("log", "wood", "planks", "stairs", "slab", "fence", "leaves", "sapling")) {
                var stack = new ItemStack(block(name + "_" + suffix));
                helper.assertTrue(Aspects.provided(stack).equals(java.util.Map.of(Aspect.NECTAR, 1, traits.get(i), 1)),
                        stack + " " + Aspects.provided(stack));
            }
            var door = Aspects.provided(new ItemStack(block(name + "_door")));
            helper.assertTrue(door.containsKey(Aspect.KNOCK) && door.containsKey(Aspect.FORGE)
                    && door.getOrDefault(traits.get(i), 0) == 1, name + " door " + door);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void understoryAspects(GameTestHelper helper) {
        helper.assertTrue(Aspects.provided(new ItemStack(WoodBlocks.HUMUS.get())).equals(java.util.Map.of(Aspect.NECTAR, 2)),
                "Humus should provide Nectar 2");
        plants(helper, "paired_grass fan_fern sedge joint_bush bell_bloom star_bloom silk_vine "
                + "velvet_moss bough_moss black_lichen");
        plants(helper, "coil_fern iron_fern gravel_cap", Aspect.MOTH);
        plants(helper, "rotting_litter leaf_mould", Aspect.WINTER);
        plants(helper, "shale_soil", Aspect.SCALE);
        plants(helper, "root_soil binding_vine", Aspect.HEART);
        plants(helper, "silt ridge_grass needle_grass", Aspect.ROSE);
        plants(helper, "peat water_cup crescent_pad water_vine dew_bush well_moss", Aspect.MOON);
        plants(helper, "hook_bush cliff_vine thorn_bush", Aspect.EDGE);
        plants(helper, "branch_knot", Aspect.KNOCK);
        plants(helper, "marrow_cup", Aspect.GRAIL);
        plants(helper, "root_fungus", Aspect.MOTH, Aspect.SCALE);
        plants(helper, "beard_fungus", Aspect.MOTH, Aspect.SKY);
        plants(helper, "pool_cap", Aspect.MOTH, Aspect.MOON);
        plants(helper, "paper_ear", Aspect.MOTH, Aspect.WINTER);
        helper.succeed();
    }

    private static void plants(GameTestHelper helper, String names, Aspect... extras) {
        var expected = new java.util.EnumMap<Aspect, Integer>(Aspect.class);
        expected.put(Aspect.NECTAR, 1);
        for (var aspect : extras) expected.put(aspect, 1);
        for (var name : names.split(" ")) {
            var values = Aspects.provided(new ItemStack(block(name)));
            helper.assertTrue(values.equals(expected), name + " expected " + expected + ", got " + values);
        }
    }

    @GameTest(template = "empty")
    public static void darkFruit(GameTestHelper helper) {
        var fruit = new ItemStack(WoodBlocks.DARK_FRUIT.get(), 2);
        var player = helper.makeMockPlayer();
        helper.assertTrue(Aspects.provided(fruit).equals(java.util.Map.of(Aspect.NECTAR, 1, Aspect.GRAIL, 1)),
                "Dark fruit " + Aspects.provided(fruit));
        player.getFoodData().setFoodLevel(10);
        fruit.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(player.getFoodData().getFoodLevel() == 13 && fruit.getCount() == 1, "Eat one fruit");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void darkFruitHarvest(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var block = WoodBlocks.DARK_FRUIT.get();
        var player = helper.makeMockPlayer();
        var hand = InteractionHand.MAIN_HAND;
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
        level.setBlockAndUpdate(pos.above(), WoodBlocks.SCARWOOD.log());
        var click = new BlockHitResult(Vec3.atBottomCenterOf(pos.above()), Direction.DOWN, pos.above(), false);
        var stack = new ItemStack(block, 2);
        player.setItemInHand(hand, stack);
        stack.useOn(new UseOnContext(player, hand, click));
        var stem = block.defaultBlockState().setValue(DarkFruit.AGE, 0);
        helper.assertTrue(level.getBlockState(pos) == stem, "Planting should start with a bare stem");
        player.setItemInHand(hand, ItemStack.EMPTY);
        var random = net.minecraft.util.RandomSource.create(42);
        for (int harvest = 1; harvest <= 2; harvest++) {
            for (int age = 0; age < DarkFruit.RIPE; age++) {
                var state = level.getBlockState(pos);
                helper.assertTrue(state.getValue(DarkFruit.AGE) == age && state.isRandomlyTicking(), "Growth " + age);
                helper.assertTrue(!state.use(level, player, hand, hit).consumesAction(), "Unripe harvest");
                helper.assertTrue(Block.getDrops(state, level, pos, null).isEmpty(), "Unripe fruit dropped");
                for (int i = 0; i < 64 && level.getBlockState(pos) == state; i++) {
                    state.randomTick(level, pos, random);
                }
            }
            var ripe = level.getBlockState(pos);
            helper.assertTrue(!ripe.isRandomlyTicking() && ripe.getValue(DarkFruit.AGE) == DarkFruit.RIPE, "Ripening");
            var drops = Block.getDrops(ripe, level, pos, null);
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(block.asItem()), "Ripe break loot");
            helper.assertTrue(ripe.use(level, player, hand, hit).consumesAction(), "Harvest");
            helper.assertTrue(level.getBlockState(pos) == stem, "Harvest removed stem");
            stem.use(level, player, hand, hit);
            int count = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1)).stream()
                    .map(ItemEntity::getItem).filter(item -> item.is(block.asItem())).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(count == harvest, "Wrong harvest count " + count);
        }
        level.removeBlock(pos.above(), false);
        helper.assertTrue(level.isEmptyBlock(pos), "Unsupported stem remained");
        helper.succeed();
    }

    private WoodGameTests() {}
}
