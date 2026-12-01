package EnhancedMapTiles;

import Engine.GraphicsHandler;
import GameObject.Rectangle;
import Level.Player;
import Utils.Point;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Random;

/*
 * A bouncy cloud that belongs to the boss arena.
 *
 * Two things set it apart from a plain BouncyPlatform. It can fade in, because
 * the extra clouds are conjured mid-fight and popping them into existence at
 * full opacity looks like a bug rather than an event. And it can shake, which
 * is how the arena reacts when Glod loses a phase: the ground under you going
 * unsteady says "he is angry" far more clearly than any health bar does.
 *
 * The shake is a draw-time offset only. Moving the real position would move the
 * collision box with it, and a platform whose hitbox rattles several pixels a
 * frame is a platform you fall through.
 */
public class ArenaCloud extends BouncyPlatform {
    private static final Random RNG = new Random();
    private static final int FADE_FRAMES = 20;

    private int fadeTimer;
    private float shake;
    private float jitterX;
    private float jitterY;

    public ArenaCloud(BufferedImage image, Point location, float scale,
                      Rectangle bounds, boolean materialise) {
        super(image, location, scale, bounds);
        this.fadeTimer = materialise ? FADE_FRAMES : 0;
        // the arena is wider than the camera's update range, and a cloud that
        // stops updating stops bouncing the player off it
        setIsUpdateOffScreen(true);
    }

    /** Louder shakes win; a quiet one never cancels one already running. */
    public void shake(float amount) {
        if (amount > shake) {
            shake = amount;
        }
    }

    @Override
    public void update(Player player) {
        if (fadeTimer > 0) {
            fadeTimer--;
        }
        if (shake > 0.08f) {
            jitterX = (RNG.nextFloat() - 0.5f) * 2f * shake;
            jitterY = (RNG.nextFloat() - 0.5f) * 2f * shake;
            shake *= 0.90f;
        } else {
            shake = 0f;
            jitterX = 0f;
            jitterY = 0f;
        }
        super.update(player);
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {
        Graphics2D graphics = graphicsHandler.getGraphics();
        Composite previousComposite = graphics.getComposite();
        AffineTransform previousTransform = graphics.getTransform();

        if (fadeTimer > 0) {
            float visible = 1f - (fadeTimer / (float) FADE_FRAMES);
            graphics.setComposite(AlphaComposite.getInstance(
                AlphaComposite.SRC_OVER, Math.max(0.06f, Math.min(1f, visible))));
        }
        if (jitterX != 0f || jitterY != 0f) {
            graphics.translate(jitterX, jitterY);
        }

        super.draw(graphicsHandler);

        graphics.setTransform(previousTransform);
        graphics.setComposite(previousComposite);
    }
}
