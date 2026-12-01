package Level;

import Engine.GraphicsHandler;
import Engine.ScreenManager;
import GameObject.Rectangle;

import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.Iterator;

// Little numbers that pop up over an enemy when you hit it, float up, and fade out.
// Sword hits are big and gold, bow hits are smaller and white.
public final class DamageNumbers {
    private static final int LIFETIME = 45;         // frames, ~0.75s
    private static final Font SWORD_FONT = new Font("Arial", Font.BOLD, 26);
    private static final Font BOW_FONT = new Font("Arial", Font.BOLD, 18);
    private static final Color SWORD_COLOR = new Color(255, 210, 70);
    private static final Color BOW_COLOR = new Color(235, 235, 235);

    private static final ArrayList<Popup> popups = new ArrayList<>();

    private DamageNumbers() { }

    private static class Popup {
        float x, top, bottom, rise, driftX;
        int amount, age;
        boolean sword;
    }

    public static void spawn(MapEntity enemy, int amount, boolean sword) {
        Rectangle b = enemy.getBounds();
        spawn(b.getX1() + b.getWidth() / 2f, b.getY1(), b.getY2(), amount, sword);
    }

    public static void spawn(float worldX, float worldY, int amount, boolean sword) {
        spawn(worldX, worldY, worldY, amount, sword);
    }

    // top/bottom are the enemy's top and bottom edges in the world
    private static void spawn(float worldX, float top, float bottom, int amount, boolean sword) {
        Popup p = new Popup();
        p.x = worldX;
        p.top = top;
        p.bottom = bottom;
        p.driftX = (float) (Math.random() - 0.5) * 0.8f;   // so stacked hits don't sit on top of each other
        p.amount = amount;
        p.sword = sword;
        popups.add(p);
    }

    public static void clear() {
        popups.clear();
    }

    public static void update() {
        Iterator<Popup> it = popups.iterator();
        while (it.hasNext()) {
            Popup p = it.next();
            p.age++;
            p.rise += p.age < 12 ? 2.2f : 0.6f;           // quick pop up, then a slow drift
            p.x += p.driftX;
            if (p.age >= LIFETIME) {
                it.remove();
            }
        }
    }

    // Drawn after the map, in screen space, so the text is never flipped.
    public static void draw(GraphicsHandler graphicsHandler, Map map) {
        Camera camera = map.getCamera();
        boolean upsideDown = map.isDrawnUpsideDown();
        int screenH = ScreenManager.getScreenHeight();
        for (Popup p : popups) {
            float fade = p.age < LIFETIME - 15 ? 1f : (LIFETIME - p.age) / 15f;
            int alpha = Math.max(0, Math.min(255, Math.round(255 * fade)));
            Color base = p.sword ? SWORD_COLOR : BOW_COLOR;
            Color text = new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);
            Color outline = new Color(0, 0, 0, alpha);
            Font font = p.sword ? SWORD_FONT : BOW_FONT;

            String s = String.valueOf(p.amount);
            int width = graphicsHandler.getGraphics().getFontMetrics(font).stringWidth(s);
            int sx = Math.round(p.x - camera.getX()) - width / 2;
            // just above the enemy on screen -- in Mirror Land that's its world bottom
            int sy = upsideDown
                    ? Math.round(screenH - (p.bottom - camera.getY())) - 6
                    : Math.round(p.top - camera.getY()) - 6;
            sy -= Math.round(p.rise);
            graphicsHandler.drawStringWithOutline(s, sx, sy, font, text, outline, 3f);
        }
    }
}
