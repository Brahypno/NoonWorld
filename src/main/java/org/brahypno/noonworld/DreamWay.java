package org.brahypno.noonworld;

import java.util.Arrays;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** One entry per shared dimension. Coordinates use the 1920 x 1080 map. */
public enum DreamWay {
    WOOD("wood", 1419, 912, Soul.CHOR),
    WHITE("white", 753, 776, Soul.HEALTH);

    public final ResourceKey<Level> dimension;
    public final Soul price;
    final int x, y;
    final Component label;
    final ResourceLocation icon, grayIcon, map;

    DreamWay(String id, int x, int y, Soul price) {
        dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, id));
        this.price = price;
        this.x = x;
        this.y = y;
        label = Component.translatableWithFallback("gui.noonworld." + id, id);
        icon = texture("soul/" + price.id);
        grayIcon = texture("soul/" + price.id + "_gray");
        map = texture("mansus_" + id);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "textures/gui/" + name + ".png");
    }

    public static DreamWay find(ResourceKey<Level> key) {
        return Arrays.stream(values()).filter(route -> route.dimension.equals(key)).findFirst().orElse(null);
    }
}
