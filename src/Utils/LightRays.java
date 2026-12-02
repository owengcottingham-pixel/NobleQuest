package Utils;

import Engine.GraphicsHandler;
import Engine.ScreenManager;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Random;
import java.util.function.IntPredicate;

public final class LightRays {
    private static final int SPACING = 1150, IMAGE_WIDTH = 420, IMAGE_HEIGHT = 820;
    private static final float PARALLAX = 0.8f;
    private static BufferedImage[] images;

    private LightRays() {
    }

    private static BufferedImage makeRay(int seed) {
        Random rnd = new Random(seed);
        BufferedImage img = new BufferedImage(IMAGE_WIDTH, IMAGE_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        float x0 = 70 + rnd.nextInt(40), slant = 170 + rnd.nextInt(80), topWidth = 100 + rnd.nextInt(60);
        float p1 = rnd.nextFloat() * 6, p2 = rnd.nextFloat() * 6;
        for (int y = 0; y < IMAGE_HEIGHT; y++) {
            float t = y / (float) IMAGE_HEIGHT;
            float center = x0 + slant * t, half = topWidth / 2f * (1 + 0.7f * t);
            float fade = (float) Math.pow(1 - t, 1.15) * Math.min(1, t / 0.06f);
            for (int x = 0; x < IMAGE_WIDTH; x++) {
                float d = Math.abs(x - center) / half;
                if (d >= 1) continue;
                float profile = (float) Math.pow(Math.cos(d * Math.PI / 2), 2);
                float dapple = 0.7f + 0.3f * (float) (Math.sin((x - center) * 0.09 + p1 + t * 3) * Math.sin(y * 0.021 + p2));
                int alpha = Math.round(46 * profile * fade * dapple);
                if (alpha > 0) {
                    img.setRGB(x, y, (alpha << 24) | (255 << 16) | (248 << 8) | 214);
                }
            }
        }
        return img;
    }

    public static void draw(GraphicsHandler graphicsHandler, int camX, int tick, IntPredicate visibleAtTile) {
        if (images == null) {
            images = new BufferedImage[] { makeRay(3), makeRay(8), makeRay(21) };
        }
        int screenW = ScreenManager.getScreenWidth(), screenH = ScreenManager.getScreenHeight();
        float shifted = camX * PARALLAX;
        Graphics2D g = graphicsHandler.getGraphics();
        Composite old = g.getComposite();
        for (int i = (int) ((shifted - IMAGE_WIDTH) / SPACING); i <= (shifted + screenW) / SPACING; i++) {
            int n = i * 73856093 ^ 4 * 19349663;
            n ^= n >>> 13;
            n *= 0x5bd1e995;
            int hash = (n ^ (n >>> 15)) & 0x7fffffff;
            int screenX = Math.round(i * SPACING + hash % 400 - shifted);
            int worldTile = (screenX + camX + IMAGE_WIDTH / 2) / 48;
            if (!visibleAtTile.test(worldTile)) continue;
            float breathe = 0.8f + 0.2f * (float) Math.sin(tick * 0.012 + i * 1.7);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, breathe));
            graphicsHandler.drawImage(images[Math.abs(i) % images.length], screenX, 0,
                IMAGE_WIDTH, Math.max(IMAGE_HEIGHT, screenH));
        }
        g.setComposite(old);
    }
}
