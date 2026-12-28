package org.brahypno.noonworld;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraftforge.common.data.BlockTagsProvider;
import net.minecraftforge.common.data.LanguageProvider;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = Noonworld.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WoodData {
    static final List<String> SPECIES = List.of("scarwood", "tierwood", "archroot", "rootling",
            "veilwood", "stiltwood", "windpine", "cliffwood");
    static final List<String> LAYERS = List.of("black_lichen", "bough_moss", "rotting_litter", "well_moss", "velvet_moss");
    private static final List<String> PARTS = List.of("planks", "stairs", "slab", "fence", "fence_gate",
            "door", "trapdoor", "button", "pressure_plate");

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, path);
    }

    static Block block(String path) {
        return ForgeRegistries.BLOCKS.getHolder(id(path)).orElseThrow().value();
    }

    @SubscribeEvent
    public static void gather(GatherDataEvent event) {
        EchoHallData.gather(event);
        var gen = event.getGenerator();
        var out = gen.getPackOutput();
        gen.addProvider(event.includeServer(), new net.minecraft.data.tags.EntityTypeTagsProvider(
                out, event.getLookupProvider(), Noonworld.MODID, event.getExistingFileHelper()) {
            @Override
            protected void addTags(net.minecraft.core.HolderLookup.Provider lookup) {
                tag(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                        id("aspects/grail/1"))).add(net.minecraft.world.entity.EntityType.CAT);
                tag(TagKey.create(Registries.ENTITY_TYPE, id("cats")))
                        .add(net.minecraft.world.entity.EntityType.CAT, BeastKind.BLACK_CAT.type.get());
                var moonThree=tag(TagKey.create(Registries.ENTITY_TYPE, id("mod_aspects/moon/3")));
                for (String other : List.of("aquamirae:captain_cornelia", "cataclysm:coralssus",
                        "cataclysm:deepling_priest", "cataclysm:deepling_warlock",
                        "cataclysm:the_baby_leviathan", "graveyard:lich"))
                    moonThree.addOptional(ResourceLocation.parse(other));
                // Only affect NoonWorld's health conversion, never other mods' undead checks.
                tag(TagKey.create(Registries.ENTITY_TYPE, id("winter_vitality")))
                        .addOptionalTag(id("undead"))
                        .addOptional(ResourceLocation.parse("irons_spellbooks:necromancer"))
                        .addOptional(ResourceLocation.parse("irons_spellbooks:dead_king_corpse"));
                var lost = LostDead.TYPE.get();
                tag(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("forge","undead"))).add(lost);
                tag(TagKey.create(Registries.ENTITY_TYPE, id("mod_aspects/moon/3"))).add(lost);
                tag(TagKey.create(Registries.ENTITY_TYPE, id("mod_aspects/rose/2"))).add(lost);
                for (var husk : HuskKind.values()) {
                    tag(TagKey.create(Registries.ENTITY_TYPE, net.minecraft.resources.ResourceLocation
                            .fromNamespaceAndPath("forge", "undead"))).add(husk.type.get());
                    for (String aspect : husk.aspects)
                        tag(TagKey.create(Registries.ENTITY_TYPE, id("mod_aspects/" + aspect))).add(husk.type.get());
                }
                for (var beast : BeastKind.values()) {
                    for (String aspect : beast.aspects) {
                        tag(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                                id("mod_aspects/" + aspect))).add(beast.type.get());
                    }
                }
                for (var species : WoodSpecies.values()) {
                    for (String aspect : species.aspects) {
                        tag(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                                id("mod_aspects/" + aspect))).add(species.type.get());
                    }
                }
            }
        });
        var blocks = gen.addProvider(event.includeServer(), new ForestTags(out, event));
        gen.addProvider(event.includeServer(), new ForestItems(out, event, blocks));
        gen.addProvider(event.includeServer(), new Recipes(out));
        gen.addProvider(event.includeServer(), new LootTableProvider(out, Set.of(), List.of(
                new LootTableProvider.SubProviderEntry(org.brahypno.noonworld.bounds.BoundsData::roadside,
                        LootContextParamSets.CHEST),
                new LootTableProvider.SubProviderEntry(Drops::new, LootContextParamSets.BLOCK),
                new LootTableProvider.SubProviderEntry(() -> output -> output.accept(EchoRoot.SCRAPING,
                        LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(
                                WoodBlocks.ROOT_MARROW.get()).apply(SetItemCountFunction.setCount(
                                net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(1,2)))))),
                        LootContextParamSets.BLOCK),
                new LootTableProvider.SubProviderEntry(() -> output -> {
                    var pool=LootPool.lootPool().setRolls(ConstantValue.exactly(1));
                    for (var entry : List.of("branch","path","eye")) {
                        pool.add(LootItem.lootTableItem(WoodBlocks.RUBBING.get())
                                .setWeight(switch(entry) { case "branch" -> 6; case "path" -> 3; default -> 1; })
                                .apply(net.minecraft.world.level.storage.loot.functions.SetNameFunction.setName(
                                        net.minecraft.network.chat.Component.translatable("item.noonworld.bark_rubbing."+entry))));
                    }
                    output.accept(LooseBark.LOOT,LootTable.lootTable().withPool(pool));
                },LootContextParamSets.ARCHAEOLOGY),
                new LootTableProvider.SubProviderEntry(() -> output -> {
                    for (var species:WoodSpecies.values()) {
                        if (species.worm()) output.accept(species.type.get().getDefaultLootTable(),
                                LootTable.lootTable().withPool(LootPool.lootPool()
                                        .add(LootItem.lootTableItem(species.body.get()))));
                    }
                },LootContextParamSets.ENTITY))));
        gen.addProvider(event.includeClient(), new WoodModels(out, event.getExistingFileHelper()));
        for (var language : List.of("zh_cn", "en_us")) {
            gen.addProvider(event.includeClient(), new LanguageProvider(out, Noonworld.MODID, language) {
                @Override
                protected void addTranslations() {
                    var text = new Properties();
                    try (var reader = Files.newBufferedReader(Path.of("../src/main/templates/lang", language + ".properties"))) {
                        text.load(reader);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    text.stringPropertyNames().forEach(key -> add(key, text.getProperty(key)));
                }
            });
        }
    }

    private static TagKey<Block> local(String key) {
        return TagKey.create(Registries.BLOCK, id(key));
    }

    private static final List<TagKey<Block>> SHARED = List.of(BlockTags.DIRT, BlockTags.LOGS_THAT_BURN, BlockTags.LEAVES,
            BlockTags.SAPLINGS, BlockTags.PLANKS, BlockTags.WOODEN_STAIRS, BlockTags.WOODEN_SLABS,
            BlockTags.WOODEN_FENCES, BlockTags.FENCE_GATES, BlockTags.WOODEN_DOORS, BlockTags.WOODEN_TRAPDOORS,
            BlockTags.WOODEN_BUTTONS, BlockTags.WOODEN_PRESSURE_PLATES, BlockTags.SMALL_FLOWERS,
            local("hall_roots"), local("soils"), local("grasses"), local("ferns"), local("shrubs"), local("vines"), local("mosses"),
            local("fungi"), local("aquatic_plants"), local("forest_fruits"), local("branch_knots"), local("forest_floor"),
            net.minecraftforge.common.Tags.Blocks.FENCES_WOODEN, net.minecraftforge.common.Tags.Blocks.FENCE_GATES_WOODEN);

    private static final class ForestItems extends ItemTagsProvider {
        ForestItems(PackOutput out, GatherDataEvent event, ForestTags blocks) {
            super(out, event.getLookupProvider(), blocks.contentsGetter(), Noonworld.MODID, event.getExistingFileHelper());
        }

        @Override
        protected void addTags(HolderLookup.Provider lookup) {
            for (var key : SHARED) copy(key, TagKey.create(Registries.ITEM, key.location()));
            for (var name : SPECIES) copy(local(name + "_logs"), TagKey.create(Registries.ITEM, id(name + "_logs")));
            tag(net.minecraftforge.common.Tags.Items.MUSHROOMS).addTag(TagKey.create(Registries.ITEM, id("fungi")));
            materialTag("scale.txt", "aspects/scale");
            materialTag("nectar2.txt", "aspects/nectar/2");
            tag(TagKey.create(Registries.ITEM, id("aspects/nectar/2"))).add(WoodBlocks.HUMUS.get().asItem());
            timber(Aspect.EDGE, "scarwood");
            timber(Aspect.SKY, "tierwood");
            timber(Aspect.SCALE, "archroot", "cliffwood");
            timber(Aspect.MOTH, "rootling");
            timber(Aspect.MOON, "veilwood");
            timber(Aspect.HEART, "stiltwood");
            timber(Aspect.ROSE, "windpine");
            understory();
            var worms=tag(TagKey.create(Registries.ITEM,id("wood_worms")));
            for (var species:WoodSpecies.values()) {
                if (species.worm()) worms.add(species.body.get());
            }
            tag(TagKey.create(Registries.ITEM,id("mod_aspects/moth"))).add(WoodSpecies.LITTER.body.get());
            tag(TagKey.create(Registries.ITEM,id("mod_aspects/moon"))).add(WoodSpecies.MUD.body.get());
            tag(TagKey.create(Registries.ITEM,id("mod_aspects/knock"))).add(WoodSpecies.PITH.body.get());
            tag(TagKey.create(Registries.ITEM,id("mod_aspects/edge"))).add(WoodSpecies.SAW.body.get());
        }

        private void understory() {
            // Dirt, small flowers and Forge mushrooms already provide Nectar.
            var nectar = tag(TagKey.create(Registries.ITEM, id("mod_aspects/nectar")));
            for (String group : List.of("grasses", "ferns", "shrubs", "vines", "mosses",
                    "aquatic_plants", "forest_fruits", "branch_knots")) {
                nectar.addTag(TagKey.create(Registries.ITEM, id(group)));
            }
            nectar.add(WoodBlocks.ROTTING_LITTER.get().asItem());
            trait(Aspect.EDGE, "hook_bush", "thorn_bush", "cliff_vine");
            trait(Aspect.KNOCK, "branch_knot");
            trait(Aspect.MOTH, "coil_fern", "iron_fern");
            trait(Aspect.ROSE, "ridge_grass", "needle_grass", "silt");
            trait(Aspect.SKY, "beard_fungus");
            trait(Aspect.GRAIL, "marrow_cup");
            trait(Aspect.HEART, "binding_vine", "root_soil");
            trait(Aspect.MOON, "water_cup", "crescent_pad", "water_vine", "pool_cap", "dew_bush", "well_moss", "peat");
            trait(Aspect.WINTER, "paper_ear", "rotting_litter", "leaf_mould");
            trait(Aspect.SCALE, "shale_soil", "root_fungus");
        }

        private void trait(Aspect aspect, String... names) {
            var items = tag(TagKey.create(Registries.ITEM, id("mod_aspects/" + aspect.id)));
            for (String name : names) items.add(block(name).asItem());
        }

        private void timber(Aspect aspect, String... names) {
            var items = tag(TagKey.create(Registries.ITEM, id("mod_aspects/" + aspect.id)));
            for (var name : names) {
                items.addTag(TagKey.create(Registries.ITEM, id(name + "_logs")));
                items.add(block(name + "_sapling").asItem(), block(name + "_leaves").asItem());
                for (String part : PARTS) items.add(block(name + "_" + part).asItem());
            }
        }

        private void materialTag(String file, String path) {
            var items = tag(TagKey.create(Registries.ITEM, id(path)));
            try {
                for (var entry : Files.readAllLines(Path.of("../src/main/templates", file))) {
                    if (entry.startsWith("#")) {
                        items.addTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(entry.substring(1))));
                    } else {
                        items.add(ForgeRegistries.ITEMS.getHolder(ResourceLocation.parse(entry)).orElseThrow().value());
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private static final class ForestTags extends BlockTagsProvider {
        ForestTags(PackOutput out, GatherDataEvent event) {
            super(out, event.getLookupProvider(), Noonworld.MODID, event.getExistingFileHelper());
        }

        private void group(String key, String... names) {
            for (var name : names) tag(local(key)).add(block(name));
        }

        @Override
        protected void addTags(HolderLookup.Provider lookup) {
            tag(BlockTags.MINEABLE_WITH_AXE).add(WoodBlocks.DESK.get());
            for (var name : SPECIES) {
                String p = name + "_";
                if (name.equals("scarwood")) group(p + "logs", "inscribed_bark");
                group(p + "logs", p + "log", "stripped_" + p + "log", p + "wood", "stripped_" + p + "wood");
                tag(BlockTags.LOGS_THAT_BURN).addTag(local(p + "logs"));
                tag(BlockTags.LEAVES).add(block(p + "leaves"));
                tag(BlockTags.SAPLINGS).add(block(p + "sapling"));
                tag(BlockTags.PLANKS).add(block(p + "planks"));
                tag(BlockTags.WOODEN_STAIRS).add(block(p + "stairs"));
                tag(BlockTags.WOODEN_SLABS).add(block(p + "slab"));
                tag(BlockTags.WOODEN_FENCES).add(block(p + "fence"));
                tag(BlockTags.FENCE_GATES).add(block(p + "fence_gate"));
                tag(BlockTags.WOODEN_DOORS).add(block(p + "door"));
                tag(BlockTags.WOODEN_TRAPDOORS).add(block(p + "trapdoor"));
                tag(BlockTags.WOODEN_BUTTONS).add(block(p + "button"));
                tag(BlockTags.WOODEN_PRESSURE_PLATES).add(block(p + "pressure_plate"));
                tag(net.minecraftforge.common.Tags.Blocks.FENCES_WOODEN).add(block(p + "fence"));
                tag(net.minecraftforge.common.Tags.Blocks.FENCE_GATES_WOODEN).add(block(p + "fence_gate"));
                tag(BlockTags.MINEABLE_WITH_AXE).addTag(local(p + "logs"));
                for (String part : PARTS) tag(BlockTags.MINEABLE_WITH_AXE).add(block(p + part));
            }
            group("soils", "humus", "root_soil", "peat", "silt", "shale_soil", "leaf_mould");
            tag(BlockTags.DIRT).addTag(local("soils"));
            group("ferns", "coil_fern", "fan_fern", "iron_fern");
            group("grasses", "paired_grass", "ridge_grass", "needle_grass", "sedge");
            group("shrubs", "hook_bush", "joint_bush", "thorn_bush", "dew_bush");
            group("vines", "water_vine", "binding_vine", "silk_vine", "cliff_vine");
            group("mosses", "velvet_moss", "well_moss", "bough_moss", "black_lichen");
            group("fungi", "paper_ear", "beard_fungus", "pool_cap", "gravel_cap", "root_fungus");
            group("aquatic_plants", "crescent_pad", "water_cup", "sedge");
            group("forest_fruits", "dark_fruit");
            group("branch_knots", "branch_knot");
            group("forest_floor", LAYERS.toArray(String[]::new));
            tag(BlockTags.SMALL_FLOWERS).add(block("bell_bloom"), block("marrow_cup"), block("star_bloom"), block("water_cup"));
            tag(BlockTags.MINEABLE_WITH_SHOVEL).addTag(local("soils")).add(block("rotting_litter"));
            tag(BlockTags.MINEABLE_WITH_HOE).addTag(local("mosses")).addTag(local("fungi"));
            group("hall_roots","echo_root","marrow_root","scraped_root");
            tag(BlockTags.LOGS_THAT_BURN).addTag(local("hall_roots"));
            tag(BlockTags.MINEABLE_WITH_AXE).addTag(local("hall_roots"));
            tag(BlockTags.LOGS).add(WoodBlocks.LOOSE_BARK.get());
            tag(BlockTags.MINEABLE_WITH_AXE).add(WoodBlocks.LOOSE_BARK.get());
            tag(BlockTags.MINEABLE_WITH_AXE).add(block("branch_knot")).addTag(local("vines"));
        }
    }

    private static final class Recipes extends RecipeProvider {
        Recipes(PackOutput output) {
            super(output);
        }

        @Override
        protected void buildRecipes(Consumer<FinishedRecipe> output) {
            var metals = java.util.Map.of(
                    net.minecraft.world.item.Items.COPPER_INGOT, org.brahypno.noonworld.bounds.Legion.COPPER.get(),
                    net.minecraft.world.item.Items.IRON_INGOT, org.brahypno.noonworld.bounds.Legion.IRON.get(),
                    net.minecraft.world.item.Items.GOLD_INGOT, org.brahypno.noonworld.bounds.Legion.GOLD.get());
            metals.forEach((ingot, shot) -> net.minecraft.data.recipes.ShapelessRecipeBuilder
                    .shapeless(RecipeCategory.COMBAT, shot, 8).requires(ingot)
                    .requires(net.minecraft.world.item.Items.GUNPOWDER)
                    .unlockedBy("has_ingot", has(ingot)).save(output));
            var book = net.minecraft.world.item.Items.BOOK;
            net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, WoodBlocks.DESK.get())
                    .pattern("IBF").pattern("PPP").pattern("P P")
                    .define('P', net.minecraft.tags.ItemTags.PLANKS).define('B', book)
                    .define('I', net.minecraft.world.item.Items.INK_SAC).define('F', net.minecraft.world.item.Items.FEATHER)
                    .unlockedBy("has_book", has(book)).save(output);
            net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, WoodBlocks.SILENCE.get())
                    .requires(book).requires(net.minecraft.world.item.Items.BONE)
                    .requires(net.minecraft.world.item.Items.INK_SAC)
                    .unlockedBy("has_book", has(book)).save(output);
            for (var name : SPECIES) {
                var p = name + "_";
                var planks = block(p + "planks");
                var material = Ingredient.of(planks);
                planksFromLogs(output, planks, TagKey.create(Registries.ITEM, id(p + "logs")), 4);
                for (String base : List.of(p, "stripped_" + p))
                    woodFromLogs(output, block(base + "wood"), block(base + "log"));
                for (var recipe : List.of(stairBuilder(block(p + "stairs"), material),
                        slabBuilder(RecipeCategory.BUILDING_BLOCKS, block(p + "slab"), material),
                        fenceBuilder(block(p + "fence"), material), fenceGateBuilder(block(p + "fence_gate"), material),
                        doorBuilder(block(p + "door"), material), trapdoorBuilder(block(p + "trapdoor"), material),
                        buttonBuilder(block(p + "button"), material),
                        pressurePlateBuilder(RecipeCategory.REDSTONE, block(p + "pressure_plate"), material))) {
                    recipe.unlockedBy("has_planks", has(planks)).save(output);
                }
            }
        }
    }

    private static final class Drops extends BlockLootSubProvider {
        Drops() {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags());
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            var wood = SPECIES.stream().flatMap(name -> java.util.stream.Stream.concat(
                    java.util.stream.Stream.of(name + "_wood", "stripped_" + name + "_wood",
                            name + "_log", "stripped_" + name + "_log", name + "_sapling", name + "_leaves"),
                    PARTS.stream().map(part -> name + "_" + part)));
            return java.util.stream.Stream.concat(java.util.stream.Stream.concat(wood, LAYERS.stream()),
                    java.util.stream.Stream.of("writing_desk","dark_fruit","inscribed_bark","echo_root","marrow_root","scraped_root")).map(WoodData::block).toList();
        }

        @Override
        protected void generate() {
            for (var name : SPECIES) {
                var leaves = block(name + "_leaves");
                add(leaves, createLeavesDrops(leaves, block(name + "_sapling"), .03f, .04f, .05f, .0625f));
            }
            for (var block : getKnownBlocks()) {
                if (block instanceof net.minecraft.world.level.block.LeavesBlock) continue;
                if (block instanceof net.minecraft.world.level.block.SlabBlock) add(block, createSlabItemTable(block));
                else if (block instanceof net.minecraft.world.level.block.DoorBlock) add(block, createDoorTable(block));
                else if (block instanceof WoodBlocks.GroundCover) {
                    var entry = LootItem.lootTableItem(block);
                    for (int i = 2; i <= 3; i++) {
                        var match = StatePropertiesPredicate.Builder.properties().hasProperty(WoodBlocks.GroundCover.DEPTH, i);
                        entry.apply(SetItemCountFunction.setCount(ConstantValue.exactly(i))
                                .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block).setProperties(match)));
                    }
                    add(block, LootTable.lootTable().withPool(LootPool.lootPool().add(applyExplosionDecay(block, entry))));
                } else if (block instanceof DarkFruit) {
                    var ripe = StatePropertiesPredicate.Builder.properties().hasProperty(DarkFruit.AGE, DarkFruit.RIPE);
                    var pool = LootPool.lootPool().add(LootItem.lootTableItem(block))
                            .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block).setProperties(ripe));
                    add(block, LootTable.lootTable().withPool(applyExplosionCondition(block, pool)));
                } else dropSelf(block);
            }
        }
    }
}
