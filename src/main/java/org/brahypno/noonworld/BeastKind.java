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

enum BeastKind {
    BLACK_CAT(.6f,.7f,14,3,.32,0x232128,0xbad35d,"moon/4","moth/2","grail"),
    ROOT_MOLE(.65f,.49f,12,3,.26,0x423c40,0xb69779,"knock/2","scale"),
    STAR_NOSED_MOLE(.59f,.45f,10,2,.27,0x452e2b,0xed938f,"moon/4","knock/2"),
    FRUIT_BEAST(.7f,.73f,16,3,.29,0x854a36,0xe9c586,"nectar/2","grail"),
    ROOT_HUNTER(1.23f,1.12f,46,8,.32,0x352e26,0x937552,"edge/4","moon","scale/2");

    final float width,height;
    final int health,damage,base,spots;
    final double speed;
    final String[] aspects;
    RegistryObject<EntityType<WoodBeast>> type;

    BeastKind(float width,float height,int hp,int damage,double speed,int base,int spots,String... aspects) {
        this.width=width;
        this.height=height;
        this.health=hp;
        this.damage=damage;
        this.speed=speed;
        this.base=base;
        this.spots=spots;
        this.aspects=aspects;
    }

    String id() { return name().toLowerCase(Locale.ROOT); }
    boolean mole() { return this==ROOT_MOLE || this==STAR_NOSED_MOLE; }

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        var types=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Noonworld.MODID);
        for (var k:values()) {
            k.type=types.register(k.id(),()->EntityType.Builder.<WoodBeast>of(
                    (type,level)->new WoodBeast(type,level,k),k==ROOT_HUNTER?MobCategory.MONSTER:MobCategory.CREATURE)
                    .sized(k.width,k.height).clientTrackingRange(9).build(Noonworld.MODID+":"+k.id()));
            items.register(k.id()+"_spawn_egg",()->new ForgeSpawnEggItem(k.type,k.base,k.spots,new Item.Properties()));
        }
        types.register(bus);
        bus.addListener(BeastKind::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        for (var k:values()) event.put(k.type.get(),WoodBeast.createMobAttributes()
                .add(Attributes.MAX_HEALTH,k.health).add(Attributes.ATTACK_DAMAGE,k.damage)
                .add(Attributes.MOVEMENT_SPEED,k.speed).add(Attributes.FOLLOW_RANGE,24).build());
    }
}
