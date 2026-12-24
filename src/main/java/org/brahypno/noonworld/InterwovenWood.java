package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class InterwovenWood extends Feature<NoneFeatureConfiguration> {
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, Noonworld.MODID);
    static final ResourceKey<Biome> FOREST = biome("interwoven_wood");
    static final ResourceKey<Biome> ROOTS = biome("rootwood");
    static final ResourceKey<Biome> MARSH = biome("velvet_marsh");
    static final ResourceKey<Biome> RIDGE = biome("shale_ridge");

    private static ResourceKey<Biome> biome(String id) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, id));
    }

    static void register(IEventBus bus) {
        FEATURES.register("interwoven_wood", InterwovenWood::new);
        FEATURES.register(bus);
        EchoHallStructure.register(bus);
        BranchKnot.register(bus);
        WoodBlocks.register(bus);
    }

    private InterwovenWood() {
        super(NoneFeatureConfiguration.CODEC);
    }

    // One candidate per 5x5 chunk cell. Neighbouring trees leave its central clearing open.
    static boolean court(long seed, int x, int z) {
        var random = RandomSource.create(seed ^ (Math.floorDiv(x, 5) * 341873128712L)
                ^ (Math.floorDiv(z, 5) * 132897987541L));
        return Math.floorMod(x, 5) == 1 + random.nextInt(3)
                && Math.floorMod(z, 5) == 1 + random.nextInt(3);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        var random = context.random();
        int x = context.origin().getX() >> 4;
        int z = context.origin().getZ() >> 4;
        BlockPos center = floor(world, (x << 4) + 8, (z << 4) + 8);
        var biome = world.getBiome(center);
        var trees = new WoodTrees(world, random, center);
        InscribedHollow hollow=null;
        if (biome.is(FOREST) && court(world.getSeed(), x, z) && suitable(world, center)) {
            garden(world, center, random, trees);
        } else {
            if (biome.is(FOREST)) hollow=InscribedHollow.choose(world,center);
            if (hollow==null) WoodLandscape.grove(world, center, random, trees);
            else hollow.grow(world,trees);
        }
        trees.finishCanopy();
        WoodLandscape.understory(world, center, random, hollow);
        return true;
    }

    private static boolean suitable(WorldGenLevel world, BlockPos center) {
        for (int x : new int[]{-6, 6}) for (int z : new int[]{-6, 6}) {
            var foot = floor(world, center.getX() + x, center.getZ() + z);
            if (!world.getBiome(foot).is(FOREST) || Math.abs(foot.getY() - center.getY()) > 3
                    || foot.getY() < world.getLevel().getSeaLevel()) return false;
        }
        return true;
    }

    static BlockPos floor(WorldGenLevel level, int x, int z) {
        // The heightmap may already include crowns from a neighbouring chunk.
        int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        var cursor = new BlockPos.MutableBlockPos();
        while (y > level.getMinBuildHeight()) {
            var state = level.getBlockState(cursor.set(x, y - 1, z));
            if (WoodBlocks.soil(state) || state.is(Blocks.DEEPSLATE) || state.is(Blocks.TUFF)) break;
            y--;
        }
        return new BlockPos(x, y, z);
    }

    private static void garden(WorldGenLevel world, BlockPos center, RandomSource random, WoodTrees trees) {
        var bark = WoodBlocks.SCARWOOD.log();
        var leaves = WoodBlocks.SCARWOOD.leaves().setValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE, 1);
        for (int dx : new int[]{-6, 6}) {
            for (int dz : new int[]{-6, 6}) {
                var foot = floor(world, center.getX() + dx, center.getZ() + dz);
                trees.forest(foot, false);
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (int i = -6; i <= 6; i++) {
                int offset = Math.abs(i) < 4 ? side : 0;
                for (int width = 0; width < 3; width++) {
                    var p = center.offset(side * (6 - width + offset), 10, i);
                    world.setBlock(p, width == 1 ? bark : leaves, 2);
                    if (random.nextInt(3) == 0) fillAir(world, p.above(), WoodBlocks.BOUGH_MOSS.get().defaultBlockState());
                    if (width == 2 && random.nextInt(3) == 0) {
                        WoodLandscape.hang(world, p.below(), WoodBlocks.SILK_VINE.get(), 2 + random.nextInt(4));
                    }
                }
                var bridge = center.offset(i, 10, side * 6);
                world.setBlock(bridge, bark.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 2);
                if (random.nextBoolean()) WoodLandscape.hang(world, bridge.below(), WoodBlocks.BELL_BLOOM.get(), 1);
                if (Math.abs(i) <= 3) fillAir(world, bridge.offset(0, 0, side), leaves);
            }
        }
        // Keep a walkable strip below the gathering branch even on sloping ground.
        for (int z = -7; z <= 0; z++) {
            for (int x = -1; x <= 1; x++) {
                var step = center.offset(x, 0, z);
                int delta = floor(world, step.getX(), step.getZ()).getY() - center.getY();
                for (int y = delta; y < 0; y++) {
                    world.setBlock(step.above(y), WoodBlocks.HUMUS.get().defaultBlockState(), 2);
                }
                for (int y = 0; y < Math.max(3, delta); y++) {
                    world.setBlock(step.above(y), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        // Low branch with a harvestable knot on the north side.
        for (int x = -6; x <= 6; x++) {
            var branch = center.offset(x, 3 + Math.abs(x) / 4, -6);
            world.setBlock(branch, bark.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 2);
            if (Math.abs(x) == 4) world.setBlock(branch.below(), bark, 2);
            if (Math.abs(x) == 2) WoodLandscape.hang(world, branch.below(), WoodBlocks.BELL_BLOOM.get(), 1);
        }
        world.setBlock(center.offset(0, 2, -6), BranchKnot.BLOCK.get().defaultBlockState(), 2);
    }

    static void fillAir(WorldGenLevel world, BlockPos p, BlockState state) {
        if (world.isEmptyBlock(p)) world.setBlock(p, state, 2);
    }
}
