package org.brahypno.noonworld.bounds;

import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.brahypno.noonworld.Noonworld;

public final class Legion {
    static final ResourceKey<Structure> FORT = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "legion_fort"));
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Noonworld.MODID);
    private static final DeferredRegister<BannerPattern> FLAGS =
            DeferredRegister.create(Registries.BANNER_PATTERN, Noonworld.MODID);
    static final RegistryObject<Item> MUSKET = ITEMS.register("legion_musket",
            LegionMusket::new);
    public static final RegistryObject<Item> IRON = shot("iron");
    public static final RegistryObject<Item> COPPER = shot("copper");
    public static final RegistryObject<Item> GOLD = shot("gold");

    private static RegistryObject<Item> shot(String metal) {
        return ITEMS.register(metal + "_shot", () -> new Item(new Item.Properties()));
    }

    private static final UUID STEEL = UUID.fromString("05a01780-53db-4b24-a71a-23042574570e");

    private Legion() {}

    public static void register(IEventBus bus) {
        FLAGS.register("lionsmith", () -> new BannerPattern("noonworld:lion"));
        FLAGS.register(bus);
        ITEMS.register(bus);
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
