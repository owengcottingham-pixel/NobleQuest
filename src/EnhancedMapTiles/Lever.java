package EnhancedMapTiles;

import Builders.FrameBuilder;
import Engine.GraphicsHandler;
import Engine.ImageLoader;
import Engine.KeyBinds;
import Engine.KeyPrompt;
import GameObject.Frame;
import GameObject.Rectangle;
import Level.EnhancedMapTile;
import Level.Player;
import Level.TileType;
import Utils.Point;

import java.awt.image.BufferedImage;
import java.util.HashMap;

public class Lever extends EnhancedMapTile {
    private boolean interactWasDown = true;
    private boolean playerNearby;
    private final Runnable onPull;

    public Lever(Point location, Runnable onPull) {
        super(location.x, location.y, frames(), TileType.PASSABLE);
        this.onPull = onPull;
    }

    private static HashMap<String, Frame[]> frames() {
        BufferedImage image = ImageLoader.load("Lever.png");
        HashMap<String, Frame[]> frames = new HashMap<>();
        frames.put("DEFAULT", new Frame[] {
            new FrameBuilder(image.getSubimage(0, 0, 16, 16)).withScale(3).build()
        });
        frames.put("DOWN", new Frame[] {
            new FrameBuilder(image.getSubimage(16, 0, 16, 16)).withScale(3).build()
        });
        return frames;
    }

    public void setPulled() {
        setCurrentAnimationName("DOWN");
    }

    @Override
    public void update(Player player) {
        super.update(player);
        Rectangle bounds = player.getBounds();
        float playerX = bounds.getX1() + bounds.getWidth() / 2f;
        float playerY = bounds.getY1() + bounds.getHeight() / 2f;
        playerNearby = Math.abs(playerX - (getX() + getWidth() / 2f)) <= 96
            && Math.abs(playerY - (getY() + getHeight() / 2f)) <= 120;

        boolean down = KeyBinds.isDown(KeyBinds.Action.INTERACT);
        if (down && !interactWasDown && playerNearby && !player.isFrozen()
            && !getCurrentAnimationName().equals("DOWN")) {
            setCurrentAnimationName("DOWN");
            onPull.run();
        }
        interactWasDown = down;
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {
        super.draw(graphicsHandler);
        if (playerNearby && !getCurrentAnimationName().equals("DOWN")) {
            KeyPrompt.draw(graphicsHandler, KeyBinds.get(KeyBinds.Action.INTERACT),
                Math.round(getCalibratedXLocation() + getWidth() / 2f),
                Math.round(getCalibratedYLocation()) - 25, 22, false);
        }
    }
}
