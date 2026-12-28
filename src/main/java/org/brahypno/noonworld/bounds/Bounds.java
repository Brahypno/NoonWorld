package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.brahypno.noonworld.Noonworld;

public final class Bounds {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "bounds"));

    private static final ResourceKey<net.minecraft.world.level.biome.Biome> WHITE_FIELD =
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "white_field"));

    public static boolean whiteField(Level level, BlockPos pos) {
        return level.dimension() == LEVEL && level.getBiome(pos).is(WHITE_FIELD);
    }

    private Bounds() {}

    static boolean loaded(ServerLevel level, BlockPos p, int r) {
        for (int x = (p.getX() - r) >> 4; x <= (p.getX() + r) >> 4; x++)
            for (int z = (p.getZ() - r) >> 4; z <= (p.getZ() + r) >> 4; z++)
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return true;
    }

    // An explicit allowlist. Dream destinations never belong to the waking road network.
    public static boolean allowsRoad(ResourceKey<Level> dimension) {
        return dimension == Level.OVERWORLD || dimension == LEVEL;
    }
}
