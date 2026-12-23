package org.brahypno.noonworld;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
final class WaxCoating {
    static final Map<Block,RegistryObject<Block>> COVERS = new LinkedHashMap<>();

    static void register(DeferredRegister<Block> blocks) {
        for (var source : new Block[]{Blocks.LANTERN, Blocks.SOUL_LANTERN, Blocks.GLOWSTONE,
                Blocks.SEA_LANTERN, Blocks.SHROOMLIGHT}) {
            String name = "coated_" + ForgeRegistries.BLOCKS.getKey(source).getPath();
            COVERS.put(source,blocks.register(name, () -> {
                var properties = Block.Properties.copy(source).lightLevel(s -> 0).lootFrom(() -> source);
                return source instanceof LanternBlock ? new LanternBlock(properties) : new Block(properties);
            }));
        }
    }

    static Block cover(BlockState state) {
        var entry = COVERS.get(state.getBlock());
        return entry == null ? null : entry.get();
    }

    @SubscribeEvent
    public static void brush(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getItemStack().is(Items.BRUSH) || !event.getEntity().mayBuild()) return;
        var level = event.getLevel();
        var pos = event.getPos();
        var state = level.getBlockState(pos);
        for (var entry : COVERS.entrySet()) {
            if (!state.is(entry.getValue().get())) continue;
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos,entry.getKey().withPropertiesOf(state));
                event.getItemStack().hurtAndBreak(1,event.getEntity(),p -> p.broadcastBreakEvent(event.getHand()));
                level.playSound(null,pos,SoundEvents.AXE_WAX_OFF,SoundSource.BLOCKS,1,1);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            return;
        }
    }

    private WaxCoating() {}
}
