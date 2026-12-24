package org.brahypno.noonworld;

import java.util.Locale;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

enum HuskKind {
    VINE(0.72f,2f,32,6,.31,0x42352a,0x9eaa53,"nectar/2","knock/2"),
    BUTTRESS(1.05f,2.4f,56,9,.31,0x382322,0xc89467,"scale/4","knock/2"),
    MIRE(0.78f,1.96f,36,5,.31,0x193636,0x68b497,"moon/3","nectar/2"),
    SPLINTER(0.73f,2.06f,40,6,.31,0x262430,0xcd6243,"edge/4","scale/2");

    final float width,height;
    final int health,damage,base,spots;
    final double speed;
    final String[] aspects;
    RegistryObject<EntityType<SproutingHusk>> type;

    HuskKind(float width,float height,int hp,int damage,double speed,int base,int spots,String... aspects) {
        this.width=width;
        this.height=height;
        this.health=hp;
        this.damage=damage;
        this.speed=speed;
        this.base=base;
        this.spots=spots;
        this.aspects=aspects;
    }

    String id() { return name().toLowerCase(Locale.ROOT)+"_husk"; }


    static void register(IEventBus bus, DeferredRegister<Item> items) {
        var types=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Noonworld.MODID);
        for (var k:values()) {
            k.type=types.register(k.id(),()->EntityType.Builder.<SproutingHusk>of(
                    (type,level)->new SproutingHusk(type,level,k),MobCategory.MONSTER)
                    .sized(k.width,k.height).clientTrackingRange(9).build(Noonworld.MODID+":"+k.id()));
            items.register(k.id()+"_spawn_egg",()->new ForgeSpawnEggItem(k.type,k.base,k.spots,new Item.Properties()));
        }
        types.register(bus);
        bus.addListener(HuskKind::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        for (var k:values()) event.put(k.type.get(),SproutingHusk.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH,k.health).add(Attributes.ATTACK_DAMAGE,k.damage)
                .add(Attributes.MOVEMENT_SPEED,k.speed).add(Attributes.FOLLOW_RANGE,24).build());
    }
}
