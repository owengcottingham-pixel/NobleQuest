import Engine.GraphicsHandler;
import Engine.ScreenManager;
import Maps.Level2;
import Players.Knight;
import Utils.LightRays;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class Level2LightingTest {
    private static BufferedImage render(Level2 map, boolean withLighting) {
        BufferedImage image = new BufferedImage(1050, 794, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        GraphicsHandler handler = new GraphicsHandler();
        handler.setGraphics(graphics);
        if (withLighting) {
            map.draw(handler);
        } else {
            map.getCamera().draw(handler);
        }
        graphics.dispose();
        return image;
    }

    private static boolean differs(BufferedImage a, BufferedImage b) {
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) return true;
            }
        }
        return false;
    }

    public static void main(String[] args) {
        new ScreenManager().setScreenSize(1050, 794);
        Level2 map = new Level2();
        for (int y : new int[] { 136, 194 }) {
            map.getCamera().setX(28 * 48);
            map.getCamera().setY(y * 48);
            if (!differs(render(map, false), render(map, true))) {
                throw new AssertionError("Level 2 lighting not visible at row " + y);
            }
        }
        Knight player = new Knight(28 * 48, 194 * 48);
        player.setMap(map);
        map.setAdjustCamera(false);
        map.update(player);
        BufferedImage before = render(map, true);
        for (int i = 0; i < 40; i++) map.update(player);
        if (!differs(before, render(map, true))) {
            throw new AssertionError("Light rays did not animate");
        }

        BufferedImage raysBefore = new BufferedImage(1050, 794, BufferedImage.TYPE_INT_ARGB);
        Graphics2D raysGraphics = raysBefore.createGraphics();
        GraphicsHandler raysHandler = new GraphicsHandler();
        raysHandler.setGraphics(raysGraphics);
        LightRays.draw(raysHandler, 0, 0, tile -> true);
        raysGraphics.dispose();
        BufferedImage raysAfter = new BufferedImage(1050, 794, BufferedImage.TYPE_INT_ARGB);
        raysGraphics = raysAfter.createGraphics();
        raysHandler.setGraphics(raysGraphics);
        LightRays.draw(raysHandler, 0, 40, tile -> true);
        raysGraphics.dispose();
        if (!differs(raysBefore, raysAfter)) {
            throw new AssertionError("Light ray brightness did not animate");
        }

        BufferedImage filtered = new BufferedImage(1050, 794, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = filtered.createGraphics();
        graphics.setComposite(AlphaComposite.Src);
        GraphicsHandler handler = new GraphicsHandler();
        handler.setGraphics(graphics);
        LightRays.draw(handler, 0, 0, tile -> false);
        if (!graphics.getComposite().equals(AlphaComposite.Src)) {
            throw new AssertionError("Light rays did not restore the graphics composite");
        }
        graphics.dispose();
        if (differs(filtered, new BufferedImage(1050, 794, BufferedImage.TYPE_INT_ARGB))) {
            throw new AssertionError("Filtered-out rays were drawn");
        }
    }
}
