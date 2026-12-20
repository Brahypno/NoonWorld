package org.brahypno.noonworld;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum Aspect {
    KNOCK, LANTERN, FORGE, EDGE, WINTER, HEART, GRAIL, MOTH, SKY, ROSE, MOON, NECTAR, SCALE;

    public final String id = name().toLowerCase(Locale.ROOT);

    public Component label() {
        return Component.translatable("aspect.noonworld." + id);
    }
}
