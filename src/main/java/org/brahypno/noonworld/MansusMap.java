package org.brahypno.noonworld;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Shape;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** One cached map per focus state. Drawing and hit testing share the same contours. */
final class MansusMap extends SimpleTexture {
    static final int WIDTH = 1920, HEIGHT = 1080;
    static final Shape WOOD = wood();
    static final Shape WHITE = white();

    static Shape region(DreamWay way) {
        return switch (way) {
            case WOOD -> WOOD;
            case WHITE -> WHITE;
            default -> new java.awt.geom.Ellipse2D.Double(way.x - 85, way.y - 85, 170, 170);
        };
    }

    private final Shape region;

    MansusMap(Shape region) {
        super(ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "textures/gui/mansus.png"));
        this.region = region;
    }

    // Trace the ridges, river banks and cloud banks in the map's original coordinates.
    private static Shape wood() {
        Path2D p = new Path2D.Double();
        p.moveTo(1303, 1054);
        p.lineTo(1360, 748);
        p.lineTo(1406, 836);
        p.lineTo(1420, 795);
        p.lineTo(1442, 859);
        p.lineTo(1469, 816);
        p.lineTo(1487, 858);
        p.lineTo(1560, 692);
        p.lineTo(1632, 639);
        p.lineTo(1652, 658);
        p.lineTo(1652, 526);
        p.lineTo(1892, 724);
        p.lineTo(1892, 856);
        p.curveTo(1812, 854, 1738, 890, 1708, 948);
        p.curveTo(1668, 945, 1650, 979, 1648, 995);
        p.curveTo(1599, 978, 1555, 1021, 1534, 1054);
        p.closePath();
        return p;
    }

    private static Shape white() {
        Path2D p = new Path2D.Double();
        p.moveTo(358, 1054);
        p.quadTo(324, 987, 239, 995);
        p.lineTo(280, 861);
        p.lineTo(324, 951);
        p.lineTo(410, 800);
        p.lineTo(453, 867);
        p.lineTo(488, 791);
        p.lineTo(534, 878);
        p.lineTo(578, 834);
        p.lineTo(633, 860);
        p.curveTo(654, 826, 673, 808, 688, 768);
        p.curveTo(696, 662, 805, 649, 854, 742);
        p.quadTo(881, 765, 908, 743);
        p.lineTo(960, 887);
        p.lineTo(1001, 758);
        p.lineTo(1019, 800);
        p.lineTo(1091, 628);
        p.lineTo(1117, 716);
        p.lineTo(1135, 664);
        p.lineTo(1151, 700);
        p.lineTo(1171, 659);
        p.lineTo(1215, 748);
        p.lineTo(1257, 672);
        p.lineTo(1324, 818);
        p.lineTo(1266, 1054);
        p.closePath();
        return p;
    }

    // Illuminate the printed links and their termini instead of enclosing the
    // landscape in a stroke. The central medallion remains unobscured.
    private void illuminate(java.awt.Graphics2D brush) {
        Path2D lines = new Path2D.Double();
        if (region == WOOD) {
            lines.moveTo(1449, 874);
            lines.lineTo(1678, 699);
            lines.moveTo(1466, 907);
            lines.lineTo(1751, 824);
        } else {
            lines.moveTo(712, 801);
            lines.lineTo(505, 942);
            lines.moveTo(800, 782);
            lines.lineTo(1129, 845);
        }
        int x = region == WOOD ? 1419 : 753;
        int y = region == WOOD ? 912 : 776;
        lines.append(new java.awt.geom.Ellipse2D.Double(x - 48, y - 48, 96, 96), false);
        for (int width : new int[]{32, 20, 11, 4}) {
            brush.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            brush.setColor(new Color(0, 255, 0, width == 4 ? 240 : 34));
            brush.draw(lines);
        }
    }

    @Override
    protected TextureImage getTextureImage(ResourceManager resources) {
        try (var stream = resources.open(location)) {
            NativeImage pixels = NativeImage.read(stream);
            int w = pixels.getWidth(), h = pixels.getHeight();
            BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            if (region != null) {
                var brush = mask.createGraphics();
                try {
                    brush.scale((double) w / WIDTH, (double) h / HEIGHT);
                    brush.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    brush.clipRect(27, 26, 1865, 1028);
                    // Fade outward from the silhouette, keeping the paper border gray.
                    brush.setColor(new Color(255, 0, 0, 22));
                    for (int width = 66; width > 0; width -= 6) {
                        brush.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        brush.draw(region);
                    }
                    brush.setColor(Color.RED);
                    brush.fill(region);
                    if (region == WOOD || region == WHITE) illuminate(brush);
                } finally {
                    brush.dispose();
                }
            }
            // NativeImage uses ABGR. Red coverage preserves the illustration,
            // green coverage lights the route in its own hue.
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int pixel = pixels.getPixelRGBA(x, y);
                    int r = pixel & 255, g = pixel >> 8 & 255, b = pixel >> 16 & 255;
                    int gray = (3 * r + 6 * g + b) / 16;
                    int shape = mask.getRGB(x, y);
                    int alpha = shape >>> 24;
                    int rim = (shape >> 8 & 255) * alpha / 255;
                    int color = alpha - rim;
                    int base = gray * (255 - alpha);
                    int red = (base + r * color + (region == WOOD ? 158 : 255) * rim) / 255;
                    int green = (base + g * color + 250 * rim) / 255;
                    int blue = (base + b * color + (region == WOOD ? 229 : 202) * rim) / 255;
                    pixels.setPixelRGBA(x, y, 0xff000000 | blue << 16 | green << 8 | red);
                }
            }
            return new TextureImage(null, pixels);
        } catch (IOException e) {
            return new TextureImage(e);
        }
    }
}
