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
    // the scroll is drawn a little larger on the award card, not blown up to
    // fill the screen
    private static final float AWARD_SCALE = 3.6f;

    /*
     * The award card: a panel sat in the middle of the screen in the same
     * purple and gold as the textboxes and the window icon, with the level
     * still visible behind it. It is deliberately not full screen -- covering
     * everything made it read as a separate end-of-game screen that the level
     * had cut to, rather than a thing the player had just picked up.
     */
    private static final int PANEL_W = 720;
    private static final int PANEL_H = 260;
    private static final int PANEL_PAD = 34;
    private static final Color PANEL_FILL = new Color(30, 24, 49);
    private static final Color PANEL_EDGE = new Color(214, 170, 92);
    private static final Color DIM = new Color(8, 10, 22);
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
            flyX = approach(flyX, scrollSlotX(), 4.6f);
            flyY = approach(flyY, scrollSlotY(), 4.6f);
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

    // --- where the card sits, all measured off the panel so the pieces stay
    // --- together whatever size the window is

    private int panelX() {
        return ScreenManager.getScreenWidth() / 2 - PANEL_W / 2;
    }

    private int panelY() {
        return ScreenManager.getScreenHeight() / 2 - PANEL_H / 2;
    }

    /* the scroll's resting place: inside the panel, against the left edge */
    private int scrollSlotX() {
        return panelX() + PANEL_PAD;
    }

    private int scrollSlotY() {
        return panelY() + PANEL_H / 2 - Math.round(28 * AWARD_SCALE) / 2;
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
        int px = panelX();
        int py = panelY();

        // The arena stays visible, only knocked back, so the card reads as
        // something laid over the level rather than a screen the game cut to.
        graphicsHandler.drawFilledRectangle(
            0, 0, w, h, withAlpha(DIM, Math.min(150, alpha)));

        // a shadow under the panel so it lifts off the clouds behind it
        graphicsHandler.drawFilledRectangle(
            px + 6, py + 8, PANEL_W, PANEL_H, withAlpha(DIM, Math.min(120, alpha)));
        graphicsHandler.drawFilledRectangle(
            px, py, PANEL_W, PANEL_H, withAlpha(PANEL_FILL, Math.min(242, alpha)));
        // a double rule for the frame: the outer line in gold, an inner hairline
        // a few pixels in, which is what makes it look like a made thing rather
        // than a rectangle with a border
        border(graphicsHandler, px, py, PANEL_W, PANEL_H, 3,
            withAlpha(PANEL_EDGE, Math.min(255, alpha)));
        border(graphicsHandler, px + 9, py + 9, PANEL_W - 18, PANEL_H - 18, 1,
            withAlpha(PANEL_EDGE, Math.min(90, alpha)));

        int scrollW = awardWidth();
        int scrollH = awardHeight();
        int scrollX = Math.round(flyX);
        int scrollY = Math.round(flyY);
        // No glow behind it here. Stacked translucent rectangles only blur into
        // a halo over a dark background; against the panel they showed up as a
        // pale square sitting behind the scroll.
        graphicsHandler.drawImage(getCurrentFrame().getImage(),
            scrollX, scrollY, scrollW, scrollH);

        // the words sit to the right of the scroll, left aligned to their own
        // column, so the card has a shape instead of three centred lines
        int textX = scrollSlotX() + scrollW + PANEL_PAD;
        int baseline = py + 96;
        graphicsHandler.drawStringWithOutline("AWARDED", textX, py + 58,
            new Font("Serif", Font.PLAIN, 19),
            new Color(150, 170, 205, Math.min(210, alpha)),
            new Color(0, 0, 0, Math.min(210, alpha)), 2);
        graphicsHandler.drawStringWithOutline("The Book of Knowledge", textX, baseline,
            new Font("Serif", Font.BOLD, 34),
            new Color(255, 236, 170, alpha),
            new Color(0, 0, 0, alpha), 3);
        graphicsHandler.drawFilledRectangle(
            textX, baseline + 20, PANEL_W - (textX - px) - PANEL_PAD, 2,
            new Color(150, 225, 240, Math.min(180, alpha)));
        graphicsHandler.drawStringWithOutline("taken from the eye that guarded it",
            textX, baseline + 58, new Font("Serif", Font.PLAIN, 21),
            new Color(186, 222, 240, Math.min(235, alpha)),
            new Color(0, 0, 0, Math.min(235, alpha)), 2);
        graphicsHandler.drawStringWithOutline("THE CLOUDS ARE YOURS",
            textX, baseline + 96, new Font("Serif", Font.PLAIN, 18),
            new Color(140, 170, 205, Math.min(200, alpha)),
            new Color(0, 0, 0, Math.min(200, alpha)), 2);
    }

    private static Color withAlpha(Color colour, int alpha) {
        return new Color(colour.getRed(), colour.getGreen(), colour.getBlue(),
            Math.max(0, Math.min(255, alpha)));
    }

    /* a rectangle outline of the given thickness, drawn as four filled edges */
    private void border(GraphicsHandler graphicsHandler, int x, int y,
                        int width, int height, int thickness, Color colour) {
        graphicsHandler.drawFilledRectangle(x, y, width, thickness, colour);
        graphicsHandler.drawFilledRectangle(x, y + height - thickness, width, thickness, colour);
        graphicsHandler.drawFilledRectangle(x, y, thickness, height, colour);
        graphicsHandler.drawFilledRectangle(x + width - thickness, y, thickness, height, colour);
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
