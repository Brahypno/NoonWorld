package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class BranchKnot extends Block {
    private static final VoxelShape KNOT = Shapes.or(
            box(0, 11, 5, 6, 16, 11), box(10, 11, 5, 16, 16, 11),
            box(2, 6, 5, 14, 11, 11), box(5, 5, 3, 10, 11, 12), box(6, 1, 5, 10, 5, 7));

    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, Noonworld.MODID);
    static final RegistryObject<Block> BLOCK = BLOCKS.register("branch_knot", BranchKnot::new);

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }

    private BranchKnot() {
        super(Properties.copy(Blocks.MANGROVE_ROOTS).noLootTable().noOcclusion());
    }

    @Override
    @SuppressWarnings("deprecation") // BlockState calls this outline hook in 1.20.1.
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return KNOT;
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft 1.20.1 dispatches this override through BlockState.
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack tool = player.getItemInHand(hand);
        if (!tool.canPerformAction(ToolActions.SHEARS_HARVEST) || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.removeBlock(pos, false)) {
            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1, 0.9F);
            popResource(level, pos, new ItemStack(Items.STRING, 2));
            tool.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
