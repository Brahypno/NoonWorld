package org.brahypno.noonworld;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
final class DreamTravel {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    static final ForgeConfigSpec.BooleanValue LIMIT = BUILDER.define("carry.enabled", true);
    static final ForgeConfigSpec.IntValue MULTIPLIER = BUILDER.defineInRange("carry.soulMultiplier", 4, 1, 64);
    static final ForgeConfigSpec.IntValue UNIVERSAL = BUILDER.defineInRange("carry.universal", 5, 0, 64);
    static final ForgeConfigSpec.IntValue PER_STACK = BUILDER.defineInRange("carry.universalPerStack", 3, 0, 64);
    static final ForgeConfigSpec.BooleanValue ISOLATE_CHEST = BUILDER.define("transfer.isolateEnderChest", true);
    private static final ForgeConfigSpec CONFIG = BUILDER.build();
    private static final String SESSION = "noonworld:dream";
    private static final Map<ServerPlayer, BlockPos> BEDS = new HashMap<>();
    private static final Map<ServerPlayer, Wake> WAKING = new HashMap<>();
    private static final Set<ServerPlayer> CHECK = new HashSet<>();
    private static final Map<ServerPlayer, ResourceKey<Level>> TRANSFERS = new HashMap<>();
    private static final Map<ServerLevel, BlockPos> ENTRANCES = new WeakHashMap<>();
    private record Wake(Vec3 start, long finish) {}
    enum Action { BEGIN, ENTER, WAKE, CANCEL }
    enum Cue { WAKING, INTERRUPTED, RETURNED, SHOCK }
    record Request(Action action, DreamWay way, int[] counts) {
        void write(FriendlyByteBuf buf) {
            buf.writeEnum(action);
            if (action == Action.ENTER) {
                buf.writeEnum(way);
                buf.writeVarIntArray(counts);
            }
        }

        static Request read(FriendlyByteBuf buf) {
            var action = buf.readEnum(Action.class);
            return action == Action.ENTER ? new Request(action, buf.readEnum(DreamWay.class), buf.readVarIntArray(41))
                    : new Request(action, null, null);
        }
    }

    static void register(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.SERVER, CONFIG, "noonworld-dream.toml");
        Noonworld.CHANNEL.messageBuilder(Request.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Request::write).decoder(Request::read)
                .consumerMainThread((request, ctx) -> handle(ctx.get().getSender(), request)).add();
        Noonworld.CHANNEL.messageBuilder(Cue.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((cue, buf) -> buf.writeEnum(cue)).decoder(buf -> buf.readEnum(Cue.class))
                .consumerMainThread((cue, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> DreamScreen.cue(cue))).add();
    }

    static void send(Action action) {
        Noonworld.CHANNEL.sendToServer(new Request(action, null, null));
    }

