package org.brahypno.noonworld;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;

import static org.brahypno.noonworld.InterwovenWood.*;
import static org.brahypno.noonworld.WoodBlocks.*;

final class WoodLandscape {
    private WoodLandscape() {}

    static void grove(WorldGenLevel world, BlockPos center, RandomSource random, WoodTrees trees) {
        var noise = new ImprovedNoise(RandomSource.create(world.getSeed() ^ 83081L));
        int cx = center.getX(), cz = center.getZ();
        double density = noise.noise(cx * 0.027, 0, cz * 0.027);
        if (world.getBiome(center).is(RIDGE) && random.nextInt(3) != 0) {
            outcrop(world, center, random);
        }
        // Across chunk boundaries the same priority field picks a single large tree per neighbourhood.
        if (world.getBiome(center).is(ROOTS) && giantSite(world.getSeed(), cx >> 4, cz >> 4)) {
            var base = floor(world, cx + random.nextInt(9)-4, cz + random.nextInt(9)-4);
            if (base.getY() >= world.getLevel().getSeaLevel()) trees.giant(base);
        }

        var planted = new ArrayList<BlockPos>();
        int attempts = Math.max(1, 5 + (int) (density * 7) + random.nextInt(3));
        for (int i = 0; i < attempts; i++) {
            int x = cx + random.nextInt(16) - 8;
            int z = cz + random.nextInt(16) - 8;
            var base = floor(world, x, z);
            if (!soil(world.getBlockState(base.below()))) continue;
            var local = world.getBiome(base);
            int depth = world.getLevel().getSeaLevel() - base.getY();
            int gap = local.is(FOREST) ? 7 : 9;
            if (planted.stream().anyMatch(p -> p.distSqr(base) < gap * gap)) continue;
            if (local.is(FOREST) && depth <= 0) {
                trees.forest(base, random.nextInt(3) == 0);
            } else if (local.is(MARSH) && depth <= 3 && random.nextInt(4) != 0) {
                trees.marsh(base, depth);
            } else if (local.is(RIDGE) && random.nextBoolean()) {
                var downhill = Direction.EAST;
                int fall = 0;
                for (var direction : Direction.Plane.HORIZONTAL) {
                    var edge = base.relative(direction, 5);
                    int delta = base.getY() - floor(world, edge.getX(), edge.getZ()).getY();
                    if (delta > fall) {
                        downhill = direction;
                        fall = delta;
                    }
                }
                boolean cliff = fall >= 3 || (fall >= 1 && random.nextInt(4) == 0);
                var wind = noise.noise(x * .006, 17, z * .006) > 0 ? Direction.EAST : Direction.SOUTH;
                trees.ridge(base, cliff ? downhill : wind, cliff);
            } else continue;
            planted.add(base);
        }
    }

    private static boolean giantSite(long seed, int x, int z) {
        double rank = priority(seed, x, z);
        for (var d : Direction.Plane.HORIZONTAL) {
            if (priority(seed, x + d.getStepX(), z + d.getStepZ()) > rank) return false;
        }
        return true;
    }

    private static double priority(long seed, int x, int z) {
        return RandomSource.create(seed ^ (x * 341873128712L) ^ (z * 132897987541L)).nextDouble();
    }

    static void hang(WorldGenLevel world, BlockPos top, Block block, int length) {
        for (int i = 0; i < length; i++) {
            if (!plant(world, top.below(i), block)) break;
        }
    }

    static boolean plant(WorldGenLevel world, BlockPos p, Block plant) {
        var state = plant.defaultBlockState();
        if (plant instanceof DarkFruit) {
            // Vary wild ripeness without consuming the tree generator's random stream.
            state = state.setValue(DarkFruit.AGE, Math.floorMod(state.getSeed(p), DarkFruit.RIPE + 1));
        }
        return world.isEmptyBlock(p) && state.canSurvive(world, p) && world.setBlock(p, state, 2);
    }

    private static void outcrop(WorldGenLevel world, BlockPos center, RandomSource random) {
        int height = 5 + random.nextInt(13);
        int width = 3 + random.nextInt(5);
        for (int x = -width; x <= width; x++) {
            int peak = height - Math.abs(x+1) + random.nextInt(4);
            for (int y = -4; y < peak; y++) {
                for (int z = -1; z <= 1; z++) {
                    var p = center.offset(x, y, z + Math.floorDiv(y, 4));
                    if (world.isEmptyBlock(p) || soil(world.getBlockState(p))) {
                        world.setBlock(p, (y % 5 == 0 ? Blocks.TUFF : Blocks.DEEPSLATE).defaultBlockState(), 2);
                    }
                    if (y == peak-1 && random.nextBoolean()) plant(world, p.above(), BLACK_LICHEN.get());
                    if (y > 3 && z == -1 && y % 4 == 0 && random.nextInt(3) == 0) {
                        hang(world, p.below(), CLIFF_VINE.get(), 2 + random.nextInt(4));
                    }
                }
            }
        }
    }

