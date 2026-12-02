import Engine.GraphicsHandler;
import Engine.ScreenManager;
import Maps.Level2;
import Players.Knight;
import Tilesets.Level2Tileset;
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

    private static void testCrackLight() {
        Level2 map = new Level2();
        int x = 120, y = 120;
        map.getCamera().setX(116 * 48);
        map.getCamera().setY(116 * 48);
        map.setMapTile(x, y, map.getTileset().getTile(6).build(x * 48, y * 48));
        BufferedImage unlit = render(map, true);

        for (int index : new int[] { Level2Tileset.FULL_FIRE_STONE_TILE_INDEX,
            Level2Tileset.HALF_FIRE_STONE_TILE_INDEX }) {
            map.getCamera().setX(116 * 48);
            map.setMapTile(x, y, map.getTileset().getTile(index).build(x * 48, y * 48));
            BufferedImage lit = render(map, true);
            int sampleX = 4 * 48 + 24 + 55;
            int sampleY = 4 * 48 + 24;
            if (lit.getRGB(sampleX, sampleY) == unlit.getRGB(sampleX, sampleY)) {
                throw new AssertionError("Cracked tile " + index + " did not light nearby stone");
            }
            if (lit.getRGB(sampleX + 200, sampleY) != unlit.getRGB(sampleX + 200, sampleY)) {
                throw new AssertionError("Cracked tile " + index + " lit distant stone");
            }
            map.getCamera().setX((x + 1) * 48);
            BufferedImage offscreenLight = render(map, true);
            map.setMapTile(x, y, map.getTileset().getTile(6).build(x * 48, y * 48));
            BufferedImage offscreenUnlit = render(map, true);
            if (offscreenLight.getRGB(8, sampleY) == offscreenUnlit.getRGB(8, sampleY)) {
                throw new AssertionError("Offscreen cracked tile " + index + " did not light the view");
            }
        }
    }

    public static void main(String[] args) {
        new ScreenManager().setScreenSize(1050, 794);
        testCrackLight();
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
        map.getCamera().setX(82 * 48);
        map.getCamera().setY(142 * 48);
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
