import Engine.GraphicsHandler;
import Engine.KeyBinds;
import Engine.Keyboard;
import Engine.ScreenManager;
import Maps.Level2;
import NPCs.WanderingMonk;
import Players.Knight;
import Utils.Point;

import java.awt.Canvas;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

public class Level2CheckpointTest {
    private static BufferedImage drawMonk(WanderingMonk monk) {
        BufferedImage image = new BufferedImage(1050, 794, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        GraphicsHandler handler = new GraphicsHandler();
        handler.setGraphics(graphics);
        monk.draw(handler);
        graphics.dispose();
        return image;
    }

    public static void main(String[] args) {
        new ScreenManager().setScreenSize(1050, 794);
        KeyBinds.restoreDefaults();
        WanderingMonk.clearCheckpoint();
        Level2 map = new Level2();
        if (map.getNPCs().size() != 1 || !(map.getNPCs().get(0) instanceof WanderingMonk)) {
            throw new AssertionError("Expected the Level 2 checkpoint wizard");
        }
        WanderingMonk monk = (WanderingMonk) map.getNPCs().get(0);
        if (monk.getX() != 80 * 48 || monk.getY() != 145 * 48 - 58) {
            throw new AssertionError("Checkpoint wizard is not at the requested location");
        }

        map.getCamera().setX(75 * 48);
        map.getCamera().setY(138 * 48);
        Knight player = new Knight(monk.getX(), monk.getY());
        player.setMap(map);
        map.update(player);
        if (!WanderingMonk.hasCheckpoint("Level2")) {
            throw new AssertionError("Touching the wizard did not save a checkpoint");
        }
        Point checkpoint = WanderingMonk.getCheckpoint();
        Level2 reloadedMap = new Level2();
        Knight respawned = new Knight(checkpoint.x, checkpoint.y);
        respawned.setMap(reloadedMap);
        int health = respawned.getHealth();
        respawned.update();
        if (respawned.getHealth() != health) {
            throw new AssertionError("Checkpoint respawns the player in a hazard");
        }

        BufferedImage before = drawMonk(monk);
        Canvas input = new Canvas();
        Keyboard.getKeyListener().keyPressed(new KeyEvent(input, KeyEvent.KEY_PRESSED,
            0, 0, KeyEvent.VK_E, 'e'));
        monk.update(player);
        Keyboard.getKeyListener().keyReleased(new KeyEvent(input, KeyEvent.KEY_RELEASED,
            0, 0, KeyEvent.VK_E, 'e'));
        BufferedImage after = drawMonk(monk);
        int boxX = Math.round(monk.getX() - map.getCamera().getX()) - 90;
        int boxY = Math.round(monk.getY() - map.getCamera().getY()) - 105;
        if (before.getRGB(boxX + 5, boxY + 5) == after.getRGB(boxX + 5, boxY + 5)) {
            throw new AssertionError("Interacting with the wizard did not show dialogue");
        }
        WanderingMonk.clearCheckpoint();
    }
}
