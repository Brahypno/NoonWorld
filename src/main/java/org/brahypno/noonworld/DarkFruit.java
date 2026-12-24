package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class DarkFruit extends BushBlock {
    static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    static final int RIPE = 3;
    private static final VoxelShape STEM = box(5, 10, 5, 11, 16, 11);
    private static final VoxelShape YOUNG = box(4, 7, 4, 12, 16, 12);
    private static final VoxelShape FRUIT = box(3, 4, 3, 13, 16, 13);

    DarkFruit() {
        super(Properties.copy(Blocks.POPPY).noCollission().noOcclusion().offsetType(OffsetType.NONE).randomTicks());
        // Old saves stored ripe clusters without an age.
        registerDefaultState(defaultBlockState().setValue(AGE, RIPE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AGE, 0);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        var above = world.getBlockState(pos.above());
        return above.is(this) || above.getBlock() instanceof LeavesBlock
                || above.isFaceSturdy(world, pos.above(), Direction.DOWN);
    }

    @Override
    @SuppressWarnings("deprecation") // BlockState delegates the outline to this hook in 1.20.1.
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AGE)) {
            case 0 -> STEM;
            case 1 -> YOUNG;
            default -> FRUIT;
        };
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < RIPE;
    }

    @Override
    @SuppressWarnings("deprecation") // BlockState dispatches random ticks here in 1.20.1.
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < RIPE && random.nextInt(3) == 0 && state.canSurvive(level, pos)) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    @SuppressWarnings("deprecation") // BlockState dispatches player use here in 1.20.1.
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(AGE) != RIPE || !player.mayBuild()) return InteractionResult.PASS;
        if (!level.isClientSide && level.setBlockAndUpdate(pos, state.setValue(AGE, 0))) {
            popResource(level, pos, new ItemStack(this));
            for (var beast:level.getEntitiesOfClass(WoodBeast.class,new net.minecraft.world.phys.AABB(pos).inflate(6)))
                if (beast.guards(pos)) beast.defend(player);
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 1);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
