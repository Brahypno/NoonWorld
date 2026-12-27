package org.brahypno.noonworld.bounds;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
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
        return sink -> sink.accept(id("chests/roadside"), LootTable.lootTable().withPool(
                LootPool.lootPool().setRolls(ConstantValue.exactly(4))
                        .add(LootItem.lootTableItem(Items.BREAD).setWeight(7))
                        .add(LootItem.lootTableItem(Items.TORCH).setWeight(6))
                        .add(LootItem.lootTableItem(Items.EMERALD).setWeight(2))
                        .add(LootItem.lootTableItem(Items.MAP).setWeight(3))
                        .add(LootItem.lootTableItem(Items.COMPASS))
                        .add(LootItem.lootTableItem(Items.FEATHER).setWeight(3))
                        .add(LootItem.lootTableItem(Items.TRIPWIRE_HOOK).setWeight(3))));
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, path);
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        return CompletableFuture.allOf(
                arches(cache),
                tag(cache, "biome/bounds_land", List.of("grey_bounds", "dry_bounds", "elder_heights",
                        "boundary_thicket", "rift_waste")),
                tag(cache, "structure/markets", List.of("crossroads_market")),
                tag(cache, "structure/ways", List.of("lost_inn", "broken_bridge", "nameless_arch",
                        "mountain_passage", "solitary_light", "unnamed_cemetery")));
    }

    private CompletableFuture<?> arches(CachedOutput cache) {
        var pool = new JsonObject();
        pool.addProperty("name", "noonworld:nameless_arch");
        pool.addProperty("fallback", "minecraft:empty");
        var elements = new JsonArray();
        for (String name : List.of("nameless_arch", "fallen_arch", "bare_pillars")) {
            var entry = new JsonObject();
            entry.addProperty("weight", 1);
            var element = new JsonObject();
            element.addProperty("element_type", "minecraft:single_pool_element");
            element.addProperty("location", id(name).toString());
            element.addProperty("processors", "minecraft:empty");
            element.addProperty("projection", "rigid");
            entry.add("element", element);
            elements.add(entry);
        }
        pool.add("elements", elements);
        var paths = output.createPathProvider(PackOutput.Target.DATA_PACK, "worldgen/template_pool");
        return DataProvider.saveStable(cache, pool, paths.json(id("nameless_arch")));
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
