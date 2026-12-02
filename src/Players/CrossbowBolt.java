package Players;

import Engine.GraphicsHandler;
import Engine.ImageLoader;
import EnhancedMapTiles.Coin;
import EnhancedMapTiles.LavaBossPlatform;
import EnhancedMapTiles.TempleGong;
import GameObject.Rectangle;
import Level.Enemy;
import Level.EnhancedMapTile;
import Level.Map;
import Level.MapEntityStatus;
import Level.MapTile;
import Level.Player;
import Level.TileType;
import Level.Combat;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.concurrent.ThreadLocalRandom;
import java.awt.AlphaComposite;
import java.awt.Composite;


public class CrossbowBolt {
    private static final BufferedImage IMAGE = ImageLoader.load("CrossbowBolt.png");
    private static final int STUCK_LIFETIME = 90;   // a stuck bolt fades out after 1.5s

    private float x, y;                           // the tip of the bolt
    private float velocityX, velocityY;
    double angle;
    private final int damage;
    private final float gravity;                  // weak shots drop fast, full charges barely drop
    private int stuckTime = 0;
    private boolean stuck = false;
    private boolean done = false;

    public CrossbowBolt(float x, float y, float velocityX, float velocityY, int damage, float gravity) {
        this.damage = damage;
        this.gravity = gravity;
        this.x = x;
        this.y = y;
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.angle = Math.atan2(velocityY, velocityX);
    }

    public boolean isDone() {
        return done;
    }

    public void update(Map map, Player shooter) {
        if (stuck) {
            if (++stuckTime > STUCK_LIFETIME) {
                done = true;
            }
            return;
        }

        // fall a little each frame, and point the bolt the way it's flying
        velocityY += gravity;
        angle = Math.atan2(velocityY, velocityX);

        // Check each pixel so fast bolts cannot tunnel through thin platform art.
        int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(velocityX), Math.abs(velocityY))));
        for (int i = 0; i < steps; i++) {
            float nextX = x + velocityX / steps;
            float nextY = y + velocityY / steps;

            if (map.getTileByPosition(nextX, nextY) == null) {
                done = true;                   // flew off the map, just get rid of it
                return;
            }
            x = nextX;
            y = nextY;

            for (Enemy enemy : map.getActiveEnemies()) {
                if (enemy.getMapEntityStatus() != MapEntityStatus.REMOVED && contains(enemy.getBounds())) {
                    Combat.setBoltDamage(damage);
                    enemy.hitByBoltAt(shooter, x, y);
                    done = true;
                    return;
                }
            }
            if (hitsSurface(map)) {
                stuck = true;
                return;
            }
        }
    }

    public boolean isStuck() {
        return stuck;
    }


    private boolean hitsSurface(Map map) {
        MapTile tile = map.getTileByPosition(x, y);
        if (tile.getTileType() == TileType.NOT_PASSABLE && tile.isVisibleAt(x, y)) {
            return true;
        }
        for (EnhancedMapTile enhancedMapTile : map.getEnhancedMapTiles()) {
            if (enhancedMapTile.getMapEntityStatus() == MapEntityStatus.REMOVED) {
                continue;
            }
            if (enhancedMapTile instanceof Coin) {
                continue;
            }
            // the gong is passable, but a bolt still rings it and sticks in it
            if (enhancedMapTile instanceof TempleGong) {
                if (contains(enhancedMapTile.getBounds())) {
                    return ((TempleGong) enhancedMapTile).hitByBolt();
                }
                continue;
            }
            if (enhancedMapTile instanceof LavaBossPlatform) {
                if (((LavaBossPlatform) enhancedMapTile).containsVisiblePixel(x, y)) {
                    return true;
                }
                continue;
            }
            // only solid things stop a bolt -- it flies through bushes, ropes and one-way platforms
            if (enhancedMapTile.getTileType() == TileType.NOT_PASSABLE && contains(enhancedMapTile.getBounds())) {
                return true;
            }
        }
        return false;
    }

    private boolean contains(Rectangle r) {
        return x >= r.getX1() && x <= r.getX2() && y >= r.getY1() && y <= r.getY2();
    }

    public void draw(GraphicsHandler graphicsHandler, Map map) {
        Graphics2D g = graphicsHandler.getGraphics();
        AffineTransform before = g.getTransform();
        g.translate(Math.round(x - map.getCamera().getX()), Math.round(y - map.getCamera().getY()));
        g.rotate(angle);
        Composite oldComposite = g.getComposite();
        int fadeStart = STUCK_LIFETIME - 30;
        if (stuckTime > fadeStart) {
            float alpha = Math.max(0f, 1f - (stuckTime - fadeStart) / 30f);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        }
        g.drawImage(IMAGE, -IMAGE.getWidth(), -IMAGE.getHeight() / 2, null);
        g.setComposite(oldComposite);
        g.setTransform(before);
        }
}