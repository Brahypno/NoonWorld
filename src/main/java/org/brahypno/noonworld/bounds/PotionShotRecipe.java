package org.brahypno.noonworld.bounds;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

public final class PotionShotRecipe extends CustomRecipe {
    PotionShotRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        if (!canCraftInDimensions(grid.getWidth(), grid.getHeight())) return false;
        int flint = 0;
        int potions = 0;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            var stack = grid.getItem(i);
            if (stack.is(Items.FLINT)) flint++;
            else if (stack.is(Items.SPLASH_POTION)) potions++;
            else if (!stack.isEmpty()) return false;
        }
        return flint == 8 && potions == 1;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, net.minecraft.core.RegistryAccess access) {
        for (int i = 0; i < grid.getContainerSize(); i++) {
            var bottle = grid.getItem(i);
            if (!bottle.is(Items.SPLASH_POTION)) continue;
            var result = new ItemStack(Legion.Round.FLINT.item.get(), 8);
            var data = bottle.getTag();
            if (data != null) {
                for (String key : List.of(PotionUtils.TAG_POTION, PotionUtils.TAG_CUSTOM_POTION_COLOR,
                        PotionUtils.TAG_CUSTOM_POTION_EFFECTS)) {
                    var value = data.get(key);
                    if (value != null) result.getOrCreateTag().put(key, value.copy());
                }
            }
            return result;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        var remaining = NonNullList.withSize(grid.getContainerSize(), ItemStack.EMPTY);
        for (int i = 0; i < grid.getContainerSize(); i++)
            if (grid.getItem(i).is(Items.SPLASH_POTION)) remaining.set(i, new ItemStack(Items.GLASS_BOTTLE));
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Legion.POTION_RECIPE.get();
    }

    static final class Shot extends Item {
        Shot() {
            super(new Properties());
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
            PotionUtils.addPotionTooltip(stack, lines, 1);
        }
    }

    // Reuse vanilla splash radius, falloff, instant effects and water handling at the hit point.
    static final class Splash extends ThrownPotion {
        Splash(LivingEntity shooter, ItemStack round, HitResult impact) {
            super(shooter.level(), shooter);
            var potion = new ItemStack(Items.SPLASH_POTION);
            if (round.hasTag()) potion.setTag(round.getTag().copy());
            setItem(potion);
            setPos(impact.getLocation());
        }

        void burst(HitResult impact) {
            onHit(impact);
        }
    }
}
