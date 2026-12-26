package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.brahypno.noonworld.Noonworld;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class WaystationTests {
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void waystations(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(Bounds.LEVEL);
        int x = 32;
        for (String name : new String[]{"lost_inn", "nameless_arch", "mountain_passage",
                "broken_bridge", "unnamed_cemetery", "solitary_light", "crossroads_market"}) {
            var template = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath("noonworld", name))
                    .orElseThrow();
            var pos = new BlockPos(x, 210, 0);
            for (Rotation rot : Rotation.values()) {
                var settings = new StructurePlaceSettings().setRotation(rot);
                var stones = template.filterBlocks(pos, settings, Blocks.LODESTONE);
                h.assertTrue(stones.size() == 1, "threshold " + name + rot);
                var center = stones.get(0).pos();
                h.assertTrue(template.filterBlocks(pos, settings, Blocks.CHISELED_STONE_BRICKS)
                        .stream().anyMatch(block -> block.pos().equals(center.above(5))), "lintel " + name + rot);
            }
            // Never place fixtures outside the dedicated test world in a developer save.
            if (!(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) continue;
            h.assertTrue(template.placeInWorld(level, pos, pos, new StructurePlaceSettings(), level.random, 2), name);
            if (name.equals("crossroads_market")) {
                var residents = level.getEntitiesOfClass(Villager.class, new AABB(pos).expandTowards(21, 6, 17));
                h.assertTrue(residents.size() == 2, "both merchants");
                for (var villager : residents) {
                    h.assertTrue(villager.getOffers().size() >= 3 && !villager.getOffers().get(0).getResult().isEmpty(),
                            "stock " + villager.getTags());
                }
            }
            x += 32;
        }
        h.succeed();
    }
}
