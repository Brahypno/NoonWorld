package org.brahypno.noonworld;

import java.util.ArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class SoulDiscoveries {
    private static final String STARTED = "soulStarterGranted";

    // Vanilla advancement icons require item stacks. These have no recipes or creative tab.
    static void registerIcons(IEventBus bus) {
        var icons = DeferredRegister.create(ForgeRegistries.ITEMS, Noonworld.MODID);
        for (Soul soul : Soul.values())
            icons.register("soul_" + soul.id, () -> new Item(new Item.Properties()));
        icons.register(bus);
    }

    static Soul takeStarter(Player player) {
        var base = Aspects.base(player);
        if (base.getBoolean(STARTED)) return null;
        var choices = new ArrayList<Soul>();
        for (Soul soul : Soul.values()) {
            if (soul != Soul.HEALTH && soul.state(player).owned() == 0) choices.add(soul);
        }
        base.putBoolean(STARTED, true);
        Aspects.store(player, base);
        return choices.isEmpty() ? null : choices.get(player.getRandom().nextInt(choices.size()));
    }

    static void login(ServerPlayer player) {
        for (Soul soul : Soul.values()) {
            if (soul.state(player).owned() > 0) award(player, soul);
        }
        Soul starter = takeStarter(player);
        if (starter != null) starter.set(player, 1, 0, 0);
        else Noonworld.sync(player);
    }

    static void award(ServerPlayer player, Soul soul) {
        var id = ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "souls/" + soul.id);
        var advancement = player.server.getAdvancements().getAdvancement(id);
        if (advancement != null && !player.getAdvancements().getOrStartProgress(advancement).isDone())
            player.getAdvancements().award(advancement, "discover");
    }
}
