package org.brahypno.noonworld;

import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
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
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Noonworld.MODID, value = Dist.CLIENT)
public final class AspectScreen extends Screen {
    private static final Component TITLE = Component.translatable("gui.noonworld.title");
    private static final EnumMap<Aspect, ResourceLocation> ICONS = new EnumMap<>(Aspect.class);
    private static final Aspect[] ASPECTS = Aspect.values();
    private static final int ROWS = 7;
    private static final int PER_PAGE = 2 * ROWS;
    private static final int PAGES = (ASPECTS.length + PER_PAGE - 1) / PER_PAGE;
    private final Screen parent;
    private int page;
    private Button previous, next;

    static {
        for (Aspect aspect : ASPECTS) {
            ICONS.put(aspect, ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "textures/gui/" + aspect.id + ".png"));
        }
    }

    static void drawIcon(GuiGraphics g, Aspect aspect, int x, int y) {
        g.blit(ICONS.get(aspect), x, y, 16, 16, 0f, 0f, 32, 32, 32, 32);
    }

    private AspectScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    static void receiveRecipes(RecipeAspects.Table table) {
        // An integrated server already owns the cache in this process.
        if (!Minecraft.getInstance().hasSingleplayerServer()) RecipeAspects.install(table);
    }

    static void receive(CompoundTag values) {
        var player = Minecraft.getInstance().player;
        if (player != null && values != null) Aspects.store(player, values);
    }

    @SubscribeEvent
    public static void inventory(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof InventoryScreen screen) {
            event.addListener(new InventoryTab(screen));
        } else if (event.getScreen() instanceof CreativeModeInventoryScreen screen) {
            event.addListener(new InventoryTab(screen));
        }
    }

    private static final class InventoryTab extends Button {
        private static final ResourceLocation TABS = ResourceLocation.fromNamespaceAndPath("minecraft",
                "textures/gui/container/creative_inventory/tabs.png");
        private static final ResourceLocation DREAM = ResourceLocation.fromNamespaceAndPath(
                Noonworld.MODID, "textures/gui/dream.png");
        private static final int TAB_HEIGHT = 28;
        private final AbstractContainerScreen<?> inventory;

        InventoryTab(AbstractContainerScreen<?> inventory) {
            super(0, 0, 26, 20, TITLE,
                    button -> Minecraft.getInstance().setScreen(new AspectScreen(inventory)), DEFAULT_NARRATION);
            this.inventory = inventory;
            setTooltip(Tooltip.create(TITLE));
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
            // Recipe book shifts and other mods' tab pages can change between frames.
            int left = inventory.getGuiLeft();
            int top = inventory.getGuiTop();
            height = 20;
            if (inventory instanceof CreativeModeInventoryScreen) {
                setPosition(left - width - 2, top + 4);
            } else {
                int end = left + inventory.getXSize() - width;
                int x = left;
                while (x <= end && occupied(x, top - TAB_HEIGHT)) x++;
                if (x <= end && top >= TAB_HEIGHT) {
                    height = TAB_HEIGHT;
                    setPosition(x, top - height);
                } else {
                    // A full top row leaves room beside the crafting header.
                    setPosition(left + 148, top + 4);
                }
            }
            super.render(g, mouseX, mouseY, delta);
        }

        private boolean occupied(int x, int y) {
            for (var child : inventory.children()) {
                if (child == this || !(child instanceof AbstractWidget w) || !w.visible) continue;
                if (x < w.getX() + w.getWidth() && x + width > w.getX()
                        && y < w.getY() + w.getHeight() && y + TAB_HEIGHT > w.getY()) return true;
            }
            return false;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
            if (height != TAB_HEIGHT) {
                super.renderWidget(g, mouseX, mouseY, delta);
                return;
            }
            // Only the portion above the inventory is visible on an inactive vanilla tab.
            int u = getX() == inventory.getGuiLeft() ? 0 : 26;
            g.blit(TABS, getX(), getY(), u, 0, width, TAB_HEIGHT);
            if (isHoveredOrFocused()) {
                g.fill(getX() + 3, getY() + 5, getX() + 23, getY() + 27, 0x30ffffff);
            }
            renderString(g, Minecraft.getInstance().font, 0xffffff);
        }

        @Override
        public void renderString(GuiGraphics g, Font font, int color) {
            int y = getY() + (height == TAB_HEIGHT ? 9 : 2);
            g.blit(DREAM, getX() + 5, y, 16, 16, 0f, 0f, 32, 32, 32, 32);
        }
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 + 89;
        boolean inDream = minecraft.level != null && DreamWay.find(minecraft.level.dimension()) != null;
        addRenderableWidget(Button.builder(Component.translatable("gui.noonworld.return"), b -> onClose())
                .bounds(cx - (inDream ? 106 : 53), y, inDream ? 102 : 106, 20).build());
        if (inDream) {
            addRenderableWidget(Button.builder(Component.translatable("gui.noonworld.awaken"), b -> {
                minecraft.setScreen(null);
                DreamTravel.send(DreamTravel.Action.WAKE);
            }).bounds(cx + 4, y, 102, 20).build());
        }
        if (PAGES > 1) {
            previous = addRenderableWidget(Button.builder(Component.literal("<"), b -> showPage(page - 1))
                    .bounds(cx - 152, y, 26, 20).build());
            next = addRenderableWidget(Button.builder(Component.literal(">"), b -> showPage(page + 1))
                    .bounds(cx + 126, y, 26, 20).build());
            showPage(page);
        }
    }

    private void showPage(int target) {
        page = Math.max(0, Math.min(target, PAGES - 1));
        previous.active = page > 0;
        next.active = page + 1 < PAGES;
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
        g.fill(cx - 160, cy - 115, cx + 160, cy + 115, 0xffbc985f);
        g.fillGradient(cx - 159, cy - 114, cx + 159, cy + 114, 0xff302638, 0xff151420);
        g.drawCenteredString(font, title, cx, cy - 106, 0xffe2a5);
        if (PAGES > 1) {
            String counter = (page + 1) + " / " + PAGES;
            g.drawString(font, counter, cx + 152 - font.width(counter), cy - 106, 0xb9adc5);
        }
        var gear = Aspects.equipped(minecraft.player);
        Component tooltip = null;
        int first = page * PER_PAGE;
        int countOnPage = Math.min(PER_PAGE, ASPECTS.length - first);
        for (int i = 0; i < countOnPage; i++) {
            Aspect aspect = ASPECTS[first + i];
            int x = cx - 152 + (i / ROWS) * 156;
            int y = cy - 55 + (i % ROWS) * 20;
            int base = Aspects.innate(minecraft.player, aspect);
            long extra = gear.getOrDefault(aspect, 0L);
            int soulPower = Soul.contribution(minecraft.player, aspect);
            long total = (long) base + soulPower + extra;
            boolean hover = mx >= x && mx < x + 148 && my >= y && my < y + 18;
            g.fill(x, y, x + 148, y + 18, hover ? 0xff57425a : 0xff191723);
            drawIcon(g, aspect, x + 2, y + 1);
            String count = Long.toString(total);
            int right = x + 144 - font.width(count);
            g.drawString(font, font.plainSubstrByWidth(aspect.label().getString(), right - x - 24), x + 22, y + 5, 0xeadfce);
            g.drawString(font, count, right, y + 5, total == 0 ? 0x978ba3 : 0xffdb85);
            if (hover) tooltip = Component.translatable("gui.noonworld.source", base, soulPower, extra);
        }
        super.render(g, mx, my, delta);
        for (Soul soul : Soul.values()) {
            int x = cx - 152 + soul.ordinal() * 34;
            int y = cy - 92;
            var state = soul.state(minecraft.player);
            int owned = state.owned();
            int active = state.active();
            boolean hover = mx >= x && mx < x + 32 && my >= y && my < y + 32;
            int rim = hover ? 0xffffe2a5 : state.sick() > 0 ? 0xffeb6f6f : active > 0 ? 0xffbc985f : owned > 0 ? 0xffad5656 : 0xff595062;
            g.fill(x - 1, y - 1, x + 33, y + 33, rim);
            var icon = ResourceLocation.fromNamespaceAndPath(Noonworld.MODID,
                    "textures/gui/soul/" + soul.id + (state.sick() > 0 ? "_sick" : active > 0 ? "" : "_gray") + ".png");
            g.blit(icon, x, y, 32, 32, 0f, 0f, 32, 32, 32, 32);
            if (owned > 1) {
                String number = Integer.toString(owned);
                g.drawString(font, number, x + 32 - font.width(number), y + 23, 0xffffff);
            }
            if (hover) {
                var lines = new java.util.ArrayList<Component>();
                var status = owned == 0 ? Component.translatable("gui.noonworld.unknown")
                        : state.spent() == owned ? Component.translatable("gui.noonworld.spent", owned)
                        : Component.translatable("gui.noonworld.available", active, owned);
                lines.add(soul.label().copy().append(" · ").append(status));
                if (owned == 0 || active > 0) {
                    var detail = Component.translatable("gui.noonworld.each");
                    for (Aspect aspect : ASPECTS) {
                        if (soul.powers.containsKey(aspect))
                            detail.append("  ").append(aspect.label()).append(" " + soul.powers.get(aspect));
                    }
                    lines.add(detail);
                }
                if (state.sick() > 0)
                    lines.add(Component.translatable("gui.noonworld.sick", state.sick(), soul.malady.label())
                            .withStyle(net.minecraft.ChatFormatting.RED));
                if (state.spent() > 0) {
                    long ticks = (long) Math.ceil(state.recovery() - minecraft.level.getGameTime());
                    lines.add(Component.translatable("gui.noonworld.recovery", state.spent(), Math.max(0, (ticks + 19) / 20)));
                }
                SoulEffect.describe(minecraft.player, soul, lines);
                if (soul == Soul.TRIST || state.spent() > 0) {
                    long percent = Math.round(SoulRecovery.rate(minecraft.player) * 100);
                    lines.add(Component.translatable("attribute.noonworld.soul_recovery_rate")
                            .append(" " + percent + "%").withStyle(net.minecraft.ChatFormatting.AQUA));
                }
                g.renderComponentTooltip(font, lines, mx, my);
            }
        }
        // The last cell of the second column is spare with thirteen aspects.
        var journal = new Journal(minecraft.player);
        var memories = journal.memories();
        int count = Math.max(journal.capacity(), memories.size());
        int start = cx + 78 - 8 * count;
        int top = cy + 66;
        g.fill(cx+4, top+7, cx+152, top+8, 0xffbc985f);
        for (int i=0; i<count; i++) {
            int x = start + 16*i;
            g.fill(x+6, top+5, x+10, top+10, 0xffbc985f);
            if (i >= memories.size()) continue;
            var m = memories.get(i);
            drawIcon(g, m.aspect, x, top);
            if (journal.pinned(m)) g.fill(x, top+16, x+16, top+17, 0xffed647a);
            if (mx>=x && mx<x+16 && my>=top && my<top+16)
                tooltip = StudyScreen.text(m.id).copy().append(" · ").append(m.aspect.label())
                        .append(" " + m.power + "  " + (journal.remaining(m)+19)/20 + "s");
        }
        if (tooltip != null) g.renderTooltip(font, tooltip, mx, my);
    }
}
