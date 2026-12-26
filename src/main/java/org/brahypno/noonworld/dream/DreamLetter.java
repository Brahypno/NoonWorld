package org.brahypno.noonworld.dream;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;
import org.brahypno.noonworld.Aspect;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class DreamLetter extends Item {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "dream_letter");

    private DreamLetter() {
        super(new Properties().stacksTo(1));
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.ITEM, ID, DreamLetter::new);
    }

    static ItemStack write(String author, Aspect hint) {
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(ID));
        stack.getOrCreateTag().putString("author", author);
        stack.getOrCreateTag().putString("hint", hint.id);
        return stack;
    }

    static String phase(ItemStack stack, long time) {
        if (stack.hasTag() && stack.getTag().getBoolean("remembered")) return "memory";
        long tick = Math.floorMod(time, 24000);
        if (tick >= 12500 && tick < 23000) return "night";
        return tick >= 11500 && tick < 12500 ? "dusk" : "day";
    }

    @Override
    public Component getName(ItemStack stack) {
        Long time = DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> LetterScreen::time);
        return Component.translatable("item.noonworld.dream_letter." + phase(stack, time == null ? 0 : time));
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        String phase = phase(stack, level == null ? 0 : level.getDayTime());
        tooltip.add(Component.translatable("dream.noonworld.tip." + phase).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LetterScreen.open(stack));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
