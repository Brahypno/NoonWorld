package org.brahypno.noonworld.bounds;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;
import org.brahypno.noonworld.Noonworld;

/** Cut away hills above the paving before placing the authored roofs. */
@Mod.EventBusSubscriber(modid = Noonworld.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class MarketTerrain extends StructureProcessor {
    private static final Codec<MarketTerrain> CODEC = Codec.unit(new MarketTerrain());
    private static final StructureProcessorType<MarketTerrain> TYPE = () -> CODEC;

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.STRUCTURE_PROCESSOR,
                ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "market_terrain"), () -> TYPE);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE;
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos origin, BlockPos pivot,
            List<StructureBlockInfo> original, List<StructureBlockInfo> placed, StructurePlaceSettings settings) {
        // Never excavate above a player's manual placement. A rigid piece can
        // straddle several chunks. Read only the slice being generated now.
        var clip = settings.getBoundingBox();
        if (!(level instanceof WorldGenRegion) || clip == null) return placed;
        var terrain = new ArrayList<StructureBlockInfo>();
        for (var info : placed) {
            var floor = info.pos();
            if (floor.getY() != origin.getY() || !clip.isInside(floor)) continue;
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, floor.getX(), floor.getZ());
            // The templates themselves already reserve eight blocks of headroom.
            for (int y = floor.getY() + 9; y < top; y++) {
                var pos = floor.atY(y);
                if (!level.isEmptyBlock(pos)) terrain.add(new StructureBlockInfo(pos, Blocks.AIR.defaultBlockState(), null));
            }
            for (int depth = 1; depth <= 24 && floor.getY() - depth >= level.getMinBuildHeight(); depth++) {
                var pos = floor.below(depth);
                if (!level.getBlockState(pos).canBeReplaced()) break;
                terrain.add(new StructureBlockInfo(pos, Blocks.STONE_BRICKS.defaultBlockState(), null));
            }
        }
        if (terrain.isEmpty()) return placed;
        terrain.addAll(placed);
        return terrain;
    }
}
