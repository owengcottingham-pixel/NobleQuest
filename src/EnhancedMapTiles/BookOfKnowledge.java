package EnhancedMapTiles;

import Builders.FrameBuilder;
import Engine.GraphicsHandler;
import Engine.ImageLoader;
import Engine.ScreenManager;
import GameObject.Frame;
import GameObject.SpriteSheet;
import Level.EnhancedMapTile;
import Level.Player;
import Level.TileType;
import Utils.Point;

import java.awt.Color;
import java.awt.Font;
import java.util.HashMap;

/*
 * The Book of Knowledge -- what Glod was guarding, and what the player walks
 * out of the cloud level with.
 *
 * It takes the place of the usual gold end-level box. Glod sinks out of the
 * sky, the scroll descends out of the space he was occupying, and it hangs
 * there shining until the player touches it. Touching it is what ends the
 * level, so the reward and the exit are the same object rather than a prize
 * followed by a box in a corner.
 */
public class BookOfKnowledge extends EnhancedMapTile {

    private static final float SCALE = 3f;
    // the scroll is drawn much larger once it is being awarded
    private static final float AWARD_SCALE = 6.5f;
    private static final int DESCENT_FRAMES = 110;
    private static final int CLAIM_FRAMES = 150;
    private static final float DESCENT_DISTANCE = 300f;
    private static final int HOVER_FRAMES = 70;
    private static final float HOMING_SPEED = 2.4f;

    private final float restY;

    private int descentTimer = DESCENT_FRAMES;
    private int hoverTimer = HOVER_FRAMES;
    private int claimTimer;
    private boolean claimed;
    private boolean flying;
    private float flyX, flyY;
    private float flyScale = SCALE;
    private boolean finished;
    private float bob;

    public BookOfKnowledge(Point location) {
        super(location.x, location.y,
              new SpriteSheet(ImageLoader.load("BookOfKnowledge.png"), 40, 28),
              TileType.PASSABLE);
        this.restY = location.y;
        setY(restY - DESCENT_DISTANCE);
        // the arena is wider than the camera's update range
        setIsUpdateOffScreen(true);
    }

    public boolean isClaimed() {
        return claimed;
    }

    @Override
    public void update(Player player) {
        bob += 0.05f;

        if (descentTimer > 0) {
            descentTimer--;
            float progress = 1f - (descentTimer / (float) DESCENT_FRAMES);
            // eases out, so it settles rather than arriving at speed
            float eased = 1f - (1f - progress) * (1f - progress);
            setY(restY - DESCENT_DISTANCE + DESCENT_DISTANCE * eased);
        } else if (!claimed) {
            if (hoverTimer > 0) {
                // a moment hanging there first, so the player sees what it is
                hoverTimer--;
                setY(restY + (float) Math.sin(bob) * 7f);
            } else {
                /*
                 * Then it comes to the knight rather than waiting to be
                 * collected. Every surface in the arena is a bouncy cloud, so
                 * the player is never standing still -- a scroll resting above
                 * the floor can only be caught in passing, and they will orbit
                 * it for a long time before they happen to clip it.
                 */
                float centreX = player.getBounds().getX1()
                    + player.getBounds().getWidth() / 2f;
                float centreY = player.getBounds().getY1()
                    + player.getBounds().getHeight() / 2f;
                setX(approach(getX(), centreX - 40 * SCALE / 2f, HOMING_SPEED));
                setY(approach(getY(), centreY - 28 * SCALE / 2f, HOMING_SPEED));
            }
            if (intersects(player)) {
                claimed = true;
                claimTimer = CLAIM_FRAMES;
            }
        } else {
            /*
             * Once it is taken the scroll leaves the world and animates in
             * screen space, drifting to the middle of the banner. Moving it in
             * world coordinates means chasing a target that the camera is
             * shifting under it every frame -- it was still trailing below the
             * text two seconds in, wherever the player happened to catch it.
             */
            if (!flying) {
                flying = true;
                flyX = getCalibratedXLocation();
                flyY = getCalibratedYLocation();
            }
            flyX = approach(flyX, ScreenManager.getScreenWidth() / 2f - awardWidth() / 2f, 4.6f);
            flyY = approach(flyY, ScreenManager.getScreenHeight() / 2f - 196f, 4.6f);
            // grows as it comes, so it arrives at award size rather than
            // snapping from a world sprite to a large one
            flyScale = approach(flyScale, AWARD_SCALE, 0.09f);
            if (claimTimer > 0) {
                claimTimer--;
            } else if (!finished) {
                finished = true;
                player.completeLevel();
            }
        }

        currentAnimationName = shining() ? "LIT" : "DEFAULT";
        super.update(player);
    }

