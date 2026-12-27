package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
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
                "broken_bridge", "unnamed_cemetery", "solitary_light", "fallen_arch", "bare_pillars",
                "bounds_inn", "bounds_passage", "bounds_wharf", "grey_crypt", "crossroads_market"}) {
            var template = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath("noonworld", name))
                    .orElseThrow();
            var pos = new BlockPos(x, 210, 0);
            for (Rotation rot : Rotation.values()) {
                var settings = new StructurePlaceSettings().setRotation(rot);
                var stones = template.filterBlocks(pos, settings, Blocks.LODESTONE);
                h.assertTrue(stones.size() == 1, "threshold " + name + rot);
                var center = stones.get(0).pos();
                if (name.equals("crossroads_market")) {
                    h.assertTrue(template.getSize().getX() == 41 && template.getSize().getZ() == 41, "market square");
                    h.assertTrue(template.filterBlocks(pos, settings, Blocks.JIGSAW).size() == 4, "four streets");
                    h.assertTrue(template.filterBlocks(pos, settings, Blocks.LIGHTNING_ROD).size() >= 6,
                            "two clock towers and their turrets");
                }
                if (name.equals("broken_bridge")) {
                    h.assertTrue(center.equals(pos.offset(BridgeRoad.PIVOT.rotate(rot))), "rotated bridge seam");
                    continue;
                }
                if (name.equals("crossroads_market")) continue;
                var marker = switch (name) {
                    case "lost_inn", "bounds_inn" -> Blocks.STRIPPED_SPRUCE_LOG;
                    case "mountain_passage", "bounds_passage" -> Blocks.POLISHED_BASALT;
                    case "solitary_light", "bounds_wharf" -> Blocks.DARK_OAK_LOG;
                    case "unnamed_cemetery", "grey_crypt" -> Blocks.MOSSY_STONE_BRICKS;
                    default -> Blocks.CHISELED_STONE_BRICKS;
                };
                for (int sign : new int[]{-2, 2}) {
                    var post = center.above().relative(rot.rotate(net.minecraft.core.Direction.EAST), sign);
                    h.assertTrue(template.filterBlocks(pos, settings, marker)
                            .stream().anyMatch(block -> block.pos().equals(post)), "posts " + name + rot);
                }
            }
            // Never place fixtures outside the dedicated test world in a developer save.
            if (!(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) continue;
            h.assertTrue(template.placeInWorld(level, pos, pos, new StructurePlaceSettings(), level.random, 2), name);
            if (!name.equals("broken_bridge") && !name.equals("crossroads_market")) {
                var stone = template.filterBlocks(pos, new StructurePlaceSettings(), Blocks.LODESTONE).get(0).pos();
                h.assertTrue(RoadPassage.clear(level, stone), "walkable " + name);
                var kind = Way.at(level, stone);
                h.assertTrue(kind.immersive == (kind != Way.PIER && kind != Way.CRYPT), "transport " + name);
                h.assertTrue(!BoundsRoad.entrance(level, stone), "copies inactive " + name);
                var post = stone.above().east(2);
                var intact = level.getBlockState(post);
                level.removeBlock(post, false);
                h.assertTrue(Way.at(level, stone) == kind && RoadPassage.clear(level, stone)
                        && RoadPassage.normal(level, stone) == net.minecraft.core.Direction.SOUTH,
                        "single surviving post " + name);
                level.setBlockAndUpdate(post, intact);
            }
            if (name.equals("crossroads_market")) {
                var area = new AABB(pos).expandTowards(40, 6, 40);
                var guards = level.getEntitiesOfClass(MarketGuard.class, area);
                h.assertTrue(guards.size() == 2, "two central posts");
                h.assertTrue(guards.stream().filter(g -> g.getTags().contains(MarketGuard.ESCORT)).count() == 1,
                        "one caravan escort");
                h.assertTrue(guards.stream().allMatch(g -> g.getMainHandItem().is(Items.IRON_SWORD)), "armed");
                var residents = level.getEntitiesOfClass(Villager.class, area);
                h.assertTrue(residents.size() == 4, "four market stallholders");
                for (var villager : residents) {
                    h.assertTrue(villager.getOffers().size() >= 3 && !villager.getOffers().get(0).getResult().isEmpty(),
                            "stock " + villager.getTags());
                }
                // Exercise the vanilla panic path with the actual stallholders.
                // Supply only the sleep memory and proximity, never a prebuilt golem.
                var center = pos.offset(20, 1, 20);
                long now = level.getGameTime();
                for (int i = 0; i < 3; i++) {
                    var v = residents.get(i);
                    h.assertTrue(!v.wantsToSpawnGolem(now), "not rested on arrival");
                    v.moveTo(center.getX() + .5, center.getY(), center.getZ() + i + 1.5);
                    v.getBrain().setMemory(MemoryModuleType.LAST_SLEPT, now);
                    h.assertTrue(v.wantsToSpawnGolem(now), "eligible after rest");
                }
                var caller = residents.get(0);
                caller.spawnGolemIfNeeded(level, now, 5);
                h.assertTrue(level.getEntitiesOfClass(IronGolem.class, area).isEmpty(), "three cannot gossip-summon");
                for (int i = 0; i < 8 && caller.wantsToSpawnGolem(now); i++) caller.spawnGolemIfNeeded(level, now, 3);
                h.assertTrue(level.getEntitiesOfClass(IronGolem.class, area).size() == 1, "one vanilla golem");
                h.assertTrue(!caller.wantsToSpawnGolem(now), "recent golem suppresses repeat summons");
            }
            x += 32;
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void unsupportedRoadbeds(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(Bounds.LEVEL);
        if (!(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) {
            h.succeed();
            return;
        }
        var floors = new java.util.ArrayList<BlockPos>();
        int x = 64;
        for (String name : new String[]{"bounds_inn", "bounds_passage", "bounds_wharf", "grey_crypt"}) {
            var template = level.getStructureManager().get(BoundsData.id(name)).orElseThrow();
            for (var rot : Rotation.values()) {
                var pos = new BlockPos(x, 246, 48);
                var settings = new StructurePlaceSettings().setRotation(rot);
                var stone = template.filterBlocks(pos, settings, Blocks.LODESTONE).get(0).pos();
                var outward = rot.rotate(net.minecraft.core.Direction.SOUTH);
                h.assertTrue(template.placeInWorld(level, pos, pos, settings, level.random, 2), name);
                h.assertTrue(RoadPassage.normal(level, stone) == outward, "facing " + name + rot);
                for (int i = 0; i <= 8; i++) {
                    var step = stone.relative(outward, i);
                    floors.add(step);
                    level.scheduleTick(step, level.getBlockState(step).getBlock(), 1);
                }
                x += 24;
            }
        }
        h.runAfterDelay(12, () -> {
            for (var cell : floors) {
                var state = level.getBlockState(cell);
                h.assertTrue(state.isFaceSturdy(level, cell, net.minecraft.core.Direction.UP)
                        && !(state.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)
                        && level.isEmptyBlock(cell.above()) && level.isEmptyBlock(cell.above(2)), "gap at " + cell);
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void relief(GameTestHelper h) {
        var post = new BlockPos(25, 65, 31);
        var guest = java.util.UUID.randomUUID();
        var job = new net.minecraft.nbt.CompoundTag();
        job.putLong("Post", post.asLong());
        job.putLong("Due", 24000);
        job.putBoolean("Escort", true);
        job.putUUID("MarketGuest", guest);
        job.putInt("NextVisit", 3210);
        var entries = new net.minecraft.nbt.ListTag();
        entries.add(job);
        var root = new net.minecraft.nbt.CompoundTag();
        root.put("Vacancies", entries);
        var roster = MarketRoster.load(root);
        roster.fill(h.getLevel(), 23999);
        var saved = roster.save(new net.minecraft.nbt.CompoundTag());
        h.assertTrue(saved.equals(root), "vacancy and visitor retained until shift change");
        var relief = h.spawn(MarketGuard.TYPE.get(), 1, 1, 1);
        relief.resumeDuty(job);
        var duty = new net.minecraft.nbt.CompoundTag();
        relief.saveDuty(duty);
        h.assertTrue(guest.equals(duty.getUUID("MarketGuest")) && duty.getInt("NextVisit") == 3210,
                "escort replacement keeps guest and remaining interval");
        relief.discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void watch(GameTestHelper h) {
        var guard = h.spawn(MarketGuard.TYPE.get(), 1, 1, 1);
        var trader = h.spawn(EntityType.WANDERING_TRADER, 1, 1, 2);
        var player = h.makeMockSurvivalPlayer();
        player.moveTo(guard.getX() + 1, guard.getY(), guard.getZ());
        h.assertTrue(!trader.getOffers().isEmpty(), "vanilla wandering trades");
        h.assertTrue(guard.getTarget() == null, "peaceful by default");
        trader.hurt(player.damageSources().playerAttack(player), 1);
        h.assertTrue(guard.getTarget() == player, "defends a trader against the aggressor");
        guard.setTarget(null);
        var golem = h.spawn(EntityType.IRON_GOLEM, 2, 1, 2);
        guard.hurt(golem.damageSources().mobAttack(golem), 1);
        h.assertTrue(guard.getTarget() == null, "no feud with village defenders");
        var husk = h.spawn(EntityType.HUSK, 2, 1, 1);
        float before = husk.getHealth();
        h.assertTrue(guard.doHurtTarget(husk) && husk.getHealth() < before, "melee deals damage");
        for (var e : java.util.List.of(guard, trader, golem, husk)) e.discard();
        h.succeed();
    }
}
