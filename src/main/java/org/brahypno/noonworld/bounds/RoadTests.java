package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.brahypno.noonworld.Noonworld;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class RoadTests {
    @GameTest(template = "empty")
    public static void seaChannel(GameTestHelper h) {
        var pier = new BlockPos(36, 244, 210);
        for (var out : Direction.Plane.HORIZONTAL) {
            var gate = pier.relative(out, 14);
            var path = new SeaRoad.Channel(pier, out, gate);
            var step = Vec3.atLowerCornerOf(out.getNormal()).scale(.18);
            var before = path.center().subtract(step);
            var after = path.center().add(step);
            h.assertTrue(path.crosses(before, after), "row into fog " + out);
            h.assertTrue(!path.crosses(after, before), "no immediate return");
            h.assertTrue(!path.crosses(before.add(0, 2, 0), after.add(0, 2, 0)), "above water");
            var side = Vec3.atLowerCornerOf(out.getClockWise().getNormal()).scale(3);
            h.assertTrue(!path.crosses(before.add(side), after.add(side)), "outside lane");
            h.assertTrue(!path.crosses(before.subtract(step.scale(20)), after), "jumped into lane");
        }
        var level = h.getLevel();
        if (level.getServer() instanceof GameTestServer) {
            var gate = h.absolutePos(BlockPos.ZERO).atY(244);
            var channel = new SeaRoad.Channel(gate.south(14), Direction.NORTH, gate);
            var at = BlockPos.containing(channel.arrival());
            for (var cell : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, -1, 1))) {
                level.setBlock(cell.below(), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(cell, Blocks.WATER.defaultBlockState(), 2);
            }
            level.setBlock(gate.east(2), Blocks.STONE.defaultBlockState(), 2);
            var boat = new Boat(level, 0, 244, 0);
            var rider = EntityType.ARMOR_STAND.create(level);
            h.assertTrue(rider.startRiding(boat, true), "board");
            boat.positionRider(rider);
            h.assertTrue(channel.canLand(level, boat, 90), "shallow water and nearby debris");
            level.setBlock(at.above(), Blocks.STONE.defaultBlockState(), 2);
            h.assertTrue(!channel.canLand(level, boat, 90), "passenger head blocked");
            level.removeBlock(at.above(), false);
            level.setBlock(at.west(), Blocks.STONE.defaultBlockState(), 2);
            h.assertTrue(!channel.canLand(level, boat, 90), "hull clipped");
            level.removeBlock(at.west(), false);
            var target = channel.arrival();
            var other = new Boat(level, target.x, target.y, target.z);
            h.assertTrue(level.addFreshEntity(other), "place other boat");
            h.assertTrue(!channel.canLand(level, boat, 90), "occupied landing");
            other.discard();
            h.assertTrue(channel.canLand(level, boat, 90), "unblocked again");
            level.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 2);
            h.assertTrue(!channel.canLand(level, boat, 90), "dry landing");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void passengers(GameTestHelper h) {
        var from = h.getLevel();
        var to = from.getServer().getLevel(Bounds.LEVEL);
        if (from.getServer() instanceof GameTestServer) {
            var start = new Vec3(60, 260, 210);
            var end = new Vec3(64, 265, 208);
            var boat = new Boat(from, start.x, start.y, start.z);
            boat.setVariant(Boat.Type.BIRCH);
            from.addFreshEntity(boat);
            for (var type : new EntityType<?>[]{EntityType.CHICKEN, EntityType.PIG}) {
                var rider = type.create(from);
                rider.moveTo(start.x, start.y, start.z);
                from.addFreshEntity(rider);
                h.assertTrue(rider.startRiding(boat, true), "board");
            }
            var seats = boat.getPassengers().stream().map(Entity::getUUID).toList();
            var outbound = SeaRoad.transfer(from, to, boat, boat.getPassengers(), end, 90);
            h.assertTrue(outbound != null && outbound.getUUID().equals(boat.getUUID())
                    && outbound.getVariant() == Boat.Type.BIRCH && boat.isRemoved(), "same vessel");
            h.assertTrue(outbound.getPassengers().stream().map(Entity::getUUID).toList().equals(seats), "seats");
            var inbound = SeaRoad.transfer(to, from, outbound, outbound.getPassengers(), start, -90);
            h.assertTrue(inbound != null && inbound.getPassengers().stream().map(Entity::getUUID).toList()
                    .equals(seats) && outbound.isRemoved(), "passengers returned");
            inbound.getPassengers().forEach(Entity::discard);
            inbound.discard();
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void roadDestinations(GameTestHelper h) {
        int markets = 0;
        var sites = new java.util.HashSet<BlockPos>();
        for (int i = 0; i < 256; i++) {
            var origin = new BlockPos(i * 512, 64, 512);
            if (BoundsRoad.leadsToMarket(71, origin)) markets++;
            var target = BoundsRoad.wildTarget(71, origin);
            h.assertTrue(target.equals(BoundsRoad.wildTarget(71, origin)), "repeatable wilderness target");
            sites.add(target.subtract(origin));
        }
        h.assertTrue(markets > 90 && markets < 210 && sites.size() > 240, "varied destinations");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void milestones(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(Bounds.LEVEL);
        if (level.getServer() instanceof GameTestServer) {
            var center = new BlockPos(256, 241, 112);
            var home = new BlockPos(-10000, 80, -10000);
            for (var block : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, -1, 3)))
                level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
            var site = RoadExits.resolve(level, center, home, Direction.SOUTH);
            h.assertTrue(center.equals(site) && BoundsRoad.entrance(level, site), "outdoor return route");
            h.assertTrue(level.isEmptyBlock(site.above(5)), "no lintel");
            for (int i : new int[]{-2, 2})
                h.assertTrue(level.getBlockState(site.above(2).east(i)).is(Blocks.LANTERN), "milestone");
            h.assertTrue(home.equals(RoadExits.get(level).peer(site)), "known source");
            h.assertTrue(site.equals(RoadExits.resolve(level, center, home, Direction.SOUTH)), "reuse exit");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void spans(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(Bounds.LEVEL);
        if (level.getServer() instanceof GameTestServer) {
            int x = 100;
            for (var rotation : net.minecraft.world.level.block.Rotation.values()) {
                var direction = rotation.rotate(Direction.SOUTH);
                var seam = new BlockPos(x, 240, 112);
                for (String name : new String[]{"broken_bridge", "bridge_landing"}) {
                    var template = level.getStructureManager().get(BoundsData.id(name)).orElseThrow();
                    var origin = seam.subtract(BridgeRoad.PIVOT.rotate(rotation));
                    var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings()
                            .setRotation(rotation).setIgnoreEntities(true);
                    h.assertTrue(template.placeInWorld(level, origin, origin, settings, level.random, 2), name);
                    h.assertTrue(BridgeRoad.intact(level, seam, direction), "closed span " + rotation);
                    BridgeRoad.signal(level, seam, direction, 2, true);
                    h.assertTrue(BridgeRoad.intact(level, seam, direction), "open span " + rotation);
                    var gate = seam.relative(direction, -8).above();
                    h.assertTrue(level.isEmptyBlock(gate), "raised barrier");
                    for (int i = 0; i <= 8; i++) {
                        var row = seam.relative(direction, -i);
                        h.assertTrue(level.isEmptyBlock(row.above()) && level.getBlockState(row)
                                .isFaceSturdy(level, row, Direction.UP), "level surface " + i);
                        for (int side : new int[]{3, -3})
                            h.assertTrue(!level.isEmptyBlock(row.relative(direction.getClockWise(), side).above()),
                                    "continuous railing");
                    }
                    BridgeRoad.signal(level, seam, direction, 1, true);
                    var lamp = seam.relative(direction.getClockWise(), 3).above(2);
                    var lit = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
                    h.assertTrue(level.getBlockState(lamp.relative(direction, -4)).getValue(lit)
                            && !level.getBlockState(lamp.relative(direction, -8)).getValue(lit), "warning lights");
                    BridgeRoad.signal(level, seam, direction, 0, false);
                    h.assertTrue(level.getBlockState(gate).is(Blocks.DARK_OAK_FENCE), "lowered barrier");
                    level.removeBlock(seam.relative(direction, -2), false);
                    h.assertTrue(!BridgeRoad.intact(level, seam, direction), "damaged deck");
                }
                x += 32;
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void explorerMap(GameTestHelper h) {
        var level = h.getLevel().getServer().overworld();
        if (level.getServer() instanceof GameTestServer) {
            BlockPos target = null;
            boolean skipped = false;
            for (int x = -2400; x <= 2400 && (target == null || !skipped); x += 7) {
                var pos = new BlockPos(x, 72, -1866);
                boolean active = BoundsRoad.active(level.getSeed(), pos, 10000);
                h.assertTrue(RoadMap.eligible(level, pos) == active, "same open roads");
                if (active) target = pos;
                else skipped = true;
            }
            h.assertTrue(target != null && skipped, "active and inactive examples");
            var far = new BlockPos(100000, 64, -4000);
            h.assertTrue(RoadMap.eligible(level, far) == BoundsRoad.active(level.getSeed(), far, 10000),
                    "no short distance cutoff");
            var offer = RoadMap.offer(level, target);
            var gems = new ItemStack(Items.EMERALD, 14);
            var compass = new ItemStack(Items.COMPASS);
            h.assertTrue(!offer.satisfiedBy(gems, ItemStack.EMPTY), "compass required");
            h.assertTrue(!offer.satisfiedBy(new ItemStack(Items.EMERALD, 13), compass), "price");
            h.assertTrue(offer.take(gems, compass) && gems.isEmpty() && compass.isEmpty(), "payment");
            var map = offer.getResult();
            var data = MapItem.getSavedData(map, level);
            h.assertTrue(map.is(Items.FILLED_MAP) && data != null && data.scale == 2
                    && data.dimension == Level.OVERWORLD, "overworld explorer map");
            var icon = map.getTag().getList("Decorations", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
            h.assertTrue(icon.getByte("type") == MapDecoration.Type.RED_X.getIcon()
                    && icon.getDouble("x") == target.getX() && icon.getDouble("z") == target.getZ(),
                    "mark the actual threshold");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void distance(GameTestHelper h) {
        var near = new BlockPos(100, 0, 100);
        var far = new BlockPos(-100000, 80, 20);
        h.assertTrue(Math.abs(BoundsRoad.chance(new BlockPos(2000, 0, 2000)) - 5.0 / 104) < 1e-10, "two km");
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

    @GameTest(template = "empty")
    public static void borderExit(GameTestHelper h) {
        var level = h.getLevel();
        if (level.getServer() instanceof GameTestServer) {
            var border = level.getWorldBorder();
            double oldSize = border.getSize();
            double oldX = border.getCenterX();
            double oldZ = border.getCenterZ();
            var center = new BlockPos(80, 275, 80);
            try {
                border.setCenter(80, 80);
                border.setSize(40);
                var source = new BlockPos(12, 72, 55);
                var original = center.east(400);
                var site = RoadExits.resolve(level, original, source, Direction.SOUTH);
                h.assertTrue(site != null && border.isWithinBounds(site) && BoundsRoad.entrance(level, site),
                        "registered replacement inside border");
                h.assertTrue(source.equals(RoadExits.load(RoadExits.get(level).save(
                        new net.minecraft.nbt.CompoundTag())).peer(site)), "persisted reverse route");
                h.assertTrue(site.equals(RoadExits.resolve(level, original, source, Direction.SOUTH)),
                        "reuse existing replacement");
                // Constrain the whole search to open water in the disposable test world.
                var water = new BlockPos(192, 235, 192);
                border.setCenter(192.5, 192.5);
                border.setSize(11);
                for (var cell : BlockPos.betweenClosed(water.offset(-5, 0, -5), water.offset(5, 6, 5)))
                    level.setBlock(cell, cell.getY() == water.getY()
                            ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                var deck = RoadExits.resolve(level, water, source, Direction.EAST);
                h.assertTrue(deck != null && deck.equals(water.above()) && RoadPassage.clear(level, deck),
                        "supported exit above open water");
                h.assertTrue(level.getBlockState(water).is(Blocks.WATER)
                        && level.getBlockState(deck.east(4)).is(Blocks.STONE_BRICKS), "dry runout, intact water");
                border.setSize(2);
                h.assertTrue(RoadExits.resolve(level, original, source, Direction.SOUTH) == null,
                        "no exit outside the search area");
            } finally {
                border.setSize(oldSize);
                border.setCenter(oldX, oldZ);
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
            h.assertTrue(BoundsRoad.entrance(level, stone), "generated threshold");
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
            for (var cell : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 5, 2)))
                level.removeBlock(cell, false);
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            h.assertTrue(BoundsRoad.landing(level, pos) == null, "isolated block");
            for (var block : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1)))
                level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
            h.assertTrue(pos.above().equals(BoundsRoad.landing(level, pos)), "walkable");
            level.setBlockAndUpdate(pos.above(2), Blocks.STONE.defaultBlockState());
            h.assertTrue(BoundsRoad.landing(level, pos) == null, "blocked head");
            level.removeBlock(pos.above(2), false);
            level.setBlockAndUpdate(pos, Blocks.LODESTONE.defaultBlockState());
            for (var point : new BlockPos[]{pos.above(5), pos.above().east(2), pos.above().west(2)})
                level.setBlockAndUpdate(point, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            h.assertTrue(RoadPassage.clear(level, pos) && !BoundsRoad.entrance(level, pos), "unregistered arch");
            level.setBlockAndUpdate(pos, Blocks.MAGMA_BLOCK.defaultBlockState());
            h.assertTrue(BoundsRoad.landing(level, pos) == null, "hazard");
        }
        h.succeed();
    }
}
