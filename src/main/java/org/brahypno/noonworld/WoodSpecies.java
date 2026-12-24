package org.brahypno.noonworld;

import java.util.Locale;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

enum WoodSpecies {
    SPOTTED(.58f, 10, 20, 60, 0xd5cabb, 0x593f35, 4, 0, "moth/2"),
    SILK(1.48f, 3, 6, 16, 0xeee8d6, 0x342c36, 10, 0, "moth/4", "knock/2"),
    RIPPLE(.92f, 6, 12, 48, 0x203856, 0x8ce2d6, 6, 0, "moon/4", "moth/2"),
    PIERCER(2.1f, 2, 4, 4, 0x8f2331, 0xe86747, 22, 6, "moth/5", "knock/3", "edge/3"),
    BELL(.68f, 6, 11, 42, 0xcfcab8, 0xe8bd69, 6, 2, "nectar/2", "moth"),
    MARROW(1.15f, 3, 7, 16, 0x39292c, 0xb45232, 14, 4, "knock/3", "nectar/2"),
    MOSS(.83f, 4, 8, 24, 0x224645, 0xbd8e45, 8, 3, "moon", "nectar/2"),
    LITTER(.72f, 5, 10, 60, 0x593442, 0xb88278, 4, 1, "moth"),
    MUD(1.12f, 5, 10, 38, 0x712132, 0xecada3, 10, 3, "moon/4", "knock"),
    PITH(1.65f, 2, 4, 16, 0x9d4534, 0x31232b, 12, 3, "knock/2", "moth/2"),
    SAW(4.4f, 1, 1, 3, 0x382726, 0xb88560, 40, 9, "knock/5", "edge/4", "moth/2");

    final float size;
    final int min, max, weight;
    final int primary, secondary;
    final int health, damage;
    final String[] aspects;
    RegistryObject<EntityType<WoodInsect>> type;
    RegistryObject<Item> egg;
    RegistryObject<Item> body;

    WoodSpecies(float size, int min, int max, int weight, int primary, int secondary,
                int health, int damage, String... aspects) {
        this.health = health;
        this.damage = damage;
        this.aspects = aspects;
        this.size = size;
        this.min = min;
        this.max = max;
        this.weight = weight;
        this.primary = primary;
        this.secondary = secondary;
    }

    boolean bee() { return this == BELL || this == MARROW || this == MOSS; }
    boolean hostile() { return this == PIERCER || this == MUD || this == SAW; }
    WoodSpecies adult() {
        return switch (this) {
            case LITTER -> SPOTTED;
            case MUD -> RIPPLE;
            case PITH -> SILK;
            case SAW -> PIERCER;
            default -> null;
        };
    }
    boolean worm() { return adult() != null; }
    String id() {
        return name().toLowerCase(Locale.ROOT) + (worm() ? "_worm" : bee() ? "_bee" : "_moth");
    }

    boolean accepts(Block flower) {
        if (worm() || this == PIERCER) return false;
        if (flower == WoodBlocks.DARK_FRUIT.get()) return true;
        if (flower == WoodBlocks.BELL_BLOOM.get()) return this == SPOTTED || this == SILK || this == BELL;
        if (flower == WoodBlocks.WATER_CUP.get()) return this == RIPPLE || this == MOSS || this == SPOTTED;
        return (this == SPOTTED || this == MARROW) &&
                (flower == WoodBlocks.MARROW_CUP.get() || flower == WoodBlocks.STAR_BLOOM.get());
    }

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        var types = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Noonworld.MODID);
        for (var species : values()) {
            String name = species.id();
            if (species.worm()) species.body=items.register(name,()->new Item(new Item.Properties()));
            species.type = types.register(name, () -> EntityType.Builder.<WoodInsect>of(
                    (type, level) -> new WoodInsect(type, level, species), MobCategory.AMBIENT)
                    .sized(Math.min(species == SAW ? 1.55f : .94f, species.size * .65f), Math.min(.86f, species.size * .48f))
                    .clientTrackingRange(8).build(Noonworld.MODID + ":" + name));
            species.egg = items.register(name + "_spawn_egg", () -> new ForgeSpawnEggItem(
                    species.type, species.primary, species.secondary, new Item.Properties()));
        }
        types.register(bus);
        bus.addListener(WoodSpecies::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        for (var species : values()) {
            event.put(species.type.get(), WoodInsect.createMobAttributes()
                    .add(Attributes.MAX_HEALTH, species.health)
                    .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.FLYING_SPEED, .42)
                    .add(Attributes.MOVEMENT_SPEED, .23).add(Attributes.ATTACK_DAMAGE, species.damage).build());
        }
    }
}
