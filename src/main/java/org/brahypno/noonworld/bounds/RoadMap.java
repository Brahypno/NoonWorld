package org.brahypno.noonworld.bounds;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.event.village.WandererTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class RoadMap {
    // Same number of placement rings as vanilla TreasureMapForEmeralds.
    private static final int SEARCH_RINGS = 100;

    private static final VillagerTrades.ItemListing MAP = (seller, random) -> {
        if (!(seller.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getServer().getLevel(Bounds.LEVEL) == null) return null;
        var target = find(level, seller.blockPosition());
        return target == null ? null : offer(level, target);
    };

    private RoadMap() {}

    @SubscribeEvent
    public static void trades(VillagerTradesEvent event) {
        if (event.getType() == VillagerProfession.CARTOGRAPHER) event.getTrades().get(3).add(MAP);
    }

    @SubscribeEvent
    public static void wanderingTrades(WandererTradesEvent event) {
        event.getRareTrades().add(MAP);
    }

    static MerchantOffer offer(ServerLevel level, BlockPos target) {
        var map = MapItem.create(level, target.getX(), target.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, target, "+", MapDecoration.Type.RED_X);
        map.setHoverName(Component.translatable("filled_map.noonworld.road"));
        return new MerchantOffer(new ItemStack(Items.EMERALD, 14), new ItemStack(Items.COMPASS), map, 12, 10, .2f);
    }

    // A vanilla locate returns the first ruin, even if its road never opens.
    static BlockPos find(ServerLevel level, BlockPos origin) {
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(BoundsData.id("ways"));
        if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement spread)) return null;
        var state = level.getChunkSource().getGeneratorState();
        if (state.possibleStructureSets().stream().noneMatch(holder -> holder.value() == set)
                || set.structures().stream().noneMatch(entry -> entry.structure().is(BoundsRoad.WAYS))) return null;
        int step = spread.spacing();
        var center = new ChunkPos(origin);
        var border = level.getWorldBorder();
        var ring = new ArrayList<ChunkPos>();
        for (int radius = 0; radius <= SEARCH_RINGS; radius++) {
            ring.clear();
            for (int dx = -radius; dx <= radius; dx++) {
                int dzStep = Math.abs(dx) == radius ? 1 : radius * 2;
                for (int dz = -radius; dz <= radius; dz += dzStep) {
                    var pos = spread.getPotentialStructureChunk(state.getLevelSeed(),
                            center.x + dx * step, center.z + dz * step);
                    if (border.getDistanceToBorder(pos.getMiddleBlockX(), pos.getMiddleBlockZ()) > -32
                            && spread.isStructureChunk(state, pos.x, pos.z)) ring.add(pos);
                }
            }
            ring.sort(Comparator.comparingDouble(c -> origin.distSqr(c.getMiddleBlockPosition(origin.getY()))));
            for (var pos : ring) {
                var chunk = level.getChunk(pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS, true);
                for (var entry : set.structures()) {
                    if (!entry.structure().is(BoundsRoad.WAYS)) continue;
                    var target = entrance(level, chunk.getStartForStructure(entry.structure().value()));
                    if (target != null) return target;
                }
            }
        }
        return null;
    }

    static boolean eligible(ServerLevel level, BlockPos pos) {
        if (pos == null) return false;
        double border = level.getWorldBorder().getDistanceToBorder(pos.getX() + .5, pos.getZ() + .5);
        return BoundsRoad.active(level.getSeed(), pos, border);
    }

    private static BlockPos entrance(ServerLevel level, StructureStart start) {
        if (start == null || !start.isValid()
                || !(start.getPieces().get(0) instanceof PoolElementStructurePiece piece)) return null;
        var key = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
        if (key == null) return null;
        // Filter on structure metadata before loading any blocks, including old free-standing arches.
        var pos = BoundsRoad.templateAnchor(level, key, piece);
        var legacy = BoundsRoad.legacyAnchor(key, piece);
        if (!eligible(level, pos) && !eligible(level, legacy)) return null;
        if (legacy != null && Way.at(level, legacy) == Way.ARCH) pos = legacy;
        if (!eligible(level, pos)) return null;
        if (key.equals(BridgeRoad.BRIDGE.location()) && !pos.equals(legacy))
            return BridgeRoad.intact(level, pos, piece.getRotation().rotate(Direction.SOUTH)) ? pos : null;
        return BoundsRoad.entrance(level, pos) ? pos : null;
    }
}
