package org.brahypno.noonworld;

import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Noonworld.MODID, value = Dist.CLIENT)
public final class AspectTooltip {
    private static final String KEY = "tooltip.noonworld.aspect";
    private static final int ICON = 16;
    private static final int GAP = 6;
    private static final int PER_ROW = 4;

    private record Entry(Aspect aspect, String count) {}

    // Keep names available to text-only renderers, search indexes and narration.
    @SubscribeEvent
    public static void append(ItemTooltipEvent event) {
        Aspects.provided(event.getItemStack()).forEach((aspect, level) ->
                event.getToolTip().add(Component.translatable(KEY, aspect.label(), level)
                        .withStyle(ChatFormatting.GOLD)));
    }

    private static Entry entry(FormattedText text) {
        if (!(text instanceof Component line) || !line.getSiblings().isEmpty()
                || !(line.getContents() instanceof TranslatableContents content)
                || !KEY.equals(content.getKey())) return null;
        Object[] args = content.getArgs();
        if (args.length != 2 || !(args[1] instanceof Integer level)) return null;
        for (Aspect aspect : Aspect.values()) {
            if (aspect.label().equals(args[0])) return new Entry(aspect, level.toString());
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void gather(RenderTooltipEvent.GatherComponents event) {
        if (Screen.hasShiftDown()) return;
        var lines = event.getTooltipElements();
        for (int i = 0; i < lines.size(); i++) {
            Entry first = entry(lines.get(i).left().orElse(null));
            if (first == null) continue;
            List<Entry> row = new ArrayList<>(PER_ROW);
            row.add(first);
            while (row.size() < PER_ROW && i + row.size() < lines.size()) {
                Entry next = entry(lines.get(i + row.size()).left().orElse(null));
                if (next == null) break;
                row.add(next);
            }
            // Do not consume intervening lines added by other mods.
            lines.subList(i + 1, i + row.size()).clear();
            lines.set(i, Either.right(new Row(row)));
        }
    }

    private record Row(List<Entry> entries) implements TooltipComponent, ClientTooltipComponent {
        @Override
        public int getHeight() {
            return ICON + 2;
        }

        @Override
        public int getWidth(Font font) {
            int width = -GAP;
            for (var e : entries) width += ICON + 2 + font.width(e.count) + GAP;
            return width;
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            for (var e : entries) {
                AspectScreen.drawIcon(graphics, e.aspect, x, y + 1);
                x += ICON + 2;
                graphics.drawString(font, e.count, x, y + (getHeight() - font.lineHeight) / 2, 0xffd580);
                x += font.width(e.count) + GAP;
            }
        }
    }

    @Mod.EventBusSubscriber(modid = Noonworld.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterClientTooltipComponentFactoriesEvent event) {
            event.register(Row.class, row -> row);
        }
    }
}
