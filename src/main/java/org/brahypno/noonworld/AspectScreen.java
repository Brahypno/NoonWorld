package org.brahypno.noonworld;

import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Noonworld.MODID, value = Dist.CLIENT)
public final class AspectScreen extends Screen {
    private static final Component TITLE = Component.translatable("gui.noonworld.title");
    private static final EnumMap<Aspect, ResourceLocation> ICONS = new EnumMap<>(Aspect.class);
    private final Screen parent;

    static {
        for (Aspect aspect : Aspect.values()) {
            ICONS.put(aspect, ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "textures/gui/" + aspect.id + ".png"));
        }
    }

    private static void drawIcon(GuiGraphics g, Aspect aspect, int x, int y) {
        g.blit(ICONS.get(aspect), x, y, 16, 16, 0f, 0f, 32, 32, 32, 32);
    }

    private AspectScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    static void receive(CompoundTag values) {
        var player = Minecraft.getInstance().player;
        if (player != null && values != null) Aspects.store(player, values);
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        Aspects.provided(event.getItemStack()).forEach((aspect, value) ->
                event.getToolTip().add(aspect.label().copy().append(" " + value).withStyle(net.minecraft.ChatFormatting.GOLD)));
    }

    @SubscribeEvent
    public static void inventory(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        boolean creative = screen instanceof CreativeModeInventoryScreen;
        if (!creative && !(screen instanceof InventoryScreen)) return;
        // Re-evaluate position when the recipe book shifts the inventory.
        Button button = new Button(0, 0, 18, 18, TITLE,
                b -> Minecraft.getInstance().setScreen(new AspectScreen(screen)), text -> text.get()) {
            @Override
            public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
                setPosition(screen.getGuiLeft() + (creative ? -20 : 152), screen.getGuiTop() + 4);
                g.fill(getX(), getY(), getX() + 18, getY() + 18, isHoveredOrFocused() ? 0xffffdb8a : 0xff94785a);
                g.fill(getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0xff211b2a);
                drawIcon(g, Aspect.LANTERN, getX() + 1, getY() + 1);
            }
        };
        button.setTooltip(Tooltip.create(TITLE));
        event.addListener(button);
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("gui.noonworld.return"), b -> onClose())
                .bounds(width / 2 + 6, height / 2 + 49, 106, 20).build());
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        renderBackground(g);
        if (minecraft.player == null) return;
        int cx = width / 2, cy = height / 2;
        g.fill(cx - 122, cy - 102, cx + 122, cy + 102, 0xffbc985f);
        g.fillGradient(cx - 121, cy - 101, cx + 121, cy + 101, 0xff302638, 0xff151420);
        g.drawCenteredString(font, title, cx, cy - 91, 0xffe2a5);
        g.drawCenteredString(font, Component.translatable("gui.noonworld.hint"), cx, cy + 82, 0xb9adc5);
        var gear = Aspects.equipped(minecraft.player);
        Component tooltip = null;
        for (Aspect aspect : Aspect.values()) {
            int i = aspect.ordinal();
            int x = cx - 112 + (i / 7) * 118;
            int y = cy - 71 + (i % 7) * 20;
            int base = Aspects.innate(minecraft.player, aspect);
            long extra = gear.getOrDefault(aspect, 0L);
            long total = base + extra;
            boolean hover = mx >= x && mx < x + 106 && my >= y && my < y + 18;
            g.fill(x, y, x + 106, y + 18, hover ? 0xff57425a : 0xff191723);
            drawIcon(g, aspect, x + 2, y + 1);
            String count = Long.toString(total);
            int right = x + 102 - font.width(count);
            g.drawString(font, font.plainSubstrByWidth(aspect.label().getString(), right - x - 24), x + 22, y + 5, 0xeadfce);
            g.drawString(font, count, right, y + 5, total == 0 ? 0x978ba3 : 0xffdb85);
            if (hover) tooltip = Component.translatable("gui.noonworld.source", base, extra);
        }
        super.render(g, mx, my, delta);
        if (tooltip != null) g.renderTooltip(font, tooltip, mx, my);
    }
}
