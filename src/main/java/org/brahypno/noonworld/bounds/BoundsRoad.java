package org.brahypno.noonworld.bounds;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class BoundsRoad {
    private static final String HOME = "noonworld:road_home";
    private static final TagKey<Structure> MARKETS = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "markets"));

    private BoundsRoad() {}

    static double chance(BlockPos pos) {
        double d = Math.max(Math.abs((double) pos.getX()), Math.abs((double) pos.getZ()));
        return (d * d + 1_000_000) / (d * d + 100_000_000);
    }

    static boolean active(long seed, BlockPos pos, double borderDistance) {
        if (borderDistance <= 0) return false;
        if (borderDistance <= 4) return true;
        long key = seed ^ pos.getX() * 341873128712L ^ pos.getZ() * 132897987541L;
        return new Random(key).nextDouble() < chance(pos);
    }

    static boolean arch(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Blocks.LODESTONE)
                || !level.getBlockState(pos.above(5)).is(Blocks.CHISELED_STONE_BRICKS)) return false;
        for (Direction axis : new Direction[]{Direction.NORTH, Direction.EAST}) {
            if (level.getBlockState(pos.above().relative(axis, 2)).is(Blocks.CHISELED_STONE_BRICKS)
                    && level.getBlockState(pos.above().relative(axis.getOpposite(), 2)).is(Blocks.CHISELED_STONE_BRICKS))
                return true;
        }
        return false;
    }

    static BlockPos market(ServerLevel level, BlockPos origin) {
        var found = level.findNearestMapStructure(MARKETS, origin, 2, false);
        if (found == null || !level.getWorldBorder().isWithinBounds(found)) return null;
        for (var start : level.getChunkAt(found).getAllStarts().values()) {
            if (!start.isValid() || !level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .wrapAsHolder(start.getStructure()).is(MARKETS)) continue;
            // Use the actual piece, not the terrain adaptation margin or the map marker.
            var box = start.getPieces().get(0).getBoundingBox();
            var center = box.getCenter().atY(box.minY());
            if (arch(level, center)) return center;
        }
        return null;
    }

    static BlockPos landing(ServerLevel level, BlockPos stone) {
        for (BlockPos floor : BlockPos.withinManhattan(stone, 2, 0, 2)) {
            BlockPos feet = floor.above();
            var box = new AABB(feet).expandTowards(0, 1, 0).deflate(0.01);
            if (!level.getWorldBorder().isWithinBounds(box) || level.isOutsideBuildHeight(feet.above())) continue;
            var state = level.getBlockState(floor);
            if (!state.isFaceSturdy(level, floor, Direction.UP) || !state.getFluidState().isEmpty()
                    || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) continue;
            if (level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above()) && level.noCollision(box)) return feet;
        }
        return null;
    }

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()
                || event.getEntity().isSpectator() || event.getEntity().isShiftKeyDown()) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!Bounds.allowsRoad(level.dimension()) || !arch(level, pos)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (event.getEntity() instanceof ServerPlayer player) cross(player, pos);
    }

    static void cross(ServerPlayer player, BlockPos pos) {
        var from = player.serverLevel();
        if (player.isPassenger() || player.isVehicle() || !player.canChangeDimensions()) return;
        boolean returning = from.dimension() == Bounds.LEVEL;
        var to = from.getServer().getLevel(returning ? Level.OVERWORLD : Bounds.LEVEL);
        var root = player.getPersistentData();
        var progress = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (to == null || !from.getWorldBorder().isWithinBounds(pos)) {
            notify(player, "unsafe");
            return;
        }
        BlockPos target;
        if (returning) {
            if (!progress.contains(HOME, Tag.TAG_LONG)) {
                notify(player, "no_home");
                return;
            }
            target = BlockPos.of(progress.getLong(HOME));
        } else {
            double distance = from.getWorldBorder().getDistanceToBorder(pos.getX() + .5, pos.getZ() + .5);
            if (!active(from.getSeed(), pos, distance)) {
                notify(player, "lost");
                return;
            }
            target = market(to, pos);
        }
        BlockPos feet = target == null ? null : landing(to, target);
        if (feet == null) {
            notify(player, "unsafe");
            return;
        }
        if (RoadPassage.open(player, pos, to, target)) {
            notify(player, "open");
            return;
        }
        if (!net.minecraftforge.common.ForgeHooks.onTravelToDimension(player, to.dimension())) return;
        player.teleportTo(to, feet.getX() + .5, feet.getY(), feet.getZ() + .5, player.getYRot(), player.getXRot());
        if (player.serverLevel() != to) return;
        player.fallDistance = 0;
        arrived(player, returning, pos);
    }

    static void arrived(ServerPlayer player, boolean returning, BlockPos pos) {
        var root = player.getPersistentData();
        var progress = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (returning) progress.remove(HOME);
        else progress.putLong(HOME, pos.asLong());
        root.put(Player.PERSISTED_NBT_TAG, progress);
        notify(player, returning ? "home" : "arrived");
    }

    private static void notify(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("road.noonworld." + key), true);
    }
}
