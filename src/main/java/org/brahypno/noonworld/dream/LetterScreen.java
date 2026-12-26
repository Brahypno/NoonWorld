package org.brahypno.noonworld.dream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.brahypno.noonworld.Aspect;

final class LetterScreen extends Screen {
    private final ItemStack letter;
    private final Component text;
    private final Component signature;

    static long time() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0L : level.getDayTime();
    }

    static void open(ItemStack stack) {
        Minecraft.getInstance().setScreen(new LetterScreen(stack.copy()));
    }

    private LetterScreen(ItemStack letter) {
        super(letter.getHoverName());
        this.letter = letter;
        var tag = letter.getOrCreateTag();
        var hint = Aspect.LANTERN;
        for (Aspect option : WoodDream.HINTS) if (option.id.equals(tag.getString("hint"))) hint = option;
        text = tag.getBoolean("remembered") ? Component.translatable("dream.noonworld.page.memory")
                : Component.translatable("dream.noonworld.page.night", Component.translatable("dream.noonworld.hint." + hint.id));
        signature = Component.literal("— " + tag.getString("author"));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int w = Math.min(228, width - 36);
        int h = Math.max(154, font.wordWrapHeight(text, w - 36) + 64);
        int x = (width - w) / 2, y = (height - h) / 2;
        g.fill(x + 3, y + 4, x + w + 3, y + h + 4, 0x730e0c08);
        g.fill(x, y, x + w, y + h, 0xffb39b70);
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xfff4edd5, 0xffe5d4b0);
        g.fill(x + 1, y + h / 2, x + w - 1, y + h / 2 + 1, 0x148b6d45);
        for (int i = 0; i < 3; i++) {
            int dx = x + 10 + 8 * i;
            int dy = y + h - 13 - i * 3;
            g.fill(dx, dy, dx + 5, dy + 6, 0x24997846);
        }
        long tick = Math.floorMod(time(), 24000);
        float ink = switch (DreamLetter.phase(letter, tick)) {
            case "memory" -> 1f;
            case "night" -> Mth.clamp((23000 - tick) / 250f, 0f, 1f);
            case "dusk" -> (tick - 11500) / 1000f;
            default -> 0f;
        };
        // Interpolate against the paper: the vanilla font treats very low alpha as opaque.
        int color = net.minecraft.util.FastColor.ARGB32.color(255, (int) (237 - ink * 194),
                (int) (224 - ink * 186), (int) (194 - ink * 163));
        if (ink > 0) {
            g.drawWordWrap(font, text, x + 18, y + 20, w - 36, color);
            g.drawString(font, signature, x + w - 18 - font.width(signature), y + h - 25, color, false);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
