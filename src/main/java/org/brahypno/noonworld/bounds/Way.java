package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;

/** The jambs or mooring posts identify the route. Only registered sites can open. */
enum Way {
    ARCH(Blocks.CHISELED_STONE_BRICKS, null, true),
    INN(Blocks.STRIPPED_SPRUCE_LOG, "bounds_inn", true),
    PASS(Blocks.POLISHED_BASALT, "bounds_passage", true),
    PIER(Blocks.DARK_OAK_LOG, "bounds_wharf", false),
    CRYPT(Blocks.MOSSY_STONE_BRICKS, "grey_crypt", false);

    private final Block marker;
    private final String landing;
    final boolean immersive;

    Way(Block marker, String landing, boolean immersive) {
        this.marker = marker;
        this.landing = landing;
        this.immersive = immersive;
    }

    static Way at(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Blocks.LODESTONE)) return null;
        for (var axis : new Direction[]{Direction.NORTH, Direction.EAST}) {
            var left = level.getBlockState(pos.above().relative(axis, 2));
            var right = level.getBlockState(pos.above().relative(axis.getOpposite(), 2));
            for (var way : values()) {
                if (left.is(way.marker) && right.is(way.marker)) return way;
                // A surviving jamb and the worn approach still identify a ruined threshold.
                // Source registration and the landing clearance are checked separately.
                if ((left.is(way.marker) || right.is(way.marker))
                        && (level.getBlockState(pos.relative(axis.getClockWise())).is(Blocks.POLISHED_ANDESITE)
                        || level.getBlockState(pos.relative(axis.getCounterClockWise())).is(Blocks.POLISHED_ANDESITE)))
                    return way;
            }
        }
        return null;
    }

    Direction outward(Level level, BlockPos stone) {
        var axis = level.getBlockState(stone.above().east(2)).is(marker)
                || level.getBlockState(stone.above().west(2)).is(marker) ? Direction.SOUTH : Direction.EAST;
        return level.getBlockState(stone.relative(axis.getOpposite())).is(Blocks.POLISHED_ANDESITE)
                ? axis.getOpposite() : axis;
    }

    void hint(ServerLevel level, BlockPos stone) {
        var out = outward(level, stone);
        var point = stone.relative(out, 1).getCenter();
        if (this == PIER) {
            level.sendParticles(ParticleTypes.CLOUD, point.x, point.y + 1.1, point.z, 14, 1, .45, 1, .015);
            if (level.getGameTime() % 60 < 10) {
                for (int i = 0; i <= 10; i++) {
                    var beam = stone.relative(out.getOpposite(), i).getCenter();
                    level.sendParticles(ParticleTypes.END_ROD, beam.x, beam.y + 2, beam.z, 2, .08, .08, .08, 0);
                }
            }
        } else if (this == CRYPT) {
            level.sendParticles(ParticleTypes.SOUL, point.x, point.y + .7, point.z, 5, .55, .3, .55, .02);
        }
    }

    private boolean accepts(String biome) {
        return switch (this) {
            case CRYPT -> biome.equals("grey_bounds");
            case PASS -> biome.equals("dry_bounds") || biome.equals("elder_heights");
            case PIER -> biome.equals("nameless_sea");
            case INN -> !biome.equals("nameless_sea");
            case ARCH -> false;
        };
    }

    private static boolean safeBank(ServerLevel level, BlockPos edge) {
        for (int step = 0; step <= 4; step++) {
            var column = edge.south(step);
            level.getChunkAt(column);
            var ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).below();
            var floor = level.getBlockState(ground);
            if (!floor.isFaceSturdy(level, ground, Direction.UP) || !floor.getFluidState().isEmpty()
                    || floor.is(Blocks.MAGMA_BLOCK) || floor.is(net.minecraft.tags.BlockTags.LEAVES)
                    || ground.getY() > edge.getY() || ground.getY() < edge.getY() - 5) return false;
        }
        return true;
    }

    // Probe the biome source before generating terrain. Bound the number of loaded sites.
    BlockPos place(ServerLevel level, BlockPos source) {
        var template = level.getStructureManager().get(BoundsData.id(landing)).orElseThrow();
        var settings = new StructurePlaceSettings();
        var pivot = template.filterBlocks(BlockPos.ZERO, settings, Blocks.LODESTONE).get(0).pos();
        var center = BoundsRoad.wildTarget(level.getSeed(), source);
        var border = level.getWorldBorder();
        var chunks = level.getChunkSource();
        var biomes = chunks.getGenerator().getBiomeSource();
        var sampler = chunks.randomState().sampler();
        int tried = 0;
        for (var offset : BlockPos.withinManhattan(BlockPos.ZERO, 32, 0, 32)) {
            var column = center.offset(offset.getX() * 64, 0, offset.getZ() * 64);
            if (border.getDistanceToBorder(column.getX() + .5, column.getZ() + .5) < 13) continue;
            var key = biomes.getNoiseBiome(column.getX() >> 2, 16, column.getZ() >> 2, sampler).unwrapKey();
            if (key.isEmpty() || !accepts(key.get().location().getPath())) continue;
            if (++tried > 24) break;
            level.getChunkAt(column);
            var ground = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, column).below();
            if (!accepts(level.getBiome(ground).unwrapKey().orElseThrow().location().getPath())) continue;
            if (this == PIER ? !level.getBlockState(ground).is(Blocks.WATER)
                    : !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
                    || !level.getFluidState(ground).isEmpty()) continue;
            int y = ground.getY() + 1;
            var start = column.subtract(pivot);
            var end = start.offset(template.getSize()).offset(-1, -1, -1);
            for (int x : new int[]{start.getX(), end.getX()})
                for (int z : new int[]{start.getZ(), end.getZ()})
                    level.getChunk(x >> 4, z >> 4);
            int max = y;
            for (int x = start.getX(); x <= end.getX(); x++)
                for (int z = start.getZ(); z <= end.getZ(); z++)
                    max = Math.max(max, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
            if (max > y + 4 || level.isOutsideBuildHeight(max + template.getSize().getY())) continue;
            var origin = start.atY(max);
            var box = template.getBoundingBox(settings, origin);
            if (!level.getEntities(null, AABB.of(box)).isEmpty()) continue;
            var exit = origin.offset(pivot);
            var edge = new BlockPos(exit.getX(), max, end.getZ());
            if (this != PIER && !safeBank(level, edge)) continue;
            if (!template.placeInWorld(level, origin, origin, settings, level.random, 2)) return null;
            for (int x : new int[]{start.getX(), end.getX()}) {
                for (int z : new int[]{start.getZ(), end.getZ()}) {
                    for (int i = 1; i <= 12; i++) {
                        var pos = new BlockPos(x, max - i, z);
                        if (!level.isEmptyBlock(pos) && !level.getBlockState(pos).is(Blocks.WATER)) break;
                        level.setBlockAndUpdate(pos, (this == PIER ? Blocks.DARK_OAK_LOG : Blocks.STONE_BRICKS)
                                .defaultBlockState());
                    }
                }
            }
            for (int i = 1; i <= 4; i++) {
                for (int j = -1; j <= 1; j++) {
                    var step = edge.offset(j, -i, i);
                    if (level.isEmptyBlock(step))
                        level.setBlockAndUpdate(step, Blocks.STONE_BRICKS.defaultBlockState());
                    if (this != PIER && level.isEmptyBlock(step.above())
                            && level.getBlockState(step).isFaceSturdy(level, step, Direction.UP))
                        level.setBlockAndUpdate(step.above(), Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.NORTH));
                }
            }
            return exit;
        }
        return null;
    }
}
