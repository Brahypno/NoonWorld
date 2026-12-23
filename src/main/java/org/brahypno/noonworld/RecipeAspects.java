package org.brahypno.noonworld;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.RegistryAccess;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import org.slf4j.Logger;

/** Server-side, data-pack-scoped inference. Only the final item values are synchronized. */
final class RecipeAspects {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TagKey<Item> CONTENTS_ONLY = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "contents_only"));
    private static final TagKey<Item> COMPRESSION = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "compression"));
    private static final TagKey<Item> HALVE_RECIPE_FORGE = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "halve_recipe_forge"));
    private static final TagKey<Item> REFINED = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "refined"));
    private static volatile Table current = new Table(Map.of());

    record Table(Map<Item, Map<Aspect, Integer>> entries) {
        void write(FriendlyByteBuf buf) {
            buf.writeMap(entries, (b, item) -> b.writeResourceLocation(ForgeRegistries.ITEMS.getKey(item)),
                    (b, levels) -> b.writeMap(levels, (out, a) -> out.writeEnum(a), (out, n) -> out.writeByte(n)));
        }

        static Table read(FriendlyByteBuf buf) {
            return new Table(buf.readMap(b -> ForgeRegistries.ITEMS.getValue(b.readResourceLocation()),
                    b -> b.readMap(in -> in.readEnum(Aspect.class), in -> (int) in.readUnsignedByte())));
        }
    }

    static Table snapshot() {
        return current;
    }

    static void install(Table table) {
        current = new Table(Map.copyOf(table.entries));
    }

    static Map<Aspect, Integer> lookup(Item item) {
        return current.entries.getOrDefault(item, Map.of());
    }

    private record Input(Item item, Item returned, int count) {}
    private record Rule(String id, Item output, int quantity, List<List<Input>> slots) {}
    private record Value(Map<Aspect, Integer> levels, int cost, Set<Item> ancestors, String recipe) {
        Value(Map<Aspect, Integer> levels, Set<Item> ancestors, String recipe) {
            this(levels, levels.values().stream().mapToInt(Integer::intValue).sum(), ancestors, recipe);
        }
    }

    private final Map<Item, Map<Aspect, Integer>> floors = new HashMap<>();
    private final Map<Item, Value> known = new HashMap<>();
    private final Set<Item> checked = new HashSet<>();
    private record Unpack(Item block, Item material, int count) {}
    private final Set<Unpack> unpacking = new HashSet<>();
    private final List<Rule> rules = new ArrayList<>();

    static void rebuild(MinecraftServer server) {
        var solver = new RecipeAspects();
        var registry = server.registryAccess();
        for (var recipe : server.getRecipeManager().getRecipes()) {
            try {
                solver.collect(recipe, registry);
            } catch (RuntimeException ex) {
                LOGGER.warn("Skipping unsupported recipe {} during aspect inference", recipe.getId(), ex);
            }
        }
        current = solver.solve();
        LOGGER.info("Inferred aspects for {} recipe outputs", current.entries.size());
    }

    private void seed(Item item) {
        if (checked.add(item)) {
            var stack = item.getDefaultInstance();
            var levels = Aspects.direct(stack);
            var minimum = Aspects.floors(stack);
            if (!minimum.isEmpty()) {
                if (levels.isEmpty()) floors.put(item, minimum);
                else minimum.forEach((a, n) -> levels.merge(a, n, Math::max));
            }
            if (!levels.isEmpty()) known.put(item, new Value(levels, Set.of(), null));
        }
    }

    // Vanilla adds Damage:0 even to brand-new tools, including fishing rods.
    private static boolean hasCustomData(ItemStack stack) {
        var tag = stack.getTag();
        return tag != null && !tag.isEmpty() && !(stack.isDamageableItem() && tag.size() == 1
                && tag.contains("Damage", net.minecraft.nbt.Tag.TAG_INT) && stack.getDamageValue() == 0);
    }

    private void collect(Recipe<?> recipe, RegistryAccess registry) {
        AspectRecipe view = AspectRecipe.read(recipe, registry);
        if (view != null) collect(recipe.getId(), view.result(), view.inputs());
    }

    private void collect(ResourceLocation id, ItemStack output, List<Ingredient> ingredients) {
        if (output.isEmpty() || output.is(Aspects.EXCLUDED) || hasCustomData(output)) return;
        // Index reverse recipes even when the loose material has an explicit value.
        if (output.getCount() > 1) indexUnpacking(ingredients, output);
        seed(output.getItem());
        if (known.containsKey(output.getItem())) return;
        var slots = new ArrayList<List<Input>>();
        for (Ingredient ingredient : ingredients) {
            if (ingredient.isEmpty()) continue;
            var options = new ArrayList<Input>();
            for (ItemStack stack : ingredient.getItems()) {
                if (stack.isEmpty() || hasCustomData(stack) || stack.is(output.getItem())) continue;
                Item item = stack.getItem();
                seed(item);
                Item returned = Items.AIR;
                if (stack.hasCraftingRemainingItem() && !stack.is(CONTENTS_ONLY)
                        && !BucketContents.milk(stack) && BucketContents.animal(stack) == null) {
                    returned = stack.getCraftingRemainingItem().getItem();
                    if (returned != Items.AIR) seed(returned);
                }
                options.add(new Input(item, returned, stack.getCount()));
            }
            if (options.isEmpty()) return;
            options.sort(Comparator.comparing(o -> ForgeRegistries.ITEMS.getKey(o.item).toString()));
            slots.add(options);
        }
        if (!slots.isEmpty()) rules.add(new Rule(id.toString(), output.getItem(), output.getCount(), slots));
    }

    private void indexUnpacking(List<Ingredient> ingredients, ItemStack output) {
        Ingredient single = null;
        for (Ingredient ingredient : ingredients) {
            if (ingredient.isEmpty()) continue;
            if (single != null) return;
            single = ingredient;
        }
        if (single == null) return;
        for (ItemStack stack : single.getItems()) {
            if (stack.getCount() == 1 && !hasCustomData(stack) && !stack.hasCraftingRemainingItem()) {
                unpacking.add(new Unpack(stack.getItem(), output.getItem(), output.getCount()));
            }
        }
    }

    enum Process { COMPRESSION, CRAFTING, REFINING }

    // The strongest contribution establishes quality. Additional material can
    // cross a threshold, but repeating a low-grade ingredient cannot scale it linearly.
    static int quality(int peak, long total, int outputCount, Process process) {
        if (peak <= 0) return 0;
        long unit = (long) peak * outputCount;
        int bonus = switch (process) {
            case COMPRESSION -> 0;
            case CRAFTING -> total >= 3 * unit ? 1 : 0;
            case REFINING -> total >= 3 * unit ? 2 : total >= 2 * unit ? 1 : 0;
        };
        return Math.min(Aspects.MAX_ITEM_LEVEL, peak + bonus);
    }

    static int halfForge(int level) {
        return level <= 1 ? level : level / 2;
    }

    private Value evaluate(Rule rule) {
        var peaks = new EnumMap<Aspect, Integer>(Aspect.class);
        Item material = null;
        boolean uniform = true;
        int units = 0;
        var totals = new EnumMap<Aspect, Long>(Aspect.class);
        var ancestors = new HashSet<Item>();
        for (var slot : rule.slots) {
            Value best = null;
            Input chosen = null;
            for (Input option : slot) {
                Value value = known.get(option.item);
                if (value == null || value.ancestors.contains(rule.output)) continue;
                if (option.returned != Items.AIR && !known.containsKey(option.returned)) continue;
                if (best == null || value.cost < best.cost) {
                    best = value;
                    chosen = option;
                }
            }
            if (chosen == null) return null;
            if (material == null) material = chosen.item;
            uniform &= material == chosen.item && chosen.returned == Items.AIR;
            units += chosen.count;
            ancestors.add(chosen.item);
            ancestors.addAll(best.ancestors);
            Value returned = known.get(chosen.returned);
            if (returned != null) {
                if (chosen.returned == rule.output || returned.ancestors.contains(rule.output)) return null;
                ancestors.add(chosen.returned);
                ancestors.addAll(returned.ancestors);
            }
            for (var entry : best.levels.entrySet()) {
                Aspect aspect = entry.getKey();
                int consumed = entry.getValue() - (returned == null ? 0 : returned.levels.getOrDefault(aspect, 0));
                if (consumed > 0) {
                    peaks.merge(aspect, consumed, Math::max);
                    totals.merge(aspect, (long) consumed * chosen.count, Long::sum);
                }
            }
        }
        if (totals.isEmpty()) return null;
        var levels = new EnumMap<Aspect, Integer>(Aspect.class);
        boolean reversible = uniform && rule.quantity == 1 && units > 1
                && unpacking.contains(new Unpack(rule.output, material, units));
        // Recipe tags belong to the stack's registry holder, not the Forge remapping delegate.
        var outputHolder = rule.output.getDefaultInstance().getItemHolder();
        Process process = reversible || outputHolder.is(COMPRESSION)
                ? Process.COMPRESSION
                : outputHolder.is(REFINED) ? Process.REFINING : Process.CRAFTING;
        totals.forEach((a, sum) -> levels.put(a, quality(peaks.get(a), sum, rule.quantity, process)));
        // Reduce only inherited Forge, before comparing recipes and applying explicit floors.
        if (levels.containsKey(Aspect.FORGE) && outputHolder.is(HALVE_RECIPE_FORGE)) {
            levels.put(Aspect.FORGE, halfForge(levels.get(Aspect.FORGE)));
        }
        floors.getOrDefault(rule.output, Map.of()).forEach((a, n) -> levels.merge(a, n, Math::max));
        return new Value(levels, ancestors, rule.id);
    }

    private Table solve() {
        rules.sort(Comparator.comparing(Rule::id));
        resolve();
        // A missing optional recipe must not prevent using the item as an ingredient.
        // Wait for normal recipes first so the floor alone never wins on cost.
        boolean added = false;
        for (var entry : floors.entrySet()) {
            if (!known.containsKey(entry.getKey())) {
                known.put(entry.getKey(), new Value(entry.getValue(), Set.of(), null));
                added = true;
            }
        }
        if (added) resolve();
        Map<Item, Map<Aspect, Integer>> inferred = new HashMap<>();
        known.forEach((item, value) -> {
            if (value.recipe != null || floors.containsKey(item)) inferred.put(item, Map.copyOf(value.levels));
        });
        return new Table(Map.copyOf(inferred));
    }

    private void resolve() {
        // Only replace an inferred value with a cheaper whole recipe. Never mix
        // independent minima across aspects, which could erase all components.
        for (int pass = 0; pass < 64; pass++) {
            boolean changed = false;
            for (Rule rule : rules) {
                Value candidate = evaluate(rule);
                if (candidate == null) continue;
                Value old = known.get(rule.output);
                if (old == null || old.recipe == null || candidate.cost < old.cost ||
                        (candidate.cost == old.cost && candidate.recipe.compareTo(old.recipe) <= 0
                                && !candidate.equals(old))) {
                    known.put(rule.output, candidate);
                    changed = true;
                }
            }
            if (!changed) break;
            if (pass == 63) LOGGER.warn("Stopped aspect inference after 64 passes");
        }
    }
}