    private static void cue(ServerPlayer p, Cue cue) {
        Noonworld.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), cue);
    }

    static void message(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("gui.noonworld." + key), true);
    }

    private static CompoundTag session(ServerPlayer p) {
        return DreamInventory.storage(p).getCompound(SESSION);
    }

    private static boolean dreaming(ServerPlayer p) {
        return p.level().dimension().location().toString().equals(session(p).getString("destination"));
    }

    private static void handle(ServerPlayer p, Request request) {
        if (p == null || !p.isAlive() || p.isSpectator()) return;
        switch (request.action) {
            case BEGIN -> {
                if (p.level().dimension() != Level.OVERWORLD || !p.isSleeping()
                        || !DreamWay.WOOD.knownBy(p) || !session(p).isEmpty()) return;
                p.getSleepingPos().ifPresent(pos -> BEDS.put(p, pos));
            }
            case CANCEL -> BEDS.remove(p);
            case ENTER -> {
                if (!enter(p, BEDS.remove(p), request.way, request.counts)) message(p, "failed");
            }
            case WAKE -> {
                if (!dreaming(p) || WAKING.containsKey(p)) return;
                if (session(p).getBoolean("shock")) {
                    CHECK.add(p);
                    return;
                }
                WAKING.put(p, new Wake(p.position(), p.level().getGameTime() + 100));
                CHECK.add(p);
                cue(p, Cue.WAKING);
            }
        }
    }

    private static boolean enter(ServerPlayer p, BlockPos bed, DreamWay route, int[] counts) {
        ServerLevel source = p.serverLevel(), target = p.server.getLevel(route.dimension);
        if (bed == null || target == null || !route.knownBy(p)
                || source.dimension() != Level.OVERWORLD || !session(p).isEmpty()
                || !bed.closerToCenterThan(p.position(), 5)
                || !source.getBlockState(bed).is(BlockTags.BEDS) || p.isPassenger() || p.isVehicle()
                || p.containerMenu != p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty()
                || route.price.state(p).active() < 1) return false;
        BlockPos arrival = entrance(target);
        if (arrival == null || !DreamPacking.accepts(p, counts)) return false;
        var data = new CompoundTag();
        data.putString("destination", route.dimension.location().toString());
        data.putString("price", route.price.id);
        data.putLong("bed", bed.asLong());
        data.putFloat("yaw", p.getYRot());
        data.putFloat("health", p.getHealth());
        p.getFoodData().addAdditionalSaveData(data);
        DreamInventory.pack(p, data, counts);
        DreamInventory.storage(p).put(SESSION, data);
        if (!move(p, target, Vec3.atBottomCenterOf(arrival), p.getYRot())) {
            DreamInventory.unpack(p, data, null, null);
            DreamInventory.storage(p).remove(SESSION);
            return false;
        }
        return true;
    }

    private static boolean safe(ServerLevel level, BlockPos pos) {
        if (!level.getWorldBorder().isWithinBounds(pos) || level.isOutsideBuildHeight(pos.above())) return false;
        var support = level.getBlockState(pos.below());
        if (!support.isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                || support.is(Blocks.MAGMA_BLOCK) || support.is(Blocks.CAMPFIRE)
                || support.is(Blocks.SOUL_CAMPFIRE) || support.is(Blocks.CACTUS)) return false;
        return level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above());
    }

    private static BlockPos nearby(ServerLevel level, BlockPos center) {
        for (var pos : BlockPos.withinManhattan(center, 5, 3, 5)) {
            if (safe(level, pos)) return pos.immutable();
        }
        return null;
    }

    private static BlockPos entrance(ServerLevel level) {
        var cached = ENTRANCES.get(level);
        if (cached != null && safe(level, cached)) return cached;
        for (var column : BlockPos.withinManhattan(BlockPos.ZERO, 6, 0, 6)) {
            // Query the chunk directly, including on the first visit to this dimension.
            var chunk = level.getChunkAt(column);
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    column.getX(), column.getZ()) + 1;
            var top = column.atY(y);
            if (safe(level, top)) {
                ENTRANCES.put(level, top);
                return top;
            }
        }
        return null;
    }

    private static Vec3 bedside(ServerPlayer p, ServerLevel home, BlockPos bed, float yaw) {
        var state = home.getBlockState(bed);
        if (state.getBlock() instanceof BedBlock) {
            var stand = BedBlock.findStandUpPosition(p.getType(), home, bed, state.getValue(BedBlock.FACING), yaw);
            if (stand.isPresent()) return stand.get();
        }
        var near = nearby(home, bed);
        return Vec3.atBottomCenterOf(near != null ? near : home.getSharedSpawnPos());
    }

    private static boolean move(ServerPlayer p, ServerLevel level, Vec3 pos, float yaw) {
        TRANSFERS.put(p, level.dimension());
        try {
            p.teleportTo(level, pos.x, pos.y, pos.z, yaw, 0);
            if (p.serverLevel() != level) return false;
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            p.setPortalCooldown();
            return true;
        } finally {
            TRANSFERS.remove(p);
        }
    }

    @SubscribeEvent
    public static void enderChest(PlayerInteractEvent.RightClickBlock event) {
        var level = event.getLevel();
        if (level.getBlockState(event.getPos()).is(Blocks.ENDER_CHEST)
                && DreamWay.find(level.dimension()) != null && ISOLATE_CHEST.get()) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void travel(EntityTravelToDimensionEvent event) {
        if (event.getEntity().level().isClientSide) return;
        var to = event.getDimension();
        var from = event.getEntity().level().dimension();
        if (from == to || DreamWay.find(from) == null && DreamWay.find(to) == null) return;
        if (!(event.getEntity() instanceof ServerPlayer p) || TRANSFERS.remove(p) != to) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void lethal(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !dreaming(p)) return;
        event.setCanceled(true);
        p.setHealth(1);
        p.invulnerableTime = 40;
        WAKING.remove(p);
        CHECK.add(p);
        var data = session(p);
        if (data.getBoolean("shock")) return;
        data.putBoolean("shock", true);
        data.putLong("death", p.blockPosition().asLong());
        data.putBoolean("drop", !p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY));
    }

    @SubscribeEvent
    public static void hurt(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getAmount() > 0) {
            BEDS.remove(p);
            interrupt(p);
        }
    }

    private static void interrupt(ServerPlayer p) {
        if (WAKING.remove(p) != null) {
            cue(p, Cue.INTERRUPTED);
            message(p, "interrupted");
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            CHECK.remove(p);
            BEDS.remove(p);
            WAKING.remove(p);
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) CHECK.add(p);
    }

    @SubscribeEvent
    public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) CHECK.add(p);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || CHECK.isEmpty()) return;
        // Transfers can fire another dimension event while processing this batch.
        for (ServerPlayer p : Set.copyOf(CHECK)) {
            CHECK.remove(p);
            if (!p.isAlive() || p.isRemoved()) continue;
            var level = p.serverLevel();
            var data = session(p);
            if (data.isEmpty()) {
                if (DreamWay.find(level.dimension()) != null) {
                    var home = p.server.overworld();
                    if (!move(p, home, Vec3.atBottomCenterOf(home.getSharedSpawnPos()), p.getYRot())) {
                        p.connection.disconnect(Component.translatable("gui.noonworld.failed"));
                    }
                }
                continue;
            }
            boolean shock = data.getBoolean("shock");
            Wake wake = WAKING.get(p);
            if (wake != null && p.position().distanceToSqr(wake.start) > .04) interrupt(p);
            if (shock || !dreaming(p) || wake != null && WAKING.containsKey(p) && level.getGameTime() >= wake.finish) {
                finish(p, data);
            } else if (WAKING.containsKey(p)) CHECK.add(p);
        }
    }

    private static void finish(ServerPlayer p, CompoundTag data) {
        var home = p.server.overworld();
        var bed = BlockPos.of(data.getLong("bed"));
        float yaw = data.getFloat("yaw");
        var pos = bedside(p, home, bed, yaw);
        var level = p.serverLevel();
        boolean shock = data.getBoolean("shock");
        BlockPos drop = data.getBoolean("drop") && dreaming(p) ? BlockPos.of(data.getLong("death")) : null;
        p.closeContainer();
        if (!move(p, home, pos, yaw)) {
            interrupt(p);
            // Leave the session intact. Retry only on another wake request or login.
            if (shock) message(p, "failed");
            return;
        }
        WAKING.remove(p);
        DreamInventory.unpack(p, data, drop == null ? null : level, drop);
        DreamInventory.storage(p).remove(SESSION);
        p.clearFire();
        p.setTicksFrozen(0);
        p.setAirSupply(p.getMaxAirSupply());
        p.getFoodData().readAdditionalSaveData(data);
        for (var soul : Soul.values()) {
            if (!soul.id.equals(data.getString("price"))) continue;
            var state = soul.state(p);
            if (state.active() > 0) soul.set(p, state.owned(), state.spent() + 1, state.sick());
        }
        p.setHealth(data.getFloat("health"));
        p.invulnerableTime = 40;
        Journal.awake(p, shock);
        cue(p, shock ? Cue.SHOCK : Cue.RETURNED);
    }
}
