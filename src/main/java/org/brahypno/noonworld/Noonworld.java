package org.brahypno.noonworld;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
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
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(MODID, "aspects"), () -> "2", "2"::equals, "2"::equals);

    public Noonworld() {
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

    static void sync(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), Aspects.base(player).copy());
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), RecipeAspects.snapshot());
            sync(player);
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
        event.getDispatcher().register(literal(MODID).requires(source -> source.hasPermission(2))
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
                        if (base + extra > 0) text.append("  ").append(aspect.label())
                                .append(" " + (base + extra) + " (" + base + " + " + extra + ")");
                    }
                    ctx.getSource().sendSuccess(() -> text, false);
                    return 1;
                }))));
    }
}
