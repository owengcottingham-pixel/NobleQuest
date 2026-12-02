package EnhancedMapTiles;

import Builders.FrameBuilder;
import Engine.GraphicsHandler;
import Level.EnhancedMapTile;
import Level.TileType;
import Utils.Point;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class StoneBarrier extends EnhancedMapTile {
    private boolean open;

    public StoneBarrier(Point location, BufferedImage stone, int blocks, float scale) {
        super(location.x, location.y,
            new FrameBuilder(repeatStone(stone, blocks)).withScale(scale).build(),
            TileType.NOT_PASSABLE);
    }

    private static BufferedImage repeatStone(BufferedImage stone, int blocks) {
        BufferedImage image = new BufferedImage(stone.getWidth() * blocks, stone.getHeight(),
            BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        for (int i = 0; i < blocks; i++) {
            graphics.drawImage(stone, i * stone.getWidth(), 0, null);
        }
        graphics.dispose();
        return image;
    }

    public void open() {
        open = true;
        tileType = TileType.PASSABLE;
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {
        if (!open) {
            super.draw(graphicsHandler);
        }
    }
}
