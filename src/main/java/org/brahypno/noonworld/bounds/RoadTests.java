package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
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

    @GameTest(template = "empty")
    public static void doorPlane(GameTestHelper h) {
        for (var normal : new Direction[]{Direction.EAST, Direction.SOUTH}) {
            var axis = Vec3.atLowerCornerOf(normal.getNormal());
            var center = new Vec3(.5, 1, .5);
            var left = center.subtract(axis.scale(.2));
            var right = center.add(axis.scale(.2));
            h.assertTrue(BoundsRoad.crosses(BlockPos.ZERO, normal, left, right), "enter");
            h.assertTrue(BoundsRoad.crosses(BlockPos.ZERO, normal, right, left), "return");
            h.assertTrue(!BoundsRoad.crosses(BlockPos.ZERO, normal, center, right), "leave threshold");
            h.assertTrue(!BoundsRoad.crosses(BlockPos.ZERO, normal, left, left.subtract(axis)), "walk away");
            var sideways = new Vec3(axis.z * 2, 0, axis.x * 2);
            h.assertTrue(!BoundsRoad.crosses(BlockPos.ZERO, normal, left.add(sideways), right.add(sideways)), "beside");
            h.assertTrue(!BoundsRoad.crosses(BlockPos.ZERO, normal, left.add(0, 3, 0), right.add(0, 3, 0)), "above");
            h.assertTrue(!BoundsRoad.crosses(BlockPos.ZERO, normal, left.subtract(axis.scale(4)), right), "teleport");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void districtPools(GameTestHelper h) {
        var level = h.getLevel();
        var pools = level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        var random = net.minecraft.util.RandomSource.create(711812L);
        for (String name : new String[]{"north", "south", "east", "west",
                "north_east", "north_west", "south_east", "south_west"}) {
            var key = ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "market/" + name);
            var pool = pools.get(key);
            int expected = name.contains("_") ? 3 : 2;
            h.assertTrue(pool != null && pool.size() == expected, "choices " + name);
            var seen = new java.util.HashSet<String>();
            for (int i = 0; i < 64; i++) seen.add(pool.getRandomTemplate(random).toString());
            h.assertTrue(seen.size() == expected, "distinct variants " + name);
            for (var element : pool.getShuffledTemplates(random)) {
                var joints = element.getShuffledJigsawBlocks(level.getStructureManager(), BlockPos.ZERO,
                        net.minecraft.world.level.block.Rotation.NONE, random);
                h.assertTrue(joints.stream().filter(j -> key.toString().equals(j.nbt().getString("name"))).count() == 1,
                        "incoming connector " + name);
                h.assertTrue(joints.size() == (name.equals("north") || name.equals("south") ? 3 : 1),
                        "outgoing connections " + name);
            }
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
            var market = level.structureManager().getStructureWithPieceAt(stone,
                    ResourceKey.create(Registries.STRUCTURE,
                            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "crossroads_market")));
            h.assertTrue(market.isValid() && market.getPieces().size() == 9, "whole market generated");
            h.assertTrue(RoadPassage.clear(level, stone), "portal aperture");
            for (var piece : market.getPieces()) {
                var box = piece.getBoundingBox();
                h.assertTrue(box.minY() == stone.getY(), "level streets");
                h.assertTrue(box.minX() >= stone.getX() - 60 && box.maxX() <= stone.getX() + 60
                        && box.minZ() >= stone.getZ() - 60 && box.maxZ() <= stone.getZ() + 60, "market extent");
            }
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
