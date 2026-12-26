package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.brahypno.noonworld.Noonworld;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class RoadTests {
    @GameTest(template = "empty")
    public static void distance(GameTestHelper h) {
        var near = new BlockPos(100, 0, 100);
        var far = new BlockPos(-100000, 80, 20);
        h.assertTrue(Math.abs(BoundsRoad.chance(near) - .01) < .001, "near origin");
        h.assertTrue(Math.abs(BoundsRoad.chance(far) - .99) < .001, "far from origin");
        h.assertTrue(BoundsRoad.chance(far) == BoundsRoad.chance(new BlockPos(0, 0, 100000)), "square");
        for (int i = 0; i < 100; i++) {
            h.assertTrue(BoundsRoad.active(i, near, 3), "border");
            h.assertTrue(!BoundsRoad.active(i, far, -1), "outside");
            h.assertTrue(BoundsRoad.active(i, near, 400) == BoundsRoad.active(i, near.above(), 400), "stable");
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void destination(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(Bounds.LEVEL);
        if (level.getServer() instanceof GameTestServer) {
            var stone = BoundsRoad.market(level, BlockPos.ZERO);
            h.assertTrue(stone != null, "locate a generated market and identify its arch");
            h.assertTrue(stone.above().equals(BoundsRoad.landing(level, stone)), "market landing");
            // Exercise the installed bridge on real server levels without requiring a client.
            if (net.minecraftforge.fml.ModList.get().isLoaded("immersive_portals")) {
                var source = new BlockPos(16, 260, 16);
                var pair = ImmersiveRoad.spawn(java.util.UUID.randomUUID(), h.getLevel(), source,
                        net.minecraft.core.Direction.SOUTH, level, stone, RoadPassage.normal(level, stone));
                h.assertTrue(pair != null, "both portals spawned");
                try {
                    h.assertTrue(pair.entrance().level() == h.getLevel() && pair.exit().level() == level, "endpoints");
                    h.assertTrue(pair.exit().getTags().contains(RoadPassage.TAG), "transient reverse");
                } finally {
                    pair.close();
                }
                h.assertTrue(pair.entrance().isRemoved() && pair.exit().isRemoved(), "both portals discarded");
            }
            var pos = new BlockPos(15, 280, 15);
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            h.assertTrue(pos.above().equals(BoundsRoad.landing(level, pos)), "walkable");
            level.setBlockAndUpdate(pos.above(2), Blocks.STONE.defaultBlockState());
            h.assertTrue(BoundsRoad.landing(level, pos) == null, "blocked head");
            level.removeBlock(pos.above(2), false);
            level.setBlockAndUpdate(pos, Blocks.MAGMA_BLOCK.defaultBlockState());
            h.assertTrue(BoundsRoad.landing(level, pos) == null, "hazard");
        }
        h.succeed();
    }
}
