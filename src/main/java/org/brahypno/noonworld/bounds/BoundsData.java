package org.brahypno.noonworld.bounds;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public record BoundsData(PackOutput output) implements DataProvider {
    @SubscribeEvent
    public static void gather(GatherDataEvent event) {
        var generator = event.getGenerator();
        generator.addProvider(event.includeServer(), new BoundsData(generator.getPackOutput()));
    }

    public static LootTableSubProvider roadside() {
        return sink -> {
            sink.accept(id("chests/roadside"), LootTable.lootTable().withPool(
                LootPool.lootPool().setRolls(ConstantValue.exactly(4))
                        .add(LootItem.lootTableItem(Items.BREAD).setWeight(7))
                        .add(LootItem.lootTableItem(Items.TORCH).setWeight(6))
                        .add(LootItem.lootTableItem(Items.EMERALD).setWeight(2))
                        .add(LootItem.lootTableItem(Items.MAP).setWeight(3))
                        .add(LootItem.lootTableItem(Items.COMPASS))
                        .add(LootItem.lootTableItem(Items.FEATHER).setWeight(3))
                        .add(LootItem.lootTableItem(Items.TRIPWIRE_HOOK).setWeight(3))));
            sink.accept(id("chests/legion_armory"), cargo(Legion.Round.IRON.item.get(), Legion.Round.COPPER.item.get(),
                    Items.GUNPOWDER, Items.IRON_INGOT, Legion.Round.GOLD.item.get()));
            sink.accept(id("chests/legion_rack"), LootTable.lootTable().withPool(LootPool.lootPool()
                    .add(LootItem.lootTableItem(Legion.MUSKET.get()))).withPool(LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(4)).add(LootItem.lootTableItem(Legion.Round.IRON.item.get()))));
            sink.accept(id("chests/legion_rations"), cargo(Items.BREAD, Items.COOKED_BEEF,
                    Items.BAKED_POTATO, Items.DRIED_KELP, Items.CARROT));
            sink.accept(id("chests/caravan_supplies"), cargo(Items.BREAD, Items.DRIED_KELP,
                    Items.BAKED_POTATO, Items.COOKED_MUTTON, Items.HAY_BLOCK));
            sink.accept(id("chests/caravan_goods"), cargo(Items.LEATHER, Items.STRING,
                    Items.PAPER, Items.COPPER_INGOT, Items.EMERALD));
            sink.accept(id("chests/pack_provisions"), cargo(Items.WHEAT, Items.HAY_BLOCK,
                    Items.BREAD, Items.DRIED_KELP, Items.HONEY_BOTTLE));
            sink.accept(id("chests/pack_materials"), cargo(Items.LEATHER, Items.STRING,
                    Items.WHITE_WOOL, Items.COPPER_INGOT, Items.ORANGE_DYE));
            sink.accept(id("chests/pack_valuables"), cargo(Items.IRON_INGOT, Items.GOLD_INGOT,
                    Items.EMERALD, Items.GUNPOWDER, Items.COCOA_BEANS));
        };
    }

    private static LootTable.Builder cargo(net.minecraft.world.item.Item staple, net.minecraft.world.item.Item... options) {
        var stock = LootPool.lootPool().setRolls(ConstantValue.exactly(4));
        for (var option : options) stock.add(LootItem.lootTableItem(option));
        return LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(2))
                .add(LootItem.lootTableItem(staple))).withPool(stock);
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, path);
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        return CompletableFuture.allOf(
                mixins(cache),
                particle(cache, "musket_flash", List.of("flame")),
                particle(cache, "musket_smoke", List.of("generic_7", "generic_6", "generic_5", "generic_4",
                        "generic_3", "generic_2", "generic_1", "generic_0")),
                arches(cache),
                landmarks(cache),
                snow(cache),
                tag(cache, "biome/bounds_land", List.of("grey_bounds", "dry_bounds", "elder_heights",
                        "boundary_thicket", "rift_waste")),
                tag(cache, "structure/markets", List.of("crossroads_market")),
                tag(cache, "structure/ways", List.of("lost_inn", "broken_bridge", "nameless_arch",
                        "mountain_passage", "solitary_light", "unnamed_cemetery")));
    }

    private CompletableFuture<?> particle(CachedOutput cache, String name, List<String> sprites) {
        var textures = new JsonArray();
        sprites.forEach(sprite -> textures.add("minecraft:" + sprite));
        var json = new JsonObject();
        json.add("textures", textures);
        var path = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "particles");
        return DataProvider.saveStable(cache, json, path.json(id(name)));
    }

    private CompletableFuture<?> mixins(CachedOutput cache) {
        var config = template("templates/noonworld.mixins.json");
        config.getAsJsonArray("mixins").add("WhiteFieldSun");
        config.getAsJsonArray("mixins").add("PackInventory");
        config.getAsJsonArray("mixins").add("PackClicks");
        config.getAsJsonArray("client").add("WhiteFieldSky");
        return DataProvider.saveStable(cache, config, output.getOutputFolder().resolve("noonworld.mixins.json"));
    }

    private static JsonObject template(String path) {
        try {
            return JsonParser.parseString(Files.readString(Path.of("../src/main", path))).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Split only the cold end of the grey lowlands. Keep the sea and high ridges intact.
    private CompletableFuture<?> snow(CachedOutput cache) {
        var dimension = template("templates/dimension/bounds.json");
        var biomes = dimension.getAsJsonObject("generator").getAsJsonObject("biome_source").getAsJsonArray("biomes");
        var grey = biomes.asList().stream().map(e -> e.getAsJsonObject())
                .filter(e -> e.get("biome").getAsString().equals("noonworld:grey_bounds")).findFirst().orElseThrow();
        var cold = grey.deepCopy();
        cold.addProperty("biome", "noonworld:white_field");
        var split = new com.google.gson.JsonPrimitive(-0.20);
        grey.getAsJsonObject("parameters").getAsJsonArray("temperature").set(0, split);
        cold.getAsJsonObject("parameters").getAsJsonArray("temperature").set(1, split);
        biomes.add(cold);
        var noise = template("templates/worldgen/noise_settings/bounds.json");
        var layers = noise.getAsJsonObject("surface_rule").getAsJsonArray("sequence").get(1)
                .getAsJsonObject().getAsJsonObject("then_run").getAsJsonArray("sequence");
        for (var layer : layers) {
            var rules = layer.getAsJsonObject().getAsJsonObject("then_run").getAsJsonArray("sequence");
            var rule = rules.get(0).getAsJsonObject().deepCopy();
            rule.getAsJsonObject("if_true").getAsJsonArray("biome_is").set(0,
                    new com.google.gson.JsonPrimitive("noonworld:white_field"));
            rule.getAsJsonObject("then_run").getAsJsonObject("result_state")
                    .addProperty("Name", layer == layers.get(0) ? "minecraft:snow_block" : "minecraft:packed_ice");
            rules.asList().add(0, rule);
        }
        var field = template("resources/data/noonworld/worldgen/biome/grey_bounds.json");
        field.addProperty("temperature", -0.7);
        field.addProperty("downfall", 0.8);
        var effects = field.getAsJsonObject("effects");
        effects.addProperty("sky_color", 0x939ba5);
        effects.addProperty("fog_color", 0xb6bec6);
        effects.addProperty("water_color", 0x477bb3);
        // Double the requested pack size, preserving vanilla darkness, space and cap checks.
        for (var entry : field.getAsJsonObject("spawners").getAsJsonArray("monster")) {
            var spawn = entry.getAsJsonObject();
            if (List.of("minecraft:zombie", "minecraft:skeleton").contains(spawn.get("type").getAsString())) {
                for (var key : List.of("minCount", "maxCount"))
                    spawn.addProperty(key, 2 * spawn.get(key).getAsInt());
            }
        }
        var vegetation = new JsonArray();
        vegetation.add("minecraft:ice_spike");
        vegetation.add("minecraft:ice_patch");
        field.getAsJsonArray("features").set(4, vegetation);
        field.getAsJsonArray("features").set(9, new JsonArray());
        var dimensions = output.createPathProvider(PackOutput.Target.DATA_PACK, "dimension");
        return CompletableFuture.allOf(DataProvider.saveStable(cache, dimension, dimensions.json(id("bounds"))),
                worldgen(cache, "noise_settings", "bounds", noise), worldgen(cache, "biome", "white_field", field));
    }

    private record Region(String biome, String... sites) {}

    private CompletableFuture<?> landmarks(CachedOutput cache) {
        var regions = List.of(
                new Region("white_field", "white_forecourt"),
                new Region("grey_bounds", "funerary_court", "procession_road"),
                new Region("dry_bounds", "legion_fort", "caravan_camp"),
                new Region("elder_heights", "high_watch", "hermit_pass"),
                new Region("boundary_thicket", "gatherer_camp", "abandoned_sawmill"),
                new Region("nameless_sea", "lost_port", "reef_wreck"),
                new Region("rift_waste", "sunken_market", "ancient_maze"));
        var writes = new java.util.ArrayList<CompletableFuture<?>>();
        var names = new java.util.ArrayList<String>();
        var structures = new JsonArray();
        for (var region : regions) {
            boolean sea = region.biome.equals("nameless_sea");
            boolean buried = region.biome.equals("rift_waste");
            for (var name : region.sites) {
                names.add(name);
                var key = id(name).toString();
                var choice = new JsonObject();
                choice.addProperty("structure", key);
                choice.addProperty("weight", 1);
                structures.add(choice);
                var structure = new JsonObject();
                structure.addProperty("type", "minecraft:jigsaw");
                structure.addProperty("biomes", id(region.biome).toString());
                structure.addProperty("step", "surface_structures");
                structure.add("spawn_overrides", new JsonObject());
                structure.addProperty("start_pool", key);
                structure.addProperty("size", 1);
                structure.addProperty("max_distance_from_center", name.equals("legion_fort") ? 96 : 64);
                var height = new JsonObject();
                height.addProperty("absolute", buried ? -8 : sea ? -5 : 0);
                structure.add("start_height", height);
                structure.addProperty("project_start_to_heightmap", "WORLD_SURFACE_WG");
                structure.addProperty("terrain_adaptation", sea || buried ? "none" : "beard_thin");
                structure.addProperty("use_expansion_hack", false);
                writes.add(worldgen(cache, "structure", name, structure));
                writes.add(pool(cache, name, List.of(name), sea || buried ? "minecraft:empty" : "noonworld:market_terrain"));
            }
        }
        var set = new JsonObject();
        set.add("structures", structures);
        var placement = new JsonObject();
        placement.addProperty("type", "minecraft:random_spread");
        placement.addProperty("spacing", 16);
        placement.addProperty("separation", 8);
        placement.addProperty("salt", 711813);
        var exclusion = new JsonObject();
        exclusion.addProperty("other_set", id("markets").toString());
        exclusion.addProperty("chunk_count", 6);
        placement.add("exclusion_zone", exclusion);
        set.add("placement", placement);
        writes.add(worldgen(cache, "structure_set", "bounds_landmarks", set));
        writes.add(tag(cache, "structure/bounds_landmarks", names));
        return CompletableFuture.allOf(writes.toArray(CompletableFuture<?>[]::new));
    }

    private CompletableFuture<?> worldgen(CachedOutput cache, String folder, String name, JsonObject json) {
        var paths = output.createPathProvider(PackOutput.Target.DATA_PACK, "worldgen/" + folder);
        return DataProvider.saveStable(cache, json, paths.json(id(name)));
    }

    private CompletableFuture<?> arches(CachedOutput cache) {
        return pool(cache, "nameless_arch", List.of("nameless_arch", "fallen_arch", "bare_pillars"), "minecraft:empty");
    }

    private CompletableFuture<?> pool(CachedOutput cache, String key, List<String> templates, String processors) {
        var pool = new JsonObject();
        pool.addProperty("name", id(key).toString());
        pool.addProperty("fallback", "minecraft:empty");
        var elements = new JsonArray();
        for (String name : templates) {
            var entry = new JsonObject();
            entry.addProperty("weight", 1);
            var element = new JsonObject();
            element.addProperty("element_type", "minecraft:single_pool_element");
            element.addProperty("location", id(name).toString());
            element.addProperty("processors", processors);
            element.addProperty("projection", "rigid");
            entry.add("element", element);
            elements.add(entry);
        }
        pool.add("elements", elements);
        return worldgen(cache, "template_pool", key, pool);
    }

    private CompletableFuture<?> tag(CachedOutput cache, String path, List<String> names) {
        var json = new JsonObject();
        var values = new JsonArray();
        names.forEach(name -> values.add(id(name).toString()));
        json.addProperty("replace", false);
        json.add("values", values);
        var paths = output.createPathProvider(PackOutput.Target.DATA_PACK, "tags/worldgen");
        return DataProvider.saveStable(cache, json, paths.json(id(path)));
    }

    @Override
    public String getName() {
        return "Bounds worldgen tags";
    }
}
