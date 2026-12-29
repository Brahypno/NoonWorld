package org.brahypno.noonworld;


import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Noonworld.MODID, value = Dist.CLIENT)
public final class DreamScreen extends Screen {
    private static final ResourceLocation GRAY = texture("mansus_gray");
    private static final ResourceLocation BEDSIDE = texture("bedside_frame");
    private static final int FADE_OUT_MS = 550;
    private static final int FADE_IN_MS = 750;
    private static final int GOLD = 0xffffda93;
    private static final int INK = 0xff151522;
    private static final int MUTED = 0xffb4a8bd;
    private final DreamPacking plan;
    private DreamWay way;
    private DreamWay highlighted;
    private int left, top, mapWidth, mapHeight;
    private boolean submitted;
    private static DreamTravel.Cue animation;
    private static long began;

    static void cue(DreamTravel.Cue cue) {
        animation = cue;
        began = Util.getMillis();
    }

    @SubscribeEvent
    public static void overlay(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        if (animation == null) return;
        long elapsed = Util.getMillis() - began;
        float opacity = switch (animation) {
            case WAKING -> Math.min(.95f, elapsed / 5000f);
            case INTERRUPTED -> 0;
            case SHOCK, RETURNED -> 1f - elapsed / 950f;
        };
        if (opacity <= 0 && elapsed > 0 || elapsed > 7000) {
            animation = null;
            return;
        }
        int tint = animation == DreamTravel.Cue.SHOCK ? 0x101020 : 0xfff6da;
        var g = event.getGuiGraphics();
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * opacity) << 24 | tint);
    }

    private void enter() {
        if (!available(way) || submitted) return;
        submitted = true;
        Noonworld.CHANNEL.sendToServer(new DreamTravel.Request(DreamTravel.Action.ENTER, way, plan.selected.clone()));
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean fadingOut;
    private long fadeStart;

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "textures/gui/" + name + ".png");
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.noonworld." + key, args);
    }

    @SubscribeEvent
    public static void sleep(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InBedChatScreen bed)) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD
                || !DreamWay.WOOD.knownBy(mc.player)) return;
        for (var child : bed.children()) {
            if (child instanceof Button wake && wake.getMessage().equals(Component.translatable("multiplayer.stopSleeping"))) {
                event.addListener(Button.builder(text("dream"), button -> {
                    if (mc.player == null || !mc.player.isSleeping()) return;
                    DreamTravel.send(DreamTravel.Action.BEGIN);
                    bed.onClose(); // Vanilla STOP_SLEEPING cancels the server's countdown too.
                    mc.setScreen(new DreamScreen(new DreamPacking(mc.player)));
                }).bounds(wake.getX(), wake.getY() - wake.getHeight() - 2, wake.getWidth(), wake.getHeight()).build());
                return;
            }
        }
    }

    private DreamScreen(DreamPacking plan) {
        super(text("mansus"));
        this.plan = plan;
    }

    @Override
    public void added() {
        // Keep the last bed view in memory so the server can wake us immediately
        // without showing the camera snapping upright behind the fade.
        var mc = Minecraft.getInstance();
        mc.getTextureManager().register(BEDSIDE, new DynamicTexture(Screenshot.takeScreenshot(mc.getMainRenderTarget())));
        fadingOut = true;
        fadeStart = Util.getMillis();
    }

    private void releaseBedView() {
        if (fadingOut) {
            minecraft.getTextureManager().release(BEDSIDE);
            fadingOut = false;
        }
    }

    @Override
    public void removed() {
        releaseBedView();
        if (!submitted && minecraft.getConnection() != null) DreamTravel.send(DreamTravel.Action.CANCEL);
        super.removed();
    }

    @Override
    protected void init() {
        if (fadingOut) return;
        if (way == null) {
            mapWidth = Math.min(width - 12, (height - 38) * 16 / 9);
            mapHeight = mapWidth * 9 / 16;
            left = (width - mapWidth) / 2;
            top = (height - 28 - mapHeight) / 2;
            for (DreamWay route : DreamWay.values()) {
                if (highlighted == null && available(route)) highlighted = route;
                addRenderableWidget(new Region(route));
            }
            addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose())
                    .bounds(width / 2 - 40, height - 25, 80, 20).build());
        } else {
            left = width / 2 - 157;
            top = height / 2 - 111;
            addRenderableWidget(Button.builder(text("routes"), b -> onClose())
                    .bounds(left + 8, top + 193, 92, 20).build());
            addRenderableWidget(Button.builder(text("enter"), b -> enter())
                    .bounds(left + 215, top + 193, 90, 20).build());
        }
    }

    @Override
    public void onClose() {
        if (way == null) super.onClose();
        else {
            way = null;
            rebuildWidgets();
        }
    }

    private boolean known(DreamWay route) {
        return minecraft.player != null && minecraft.player.connection.levels().contains(route.dimension)
                && route.knownBy(minecraft.player);
    }

    private boolean available(DreamWay route) {
        return known(route) && route.price.state(minecraft.player).active() > 0;
    }

    private void map(GuiGraphics g, int mx, int my) {
        if (highlighted != null && !available(highlighted)) highlighted = null;
        for (var child : children()) {
            if (child instanceof Region region && region.isMouseOver(mx, my)) {
                if (available(region.route)) highlighted = region.route;
                break;
            }
        }
        ResourceLocation id = highlighted == null ? GRAY : highlighted.map;
        var manager = minecraft.getTextureManager();
        if (manager.getTexture(id, null) == null) {
            manager.register(id, new MansusMap(highlighted == null ? null : MansusMap.region(highlighted)));
        }
        g.blit(id, left, top, mapWidth, mapHeight, 0f, 0f, MansusMap.WIDTH, MansusMap.HEIGHT,
                MansusMap.WIDTH, MansusMap.HEIGHT);
    }

    private final class Region extends Button {
        private final DreamWay route;
        Region(DreamWay route) {
            super(left + route.x * mapWidth / 1920 - Math.max(26, mapWidth / 15),
                    top + route.y * mapHeight / 1080 - 20, Math.max(26, mapWidth / 15) * 2, 40,
                    route.label, b -> {
                        if (available(route)) {
                            highlighted = route;
                            way = route;
                            rebuildWidgets();
                        }
                    }, DEFAULT_NARRATION);
            this.route = route;
        }

        @Override
        public boolean isMouseOver(double mx, double my) {
            return MansusMap.region(route).contains((mx - left) * MansusMap.WIDTH / mapWidth,
                    (my - top) * MansusMap.HEIGHT / mapHeight)
                    || mx >= getX() && mx < getX() + getWidth() && my >= getY() - 18 && my < getY();
        }

        @Override
        protected boolean clicked(double mx, double my) {
            return isMouseOver(mx, my);
        }

        @Override
        public void setFocused(boolean focused) {
            super.setFocused(focused);
            if (focused && available(route)) highlighted = route;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            int x = getX(), y = getY(), w = getWidth(), cx = x + w / 2;
            boolean lit = route == highlighted;
            int color = lit ? GOLD : 0xffbbbbbb;
            int labelWidth = Math.max(w, font.width(route.label) + 26);
            int lx = cx - labelWidth / 2;
            g.fill(lx, y - 18, lx + labelWidth, y, lit ? 0xdb141629 : 0x99121212);
            if (lit) g.fill(lx, y - 1, lx + labelWidth, y, route == DreamWay.WOOD ? 0xff9efae5 : GOLD);
            g.blit(lit ? route.icon : route.grayIcon, lx + 2, y - 17, 16, 16, 0f, 0f, 32, 32, 32, 32);
            g.drawCenteredString(font, route.label, cx + 8, y - 13, color);
            if (!available(route)) g.fill(lx + 2, y - 17, lx + 18, y - 1, 0x99000000);
            if (isMouseOver(mx, my)) {
                g.drawCenteredString(font, known(route) ? text(available(route) ? "cost" : "lack", route.price.label()) : text("waiting"),
                        DreamScreen.this.width / 2, top + 9, 0xffffffff);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        if (fadingOut) {
            long elapsed = Util.getMillis() - fadeStart;
            if (elapsed < FADE_OUT_MS) {
                g.blit(BEDSIDE, 0, 0, width, height, 0f, 0f, 1, 1, 1, 1);
                shade(g, (float) elapsed / FADE_OUT_MS);
                return;
            }
            releaseBedView();
            rebuildWidgets();
            fadeStart = -1;
        }
        g.fill(0, 0, width, height, INK);
        if (way == null) {
            map(g, mx, my);
        } else {
            packing(g, mx, my);
        }
        super.render(g, mx, my, delta);
        // Start the reveal after the first map texture has loaded.
        if (fadeStart < 0) fadeStart = Util.getMillis();
        long elapsed = Util.getMillis() - fadeStart;
        if (elapsed < FADE_IN_MS) shade(g, 1f - (float) elapsed / FADE_IN_MS);
    }

    private void shade(GuiGraphics g, float t) {
        int alpha = Math.round(255 * t * t * (3 - 2 * t));
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(0, 0, width, height, alpha << 24 | 0x101020);
        g.pose().popPose();
    }

    private int x(int i) {
        return left + (i < 36 ? 115 + i % 9 * 21 : 16 + (i == 40 ? 32 : (39 - i) % 2 * 34));
    }

    private int y(int i) {
        return top + (i < 9 ? 158 : i < 36 ? 89 + (i / 9 - 1) * 21 : i == 40 ? 158 : 89 + (39 - i) / 2 * 30);
    }

    private int slot(double mx, double my) {
        for (int i = 0; i < plan.items.length; i++) {
            if (!plan.items[i].isEmpty() && mx >= x(i) - 2 && mx < x(i) + 18
                    && my >= y(i) - 2 && my < y(i) + 18) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = way == null ? -1 : slot(mx, my);
        if (i < 0 || button != 0) return super.mouseClicked(mx, my, button);
        plan.select(i, plan.selected[i] == 0 ? plan.maximum[i] : 0);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        int i = way == null ? -1 : slot(mx, my);
        if (i < 0) return super.mouseScrolled(mx, my, amount);
        plan.select(i, plan.selected[i] + (int) Math.signum(amount));
        return true;
    }

    private void packing(GuiGraphics g, int mx, int my) {
        g.fillGradient(left, top, left + 314, top + 222, 0xff35283e, 0xff1a1726);
        g.renderOutline(left, top, 314, 222, 0xffbc985f);
        g.blit(way.icon, left + 10, top + 9, 16, 16, 0f, 0f, 32, 32, 32, 32);
        g.drawString(font, way.label, left + 30, top + 13, GOLD);
        g.drawString(font, text("plan"), left + 114, top + 13, GOLD);
        int hovered = slot(mx, my);
        int[] preview = plan.preview(hovered);
        int universal = DreamPacking.UNIVERSAL;
        int total = DreamTravel.UNIVERSAL.get();
        if (DreamTravel.LIMIT.get() && total > 0) g.fill(left + 10, top + 52, left + 102, top + 53, 0xff806348);
        for (int i = 0; DreamTravel.LIMIT.get() && i < Math.min(5, total); i++) {
            int cx = left + 24 + i * 16;
            for (int dy = -5; dy <= 5; dy++) {
                int radius = 5 - Math.abs(dy), y = top + 52 + dy;
                g.fill(cx - radius, y, cx + radius + 1, y + 1, GOLD);
                if (i * total >= preview[universal] * Math.min(5, total) && radius > 0) {
                    g.fill(cx - radius + 1, y, cx + radius, y + 1, INK);
                }
            }
        }
        for (int i = 0; DreamTravel.LIMIT.get() && i < universal; i++) {
            int px = left + 114 + i % 7 * 28, py = top + 29 + i / 7 * 26;
            AspectScreen.drawIcon(g, DreamPacking.POWERS[i], px, py);
            int value = preview[i];
            if (plan.remaining[i] == 0 && value == 0) g.fill(px, py, px + 16, py + 16, 0xbb151420);
            g.drawCenteredString(font, String.valueOf(value), px + 8, py + 16,
                    value != plan.remaining[i] ? 0xff92e9c6 : value == 0 ? MUTED : GOLD);
        }
        for (int i = 0; i < plan.items.length; i++) {
            int px = x(i), py = y(i), n = plan.selected[i];
            var stack = plan.items[i];
            g.fill(px - 2, py - 2, px + 18, py + 18, INK);
            g.renderOutline(px - 2, py - 2, 20, 20, hovered == i ? 0xffffffff : n > 0 ? GOLD : 0xff695472);
            if (stack.isEmpty()) continue;
            g.renderItem(stack, px, py);
            g.renderItemDecorations(font, stack, px, py, n > 0 && stack.getCount() > 1 ? String.valueOf(n) : null);
            g.pose().pushPose();
            g.pose().translate(0, 0, 210);
            if (plan.maximum[i] == 0) {
                g.fill(px, py, px + 16, py + 16, 0xbb181122);
                for (int d = 0; d < 16; d++) g.fill(px + d, py + 15 - d, px + d + 1, py + 16 - d, 0xffd27b80);
            } else if (n > 0) g.fill(px - 1, py - 1, px + 3, py + 3, GOLD);
            g.pose().popPose();
        }
        if (DreamTravel.LIMIT.get() && mx >= left + 10 && mx < left + 102 && my >= top + 45 && my < top + 60) {
            g.renderTooltip(font, text("universal", preview[universal], total), mx, my);
        } else if (hovered >= 0) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(plan.items[hovered].getHoverName());
            plan.powers(hovered).forEach((a, n) -> tooltip.add(a.label().copy().append(" " + n)));
            int max = plan.maximum[hovered];
            if (max == 0) tooltip.add(text(plan.powers(hovered).isEmpty() ? "none" : "short").copy().withStyle(ChatFormatting.RED));
            else tooltip.add(text("max", max));
            g.renderComponentTooltip(font, tooltip, mx, my);
        }
    }
}
