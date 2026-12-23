package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import static net.minecraft.world.level.block.SaplingBlock.STAGE;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;

final class WoodSapling extends BushBlock implements BonemealableBlock {
    private final WoodBlocks.Timber tree;

    WoodSapling(WoodBlocks.Timber tree) {
        super(Properties.copy(Blocks.OAK_SAPLING).randomTicks());
        registerDefaultState(defaultBlockState().setValue(STAGE, 0));
        this.tree = tree;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return WoodBlocks.soil(ground) || ground.is(BlockTags.DIRT)
                || tree == WoodBlocks.ROOTLING && ground.is(WoodBlocks.ARCHROOT.stem().get());
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
        return level.isEmptyBlock(pos.above());
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return random.nextFloat() < .45f;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (!level.isEmptyBlock(pos.above())) return;
        if (state.getValue(STAGE) == 0) {
            level.setBlock(pos, state.setValue(STAGE, 1), Block.UPDATE_CLIENTS);
            return;
        }
        var chunks = level.getChunkSource();
        for (int x = (pos.getX() - 22) >> 4; x <= (pos.getX() + 22) >> 4; x++) {
            for (int z = (pos.getZ() - 22) >> 4; z <= (pos.getZ() + 22) >> 4; z++) {
                if (!chunks.hasChunk(x, z)) return;
            }
        }
        new WoodTrees(level, random, pos).grow(tree);
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft 1.20.1 dispatches this override through BlockState.
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Under the Wood's closed canopy saplings must also grow in darkness.
        if (random.nextInt(7) == 0 && level.isEmptyBlock(pos.above()))
            performBonemeal(level, random, pos, state);
    }
}
