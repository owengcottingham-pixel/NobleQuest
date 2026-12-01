package Level;

import Engine.GraphicsHandler;
import GameObject.Frame;
import GameObject.SpriteSheet;

import java.util.HashMap;

// Represents a map tile in a Map's tile map
public class MapTile extends MapEntity {
    // this determines a tile's properties, like if it's passable or not
    protected TileType tileType;
    protected TileLayout tileLayout; // only used for slopes

    private int tileIndex;

    public MapTile(float x, float y, HashMap<String, Frame[]> animations, TileType tileType, int tileIndex) {
        super(x, y, animations, "DEFAULT");
        this.tileType = tileType;
        this.tileIndex = tileIndex;
    }

    public MapTile(float x, float y, HashMap<String, Frame[]> animations, TileType tileType) {
        super(x, y, animations, "DEFAULT");
        this.tileType = tileType;
    }

    public MapTile(float x, float y, SpriteSheet spriteSheet, TileType tileType) {
        super(x, y, spriteSheet, "DEFAULT");
        this.tileType = tileType;
    }

    public MapTile(float x, float y, Frame[] frames, TileType tileType) {
        super(x, y, frames);
        this.tileType = tileType;
    }

    public MapTile(float x, float y, Frame frame, TileType tileType) {
        super(x, y, frame);
        this.tileType = tileType;
    }

    public TileType getTileType() {
        return tileType;
    }

    public int getTileIndex() {
        return tileIndex;
    }

    // determines if tile is animated or not
    public boolean isAnimated() {
        return getCurrentAnimation().length > 1;
    }

    public TileLayout getLayout() { return tileLayout; }

    public void setLayout(TileLayout tileLayout) { this.tileLayout = tileLayout; }

    public void update() {
        super.update();
    }

    public void draw(GraphicsHandler graphicsHandler) {
        super.draw(graphicsHandler);

        // uncomment this to draw bounds of all non passable tiles (useful for debugging)
        /*
        if (tileType == TileType.NOT_PASSABLE) {
            drawBounds(graphicsHandler, new Color(0, 0, 255, 100));
        }
        */
    }

    // true if there's a real (not see-through) pixel at this spot on the map.
    // Bolts use it so they don't stop in the empty part of a tile or on an invisible wall.
    public boolean isVisibleAt(float worldX, float worldY) {
        java.awt.image.BufferedImage image = currentFrame.getImage();
        float localX = worldX - getX();
        float localY = worldY - getY();
        if (localX < 0 || localY < 0 || localX >= getWidth() || localY >= getHeight()) {
            return false;
        }
        int imageX = (int) (localX / getWidth() * image.getWidth());
        int imageY = (int) (localY / getHeight() * image.getHeight());
        return (image.getRGB(imageX, imageY) >>> 24) > 40;
    }
}
