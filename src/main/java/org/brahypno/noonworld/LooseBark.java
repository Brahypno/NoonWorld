package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Noonworld.MODID)
public final class LooseBark extends Block {
    static final int OPEN=3, SPENT=4;
    static final IntegerProperty STAGE=IntegerProperty.create("stage",0,SPENT);
    static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    static final ResourceLocation LOOT=WoodData.id("archaeology/inscribed_hollow");

    LooseBark() {
        super(Properties.copy(Blocks.OAK_PLANKS).lootFrom(()->WoodBlocks.SCARWOOD.stem().get()));
        registerDefaultState(defaultBlockState().setValue(STAGE,0).setValue(FACING,Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(STAGE,FACING);
    }

    // Vanilla brush supplies the hand animation, sound and particles on a ten-tick cycle.
    @SubscribeEvent
    public static void stroke(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof Player p) || !(p.level() instanceof ServerLevel level)
                || !event.getItem().is(Items.BRUSH) || !p.mayBuild()
                || (event.getItem().getUseDuration()-event.getDuration())%10!=5) return;
        if (!(p.pick(p.getBlockReach(),1,false) instanceof BlockHitResult hit)
                || hit.getType()!=HitResult.Type.BLOCK || !level.mayInteract(p,hit.getBlockPos())) return;
        brush(level,hit.getBlockPos(),hit.getDirection(),p,p.getUsedItemHand());
    }

    static void brush(ServerLevel level,BlockPos pos,Direction face,Player p,InteractionHand hand) {
        var state=level.getBlockState(pos);
        if (!state.is(WoodBlocks.LOOSE_BARK.get()) || state.getValue(FACING)!=face) return;
        int stage=state.getValue(STAGE);
        if (stage>=OPEN || !level.setBlockAndUpdate(pos,state.setValue(STAGE,stage+1))) return;
        if (stage+1==OPEN) {
            p.getItemInHand(hand).hurtAndBreak(1,p,e->e.broadcastBreakEvent(hand));
            level.playSound(null,pos,SoundEvents.AXE_STRIP,SoundSource.BLOCKS,.8f,1.2f);
        }
    }

    @SubscribeEvent
    public static void paper(PlayerInteractEvent.RightClickBlock event) {
        var player=event.getEntity();
        if (!event.getItemStack().is(Items.PAPER) || !player.mayBuild()) return;
        var level=event.getLevel();
        var pos=event.getPos();
        var state=level.getBlockState(pos);
        if (!state.is(WoodBlocks.LOOSE_BARK.get()) || event.getFace()!=state.getValue(FACING)
                || !level.mayInteract(player,pos)) return;
        if (level instanceof ServerLevel server) rub(server,pos,player,event.getHand());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    static void rub(ServerLevel level,BlockPos pos,Player player,InteractionHand hand) {
        var state=level.getBlockState(pos);
        var paper=player.getItemInHand(hand);
        if (!paper.is(Items.PAPER) || !state.is(WoodBlocks.LOOSE_BARK.get())) return;
        if (state.getValue(STAGE)!=OPEN) return;
        var params=new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.THIS_ENTITY,player).withLuck(player.getLuck())
                .create(LootContextParamSets.ARCHAEOLOGY);
        var loot=level.getServer().getLootData().getLootTable(LOOT).getRandomItems(params);
        if (loot.isEmpty() || !level.setBlockAndUpdate(pos,state.setValue(STAGE,SPENT))) return;
        if (!player.getAbilities().instabuild) paper.shrink(1);
        for (var stack:loot) player.getInventory().placeItemBackInInventory(stack);
        level.playSound(null,pos,SoundEvents.BOOK_PAGE_TURN,SoundSource.BLOCKS,1,.85f);
    }
}