    private static boolean nearBank(WorldGenLevel world, BlockPos surface) {
        for (var direction : Direction.Plane.HORIZONTAL) {
            for (int distance = 1; distance <= 2; distance++) {
                var bank = surface.below().relative(direction, distance);
                if (soil(world.getBlockState(bank)) || soil(world.getBlockState(bank.above()))) return true;
            }
        }
        return false;
    }

    static void understory(WorldGenLevel world, BlockPos center, RandomSource random, InscribedHollow site) {
        var patches = new ImprovedNoise(RandomSource.create(world.getSeed() ^ 0x51FA193L));
        for (int dx = -8; dx < 8; dx++) for (int dz = -8; dz < 8; dz++) {
            if (site!=null && Math.abs(dx)<=4 && Math.abs(dz)<=4) continue;
            var p = floor(world, center.getX()+dx, center.getZ()+dz);
            if (!soil(world.getBlockState(p.below()))) continue;
            var biome = world.getBiome(p);
            int depth = 0;
            while (depth < 12 && world.getBlockState(p.above(depth)).is(Blocks.WATER)) depth++;
            double wet = patches.noise(p.getX()*.107, 9, p.getZ()*.107);
            double cover = patches.noise(p.getX()*.18, 0, p.getZ()*.18);
            int roll = random.nextInt(100);
            if (depth > 0) {
                world.setBlock(p.below(), SILT.get().defaultBlockState(), 2);
                if (depth <= 3 && roll < 24 && nearBank(world, p.above(depth))) {
                    plant(world, p.above(depth), WATER_CUP.get());
                } else if (depth <= 6 && cover > -.15 && roll < 53) {
                    var surface = p.above(depth);
                    if (plant(world, surface, CRESCENT_PAD.get()) && roll < 14) {
                        for (Direction d : Direction.Plane.HORIZONTAL) {
                            if (plant(world, surface.relative(d), WATER_CUP.get())) break;
                        }
                    }
                }
                continue;
            }
            // Moist depressions collect dense, connected mats. Keep open rock faces and ridges bare.
            boolean ridge = biome.is(RIDGE);
            boolean marsh = biome.is(MARSH);
            boolean roots = biome.is(ROOTS);
            boolean hollow = floor(world, p.getX()+2, p.getZ()).getY() > p.getY()
                    || floor(world, p.getX(), p.getZ()-2).getY() > p.getY();
            double damp = patches.noise(p.getX()*.085, 23, p.getZ()*.085);
            boolean shade = !world.isEmptyBlock(p.above(3)) || !world.isEmptyBlock(p.above(6))
                    || !world.isEmptyBlock(p.above(9));
            double moss = damp + (shade ? .12 : 0) + (hollow ? .1 : 0)
                    + (marsh || p.getY() <= world.getLevel().getSeaLevel() + 1 ? .23 : 0) + (ridge ? -.22 : 0);
            if (moss > .29 && (!ridge || hollow) && world.isEmptyBlock(p)) {
                int thickness = moss > .57 ? 3 : moss > .4 ? 2 : 1;
                var mat = VELVET_MOSS.get().defaultBlockState().setValue(GroundCover.DEPTH, thickness);
                world.setBlock(p, mat, 2);
                continue;
            }
            if (ridge) {
                if (cover < .03) {
                    world.setBlock(p.below(), Blocks.DEEPSLATE.defaultBlockState(), 2);
                    if (wet > .21) plant(world, p, BLACK_LICHEN.get());
                } else if (roll < 38) {
                    plant(world, p, wet > .22 ? IRON_FERN.get() : roll < 7 ? THORN_BUSH.get()
                            : roll < 13 ? STAR_BLOOM.get() : roll < 16 ? GRAVEL_CAP.get() : NEEDLE_GRASS.get());
                }
                continue;
            }

            // Local drainage and leaf cover vary continuously across chunk boundaries.
            boolean deposit = wet + (hollow ? .18 : 0) + (marsh ? .08 : 0) > .24;
            if (deposit) {
                world.setBlock(p.below(), LEAF_MOULD.get().defaultBlockState(), 2);
                if (roll < 56) {
                    plant(world, p, ROTTING_LITTER.get());
                    continue;
                }
            } else if (roots && wet < 0) {
                world.setBlock(p.below(), HUMUS.get().defaultBlockState(), 2);
            }
            if (cover < -.17 && !marsh) continue;
            if (marsh) {
                if (roll < 66) plant(world, p, roll < 9 ? DEW_BUSH.get() : roll < 16 ? POOL_CAP.get()
                        : SEDGE.get());
            } else if (roots) {
                if (roll < 34) plant(world, p, roll < 7 ? JOINT_BUSH.get() : roll < 11 ? MARROW_CUP.get()
                        : cover > .18 ? FAN_FERN.get() : RIDGE_GRASS.get());
            } else if (roll < 42) {
                plant(world, p, roll < 9 ? HOOK_BUSH.get() : roll < 15 ? ROTTING_LITTER.get()
                        : wet > .1 ? COIL_FERN.get() : PAIRED_GRASS.get());
            }
        }
    }
}
