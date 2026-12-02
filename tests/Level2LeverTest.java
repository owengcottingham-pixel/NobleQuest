import Engine.ImageLoader;
import Engine.GraphicsHandler;
import Engine.KeyBinds;
import Engine.Keyboard;
import Engine.ScreenManager;
import EnhancedMapTiles.Lever;
import EnhancedMapTiles.StoneBarrier;
import EnhancedMapTiles.FallingObject;
import EnhancedMapTiles.CaveEntrance;
import Level.EnhancedMapTile;
import Level.MapCollisionHandler;
import Level.TileType;
import Maps.Level2;
import Players.Knight;
import Utils.Direction;

import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class Level2LeverTest {
    private static void setInteract(Canvas input, boolean down) {
        KeyEvent event = new KeyEvent(input, down ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED,
            0, 0, KeyEvent.VK_E, 'e');
        if (down) {
            Keyboard.getKeyListener().keyPressed(event);
        } else {
            Keyboard.getKeyListener().keyReleased(event);
        }
    }

    public static void main(String[] args) {
        new ScreenManager().setScreenSize(1050, 794);
        KeyBinds.restoreDefaults();
        BufferedImage image = ImageLoader.load("Lever.png");
        if (image.getWidth() != 32 || image.getHeight() != 16
            || (image.getRGB(0, 0) >>> 24) != 0 || (image.getRGB(31, 0) >>> 24) != 0) {
            throw new AssertionError("Lever frames must be 16x16 with transparent backgrounds");
        }
        boolean different = false;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (image.getRGB(x, y) != image.getRGB(x + 16, y)) {
                    different = true;
                }
            }
        }
        if (!different) throw new AssertionError("Lever positions must look different");

        Level2 map = new Level2();
        Lever lever = null;
        StoneBarrier barrier = null;
        CaveEntrance exit = null;
        int remainingDripstones = 0;
        for (EnhancedMapTile tile : map.getEnhancedMapTiles()) {
            if (tile instanceof CaveEntrance) {
                if (exit != null) throw new AssertionError("Expected one exit cave");
                exit = (CaveEntrance) tile;
            } else if (tile instanceof FallingObject) {
                if (tile.getY() == 129 * 48 && tile.getX() >= 89 * 48 && tile.getX() <= 93 * 48) {
                    throw new AssertionError("Exit dripstone was not removed");
                }
                remainingDripstones++;
            } else if (tile instanceof Lever) {
                if (lever != null) throw new AssertionError("Expected one lever");
                lever = (Lever) tile;
            } else if (tile instanceof StoneBarrier) {
                if (barrier != null) throw new AssertionError("Expected one stone barrier");
                barrier = (StoneBarrier) tile;
            }
        }
        if (remainingDripstones != 12) {
            throw new AssertionError("Dripstones elsewhere in Level 2 should remain");
        }
        if (exit == null ||                 exit.getX() != 113 * 48 || exit.getY() != 109 * 48) {
                    throw new AssertionError("Exit cave is not at tile (113, 109)");
        }
        if (lever == null || lever.getX() != 28 * 48 || lever.getY() != 136 * 48
            || lever.getWidth() != 48 || lever.getHeight() != 48
            || lever.getTileType() != TileType.PASSABLE) {
            throw new AssertionError("Incorrect lever placement or size");
        }
        if (barrier == null || barrier.getX() != 89 * 48 || barrier.getY() != 138 * 48
            || barrier.getWidth() != 5 * 48 || barrier.getHeight() != 48
            || barrier.getTileType() != TileType.NOT_PASSABLE) {
            throw new AssertionError("Incorrect stone barrier placement or size");
        }
        BufferedImage wallImage = new BufferedImage(240, 48, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = wallImage.createGraphics();
        graphics.translate(-barrier.getX(), -barrier.getY());
        GraphicsHandler renderer = new GraphicsHandler();
        renderer.setGraphics(graphics);
        barrier.draw(renderer);
        graphics.dispose();
        BufferedImage stone = map.getTileset().getSubImage(0, 0);
        for (int x = 0; x < 240; x++) {
            for (int y = 0; y < 48; y++) {
                if (wallImage.getRGB(x, y) != stone.getRGB((x % 48) / 3, y / 3)) {
                    throw new AssertionError("Barrier does not use the Level 2 stone tile");
                }
            }
        }

        Canvas input = new Canvas();
        Knight player = new Knight(0, 0);
        player.setMap(map);
        player.setLocation(90 * 48, 138 * 48 - 78);
        map.update(player);
        if (MapCollisionHandler.getAdjustedPositionAfterCollisionCheckY(player, map, Direction.DOWN)
            .getEntityCollidedWith() != barrier) {
            throw new AssertionError("Closed barrier did not block player");
        }
        player.setLocation(0, 0);
        lever.update(player);
        setInteract(input, true);
        lever.update(player);
        if (!lever.getCurrentAnimationName().equals("DEFAULT")) {
            throw new AssertionError("Distant interaction activated lever");
        }
        player.setLocation(28 * 48 - 30, 139 * 48 - 80);
        lever.update(player);
        if (!lever.getCurrentAnimationName().equals("DEFAULT")) {
            throw new AssertionError("Held interaction activated lever on approach");
        }
        setInteract(input, false);
        lever.update(player);
        player.setFrozen(true);
        setInteract(input, true);
        lever.update(player);
        if (!lever.getCurrentAnimationName().equals("DEFAULT")) {
            throw new AssertionError("Frozen player activated lever");
        }
        if (barrier.getTileType() != TileType.NOT_PASSABLE) {
            throw new AssertionError("Barrier opened before lever was pulled");
        }
        player.setFrozen(false);
        setInteract(input, false);
        lever.update(player);
        setInteract(input, true);
        lever.update(player);
        if (!lever.getCurrentAnimationName().equals("DOWN")) {
            throw new AssertionError("Nearby interaction did not pull lever down");
        }
        if (barrier.getTileType() != TileType.PASSABLE) {
            throw new AssertionError("Off-screen barrier did not open");
        }
        BufferedImage openedImage = new BufferedImage(240, 48, BufferedImage.TYPE_INT_ARGB);
        graphics = openedImage.createGraphics();
        graphics.translate(-barrier.getCalibratedXLocation(), -barrier.getCalibratedYLocation());
        renderer.setGraphics(graphics);
        barrier.draw(renderer);
        graphics.dispose();
        for (int x = 0; x < 240; x++) {
            for (int y = 0; y < 48; y++) {
                if (openedImage.getRGB(x, y) != 0) {
                    throw new AssertionError("Open barrier is still visible");
                }
            }
        }
        player.setLocation(90 * 48, 138 * 48 - 78);
        map.update(player);
        if (MapCollisionHandler.getAdjustedPositionAfterCollisionCheckY(player, map, Direction.DOWN)
            .getEntityCollidedWith() == barrier) {
            throw new AssertionError("Open barrier still blocks player");
        }
        player.setLocation(28 * 48 - 30, 139 * 48 - 80);
        setInteract(input, false);
        lever.update(player);
        setInteract(input, true);
        lever.update(player);
        if (!lever.getCurrentAnimationName().equals("DOWN")) {
            throw new AssertionError("Lever should stay down");
        }
        setInteract(input, false);

        // dying reloads the level: the lever must stay pulled and the barrier open
        Level2 reloaded = new Level2();
        for (EnhancedMapTile tile : reloaded.getEnhancedMapTiles()) {
            if (tile instanceof Lever && !((Lever) tile).getCurrentAnimationName().equals("DOWN")) {
                throw new AssertionError("Lever reset after reload");
            }
            if (tile instanceof StoneBarrier && tile.getTileType() != TileType.PASSABLE) {
                throw new AssertionError("Barrier closed again after reload");
            }
        }
        NPCs.WanderingMonk.clearCheckpoint();
        for (EnhancedMapTile tile : new Level2().getEnhancedMapTiles()) {
            if (tile instanceof StoneBarrier && tile.getTileType() != TileType.NOT_PASSABLE) {
                throw new AssertionError("Lever state survived a fresh start");
            }
        }
    }
}
