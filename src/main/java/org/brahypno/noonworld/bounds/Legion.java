package org.brahypno.noonworld.bounds;

import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.brahypno.noonworld.Noonworld;

public final class Legion {
    static final ResourceKey<Structure> FORT = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "legion_fort"));
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, Noonworld.MODID);
    public static final RegistryObject<Block> DEN_VEIL = BLOCKS.register("legion_den_veil",
            () -> new Block(BlockBehaviour.Properties.of().noCollission().noOcclusion().noLootTable()
                    .lightLevel(state -> 10).strength(.5F).sound(SoundType.AMETHYST)));
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Noonworld.MODID);
    private static final DeferredRegister<BannerPattern> FLAGS =
            DeferredRegister.create(Registries.BANNER_PATTERN, Noonworld.MODID);
    static final RegistryObject<Item> MUSKET = ITEMS.register("legion_musket",
            LegionMusket::new);
    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, Noonworld.MODID);
    static final RegistryObject<SimpleParticleType> FLASH = PARTICLES.register("musket_flash", () -> new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> SMOKE = PARTICLES.register("musket_smoke", () -> new SimpleParticleType(false));
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Noonworld.MODID);
    public static final RegistryObject<SimpleCraftingRecipeSerializer<PotionShotRecipe>> POTION_RECIPE =
            RECIPES.register("flint_potion_shot", () -> new SimpleCraftingRecipeSerializer<>(PotionShotRecipe::new));

    public enum Round {
        IRON("iron", Items.IRON_INGOT, 10, 40),
        COPPER("copper", Items.COPPER_INGOT, 8, 56),
        GOLD("gold", Items.GOLD_INGOT, 14, 24),
        AMETHYST("amethyst", Items.AMETHYST_SHARD, 11, 52),
        DIAMOND("diamond", Items.DIAMOND, 16, 56),
        NETHERITE("netherite", Items.NETHERITE_INGOT, 22, 48),
        FLINT("flint_potion", Items.FLINT, 5, 32);

        public final String id;
        public final Item material;
        final int damage;
        final int range;
        public final RegistryObject<Item> item;

        Round(String id, Item material, int damage, int range) {
            this.id = id;
            this.material = material;
            this.damage = damage;
            this.range = range;
            item = ITEMS.register(id + "_shot", () -> id.equals("flint_potion")
                    ? new PotionShotRecipe.Shot() : new Item(new Item.Properties()));
        }

        static Round find(ItemStack stack) {
            for (var round : values()) if (stack.is(round.item.get())) return round;
            return null;
        }
    }

    private static final UUID STEEL = UUID.fromString("05a01780-53db-4b24-a71a-23042574570e");

    private Legion() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        FLAGS.register("lionsmith", () -> new BannerPattern("noonworld:lion"));
        FLAGS.register(bus);
        Round.values(); // Populate the deferred item register before registry events fire.
        ITEMS.register(bus);
        PARTICLES.register(bus);
        RECIPES.register(bus);
    }

    static ItemStack steelSword() {
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.setHoverName(Component.translatable("item.noonworld.steel_sword"));
        // Explicit item NBT replaces the entire default modifier list, including attack speed.
        var hand = EquipmentSlot.MAINHAND;
        sword.getAttributeModifiers(hand).forEach((attribute, modifier) ->
                sword.addAttributeModifier(attribute, modifier, hand));
        sword.addAttributeModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                STEEL, "Legion steel", 2, AttributeModifier.Operation.ADDITION), hand);
        return sword;
    }
}
