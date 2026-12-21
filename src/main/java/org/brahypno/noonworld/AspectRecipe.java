package org.brahypno.noonworld;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/** Fixed item transformations only. Optional mods are never linked on an unmodded server. */
record AspectRecipe(ItemStack result, List<Ingredient> inputs) {
    static AspectRecipe read(Recipe<?> recipe, RegistryAccess registry) {
        try {
            String type = BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer()).toString();
            return switch (type) {
                case "malum:spirit_infusion", "malum:runeworking", "malum:spirit_focusing",
                        "malum:spirit_transmutation", "malum:favor_of_the_void" -> malum(recipe, type);
                case "wizards_reborn:arcane_workbench", "wizards_reborn:arcane_iterator",
                        "wizards_reborn:wissen_crystallizer", "wizards_reborn:crystal_infusion",
                        "wizards_reborn:jeweler_table", "eidolon:worktable", "eidolon:crucible",
                        "touhou_little_maid:altar_crafting", "graveyard:ossuary_carving",
                        "crockpot:explosion_crafting", "sophisticatedcore:upgrade_next_tier" ->
                        standard(recipe, registry);
                case "wizards_reborn:mortar", "wizards_reborn:arcanum_dust_transmutation",
                        "youkaishomecoming:unordered_cooking" -> {
                    List<Ingredient> slots = new ArrayList<>();
                    add(slots, call(recipe, "getInput"));
                    yield new AspectRecipe(recipe.getResultItem(registry), slots);
                }
                case "embers:alchemy" -> {
                    List<Ingredient> slots = new ArrayList<>();
                    add(slots, call(recipe, "getCenterInput"));
                    add(slots, call(recipe, "getInputs"));
                    yield new AspectRecipe(recipe.getResultItem(registry), slots);
                }
                case "farmersdelight:cutting" -> {
                    // Only the guaranteed primary cut. Neither knife nor random by-products are inputs.
                    Object first = ((List<?>) call(recipe, "getRollableResults")).get(0);
                    yield ((Number) call(first, "getChance")).floatValue() == 1.0F
                            ? new AspectRecipe((ItemStack) call(first, "getStack"), recipe.getIngredients()) : null;
                }
                default -> recipe.isSpecial() ? null : standard(recipe, registry);
            };
        } catch (ReflectiveOperationException | ClassCastException e) {
            LogUtils.getLogger().debug("Unsupported optional recipe layout {}", recipe.getId(), e);
            return null;
        }
    }

    private static AspectRecipe standard(Recipe<?> recipe, RegistryAccess registry) {
        return new AspectRecipe(recipe.getResultItem(registry), recipe.getIngredients());
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        return owner.getClass().getField(name).get(owner);
    }

    private static Object call(Object owner, String name) throws ReflectiveOperationException {
        return owner.getClass().getMethod(name).invoke(owner);
    }

    private static void add(List<Ingredient> slots, Object value) {
        if (value instanceof List<?> list) {
            for (Object element : list) slots.add((Ingredient) element);
        } else {
            slots.add((Ingredient) value);
        }
    }

    static Ingredient counted(Ingredient input, int count) {
        if (count < 1 || input.getItems().length == 0) throw new IllegalArgumentException("Missing counted input");
        return Ingredient.of(Arrays.stream(input.getItems()).map(stack -> stack.copyWithCount(count)));
    }

    private static Ingredient counted(Object value) throws ReflectiveOperationException {
        return counted((Ingredient) field(value, "ingredient"), (int) field(value, "count"));
    }

    private static AspectRecipe malum(Recipe<?> recipe, String type) throws ReflectiveOperationException {
        List<Ingredient> slots = new ArrayList<>();
        switch (type) {
            case "malum:runeworking" -> {
                slots.add(counted(field(recipe, "primaryInput")));
                slots.add(counted(field(recipe, "secondaryInput")));
            }
            case "malum:spirit_infusion" -> {
                // Malum defaults useNbtFromInput to true even for plain materials.
                // The solver checks actual stack data, including each candidate input.
                slots.add(counted(field(recipe, "input")));
                for (Object extra : (List<?>) field(recipe, "extraItems")) slots.add(counted(extra));
            }
            case "malum:spirit_transmutation" -> add(slots, field(recipe, "ingredient"));
            case "malum:spirit_focusing" -> {
                // A reusable impetus loses durability, not the whole item.
                if ((int) field(recipe, "durabilityCost") == 0) add(slots, field(recipe, "input"));
            }
            default -> add(slots, field(recipe, "input"));
        }
        if (type.equals("malum:spirit_infusion") || type.equals("malum:spirit_focusing")) {
            for (Object spirit : (List<?>) field(recipe, "spirits")) {
                ItemStack stack = (ItemStack) call(spirit, "getStack");
                if (stack.isEmpty()) return null;
                slots.add(counted(Ingredient.of(stack), (int) field(spirit, "count")));
            }
        }
        return new AspectRecipe((ItemStack) field(recipe, "output"), slots);
    }
}
