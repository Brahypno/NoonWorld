package org.brahypno.noonworld;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

@Mod(Noonworld.MODID)
@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public class Noonworld {
    public static final String MODID = "noonworld";
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(MODID, "aspects"), () -> "4", "4"::equals, "4"::equals);

    public Noonworld(FMLJavaModLoadingContext loadingContext) {
        var bus = loadingContext.getModEventBus();
        org.brahypno.noonworld.bounds.MarketGuard.ENTITIES.register(bus);
        org.brahypno.noonworld.bounds.Legion.register(bus);
        StudyMenu.register(bus);
        SoulDiscoveries.registerIcons(bus);
        InterwovenWood.register(bus);
        SoulEffect.register(bus);
        DreamTravel.register(loadingContext);
        loadingContext.registerConfig(
                net.minecraftforge.fml.config.ModConfig.Type.SERVER, SoulEffect.CONFIG, "noonworld-souls.toml");
        CHANNEL.messageBuilder(CompoundTag.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((tag, buf) -> buf.writeNbt(tag))
                .decoder(FriendlyByteBuf::readNbt)
                .consumerMainThread((tag, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> AspectScreen.receive(tag)))
                .add();
        CHANNEL.messageBuilder(RecipeAspects.Table.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RecipeAspects.Table::write)
                .decoder(RecipeAspects.Table::read)
                .consumerMainThread((table, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> AspectScreen.receiveRecipes(table)))
                .add();
    }

    @SubscribeEvent
    public static void starting(ServerAboutToStartEvent event) {
        RecipeAspects.rebuild(event.getServer());
    }

    @SubscribeEvent
    public static void reload(OnDatapackSyncEvent event) {
        // Forge also fires this event per login. Send only after the player has joined.
        if (event.getPlayer() != null) return;
        RecipeAspects.rebuild(event.getPlayerList().getServer());
        CHANNEL.send(PacketDistributor.ALL.noArg(), RecipeAspects.snapshot());
    }

    private static final Set<ServerPlayer> RECOVERING = new HashSet<>();
    private static boolean keepInventory;

    static void sync(ServerPlayer player) {
        sync(player, null);
    }

    static void sync(ServerPlayer player, Soul changed) {
        SoulEffect.refresh(player, changed);
        if (SoulRecovery.pending(player)) RECOVERING.add(player);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), Aspects.base(player).copy());
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), RecipeAspects.snapshot());
            SoulDiscoveries.login(player);
        }
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) RECOVERING.remove(player);
    }

    @SubscribeEvent
    public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        RECOVERING.clear();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var server = event.getServer();
        boolean keep = server.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        if (keep != keepInventory) {
            keepInventory = keep;
            server.getPlayerList().getPlayers().forEach(SoulEffect::updateWist);
        }
        if (RECOVERING.isEmpty()) return;
        // sync only adds deadlines. Only this iterator retires the finished ones.
        RECOVERING.removeIf(player -> player.isRemoved() || !SoulRecovery.tick(player));
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        var target = argument("target", EntityArgument.entity());
        for (Aspect aspect : Aspect.values()) {
            target.then(literal(aspect.id).then(argument("amount", IntegerArgumentType.integer(0))
                    .executes(ctx -> {
                        if (!(EntityArgument.getEntity(ctx, "target") instanceof LivingEntity living)) {
                            ctx.getSource().sendFailure(Component.translatable("argument.entity.notfound.entity"));
                            return 0;
                        }
                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                        Aspects.setInnate(living, aspect, amount);
                        ctx.getSource().sendSuccess(() -> living.getDisplayName().copy().append(" · ")
                                .append(aspect.label()).append(" " + amount), true);
                        return 1;
                    })));
        }
        var souls = argument("player", EntityArgument.player());
        for (Soul soul : Soul.values()) {
            souls.then(literal(soul.id)
                    .then(argument("owned", IntegerArgumentType.integer(soul == Soul.HEALTH ? 1 : 0, 64))
                    .then(argument("spent", IntegerArgumentType.integer(0, 64))
                    .then(argument("sick", IntegerArgumentType.integer(0, soul.malady == null ? 0 : 64)).executes(ctx -> {
                        var player = EntityArgument.getPlayer(ctx, "player");
                        int owned = IntegerArgumentType.getInteger(ctx, "owned");
                        int spent = IntegerArgumentType.getInteger(ctx, "spent");
                        int sick = IntegerArgumentType.getInteger(ctx, "sick");
                        if (spent + sick > owned) {
                            ctx.getSource().sendFailure(Component.translatable("command.noonworld.invalid_soul"));
                            return 0;
                        }
                        soul.set(player, owned, spent, sick);
                        ctx.getSource().sendSuccess(() -> player.getDisplayName().copy().append(" · ")
                                .append(soul.label()).append(" ").append(Component.translatable("command.noonworld.counts", owned, spent, sick)), true);
                        return 1;
                    })))));
        }
        event.getDispatcher().register(literal(MODID).requires(source -> source.hasPermission(2))
                .then(literal("soul").then(souls))
                .then(literal("set").then(target))
                .then(literal("get").then(argument("target", EntityArgument.entity()).executes(ctx -> {
                    if (!(EntityArgument.getEntity(ctx, "target") instanceof LivingEntity living)) {
                        ctx.getSource().sendFailure(Component.translatable("argument.entity.notfound.entity"));
                        return 0;
                    }
                    var text = living.getDisplayName().copy();
                    var gear = Aspects.equipped(living);
                    for (Aspect aspect : Aspect.values()) {
                        int base = Aspects.innate(living, aspect);
                        long extra = gear.getOrDefault(aspect, 0L);
                        int soul = Soul.contribution(living, aspect);
                        if (base + soul + extra > 0) text.append("  ").append(aspect.label())
                                .append(" " + (base + soul + extra) + " (" + base + " + " + soul + " + " + extra + ")");
                    }
                    ctx.getSource().sendSuccess(() -> text, false);
                    return 1;
                }))));
    }
}
