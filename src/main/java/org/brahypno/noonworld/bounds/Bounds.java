package org.brahypno.noonworld.bounds;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.brahypno.noonworld.Noonworld;

public final class Bounds {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "bounds"));

    private Bounds() {}

    // An explicit allowlist. Dream destinations never belong to the waking road network.
    public static boolean allowsRoad(ResourceKey<Level> dimension) {
        return dimension == Level.OVERWORLD || dimension == LEVEL;
    }
}
