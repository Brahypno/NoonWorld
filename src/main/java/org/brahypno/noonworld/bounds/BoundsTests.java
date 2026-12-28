package org.brahypno.noonworld.bounds;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.brahypno.noonworld.Noonworld;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class BoundsTests {
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void coastAndInterior(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(Bounds.LEVEL);
        h.assertTrue(level != null, "missing Bounds dimension");
        var names = new HashSet<String>();
        for (int x = -1024; x <= 1024; x += 64) {
            for (int z = -1024; z <= 1024; z += 64) {
                var key = level.getNoiseBiome(x, 16, z).unwrapKey().orElseThrow().location();
                h.assertTrue(key.getNamespace().equals(Noonworld.MODID), "foreign biome " + key);
                names.add(key.getPath());
            }
        }
        h.assertTrue(names.equals(Set.of("grey_bounds", "white_field", "dry_bounds", "boundary_thicket",
                "nameless_sea", "elder_heights", "rift_waste")), "sampled " + names);
        var chunk = level.getChunk(0, 0);
        h.assertTrue(!chunk.getBlockState(net.minecraft.core.BlockPos.ZERO.below(64)).isAir(), "missing floor");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void wakingOnly(GameTestHelper h) {
        h.assertTrue(Bounds.allowsRoad(Level.OVERWORLD) && Bounds.allowsRoad(Bounds.LEVEL), "waking endpoints");
        var wood = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("noonworld", "wood"));
        h.assertTrue(!Bounds.allowsRoad(wood) && !Bounds.allowsRoad(Level.NETHER)
                && !Bounds.allowsRoad(Level.END), "deny other dimensions");
        h.succeed();
    }
}
