package EnhancedMapTiles;

import Builders.FrameBuilder;
import Engine.GraphicsHandler;
import GameObject.Rectangle;
import Level.EnhancedMapTile;
import Level.Player;
import Level.TileType;
import Utils.Point;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/*
 * The wall of cloud that boils up on either side of the arena once Glod drops
 * in, and sinks away again when he dies.
 *
 * It is solid, and tall enough that the best bounce in the arena cannot clear
 * it -- an escapable arena is not an arena. It rises into place over about
 * two thirds of a second rather than appearing, so the player reads it as the
 * fight starting rather than as the level glitching.
 */
public class ArenaGate extends EnhancedMapTile {
    private static final int RISE_FRAMES = 40;

    private final float restingY;
    private int riseTimer = RISE_FRAMES;
    private boolean opening;

    public ArenaGate(BufferedImage image, Point location, float scale, Rectangle bounds) {
        super(location.x, location.y,
              new FrameBuilder(image).withBounds(bounds).withScale(scale).build(),
              TileType.NOT_PASSABLE);
        this.restingY = location.y;
        setIsUpdateOffScreen(true);
    }

    /** Sink away and stop blocking; the fight is over. */
    public void open() {
        if (!opening) {
            opening = true;
            riseTimer = 0;
        }
    }

    public boolean isGone() {
        return opening && riseTimer >= RISE_FRAMES;
    }

    @Override
    public void update(Player player) {
        if (opening) {
            if (riseTimer < RISE_FRAMES) {
                riseTimer++;
            }
            // once it has started sinking it should not shove the player
            tileType = TileType.PASSABLE;
            setY(restingY + offset());
        } else if (riseTimer > 0) {
            riseTimer--;
            setY(restingY + offset());
        } else {
            setY(restingY);
        }
        super.update(player);
    }

    private float offset() {
        float progress = riseTimer / (float) RISE_FRAMES;
        return progress * progress * 420f;      // eased, from below
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {
        Graphics2D graphics = graphicsHandler.getGraphics();
        Composite previousComposite = graphics.getComposite();
        AffineTransform previousTransform = graphics.getTransform();

        float visible = 1f - (riseTimer / (float) RISE_FRAMES);
        if (visible < 1f) {
            graphics.setComposite(AlphaComposite.getInstance(
                AlphaComposite.SRC_OVER, Math.max(0.04f, Math.min(1f, visible))));
        }

        super.draw(graphicsHandler);

        graphics.setTransform(previousTransform);
        graphics.setComposite(previousComposite);
    }
}