    private int awardWidth() {
        return Math.round(40 * flyScale);
    }

    private int awardHeight() {
        return Math.round(28 * flyScale);
    }

    private boolean shining() {
        if (claimed) {
            return true;
        }
        // a slow pulse while it waits, so it reads as worth walking into
        return ((int) (bob * 10f)) % 14 < 5;
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {
        int x = Math.round(flying ? flyX : getCalibratedXLocation());
        int y = Math.round(flying ? flyY : getCalibratedYLocation());
        int width = Math.round(40 * SCALE);
        int height = Math.round(28 * SCALE);

        int halo = claimed ? 46 : 26;
        int alpha = claimed ? 70 : 42;
        for (int step = 3; step >= 1; step--) {
            int pad = halo * step / 3;
            graphicsHandler.drawFilledRectangle(
                x - pad, y - pad, width + pad * 2, height + pad * 2,
                new Color(150, 225, 240, alpha / step));
        }

        if (!flying) {
            super.draw(graphicsHandler);
        }
    }

    /*
     * The award itself, in screen space. The level calls this after it has
     * undone the camera shake, so the banner does not judder.
     */
    public void drawBanner(GraphicsHandler graphicsHandler) {
        if (!claimed) {
            return;
        }
        int elapsed = CLAIM_FRAMES - claimTimer;
        int alpha = Math.min(255, elapsed * 10);
        int w = ScreenManager.getScreenWidth();
        int h = ScreenManager.getScreenHeight();

        // Full screen. The level is over at this point, so there is nothing
        // behind worth keeping visible, and a band across the middle made the
        // reward look like a subtitle rather than the end of the level.
        graphicsHandler.drawFilledRectangle(
            0, 0, w, h, new Color(10, 15, 30, Math.min(238, alpha)));

        int scrollW = awardWidth();
        int scrollH = awardHeight();
        int scrollX = Math.round(flyX);
        int scrollY = Math.round(flyY);
        // a soft surround rather than stacked boxes -- at award size the old
        // three-step glow read as three hard-edged squares behind the scroll
        for (int step = 14; step >= 1; step--) {
            int pad = 7 * step;
            graphicsHandler.drawFilledRectangle(
                scrollX - pad, scrollY - pad, scrollW + pad * 2, scrollH + pad * 2,
                new Color(120, 200, 230, Math.min(alpha, 7)));
        }
        graphicsHandler.drawImage(getCurrentFrame().getImage(),
            scrollX, scrollY, scrollW, scrollH);

        int rule = Math.min(230, alpha);
        centred(graphicsHandler, "THE BOOK OF KNOWLEDGE", h / 2 + 100,
            new Font("Serif", Font.BOLD, 62), new Color(255, 236, 170, alpha));
        graphicsHandler.drawFilledRectangle(
            w / 2 - 210, h / 2 + 124, 420, 2, new Color(150, 225, 240, rule));
        centred(graphicsHandler, "taken from the eye that guarded it", h / 2 + 168,
            new Font("Serif", Font.PLAIN, 26), new Color(186, 222, 240, alpha));
        centred(graphicsHandler, "THE CLOUDS ARE YOURS", h / 2 + 232,
            new Font("Serif", Font.PLAIN, 22), new Color(140, 170, 205, Math.min(200, alpha)));
    }

    private void centred(GraphicsHandler graphicsHandler, String text, int y,
                         Font font, Color colour) {
        // measured, not estimated from the character count -- guessing the
        // width of a proportional font puts the title visibly off centre
        int width = graphicsHandler.getGraphics()
            .getFontMetrics(font).stringWidth(text);
        graphicsHandler.drawStringWithOutline(
            text, ScreenManager.getScreenWidth() / 2 - width / 2, y,
            font, colour, new Color(0, 0, 0, colour.getAlpha()), 3);
    }

    private static float approach(float current, float target, float step) {
        if (Math.abs(target - current) <= step) {
            return target;
        }
        return current + (target > current ? step : -step);
    }

    @Override
    public HashMap<String, Frame[]> loadAnimations(SpriteSheet spriteSheet) {
        HashMap<String, Frame[]> animations = new HashMap<>();
        animations.put("DEFAULT", new Frame[] {
            new FrameBuilder(spriteSheet.getSprite(0, 0))
                .withScale(SCALE).withBounds(2, 3, 36, 22).build()
        });
        animations.put("LIT", new Frame[] {
            new FrameBuilder(spriteSheet.getSprite(0, 1))
                .withScale(SCALE).withBounds(2, 3, 36, 22).build()
        });
        return animations;
    }
}
