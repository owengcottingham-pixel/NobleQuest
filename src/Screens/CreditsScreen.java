package Screens;

import Engine.*;
import Game.GameState;
import Game.ScreenCoordinator;
import java.awt.*;

/*
 * The credits.
 *
 * Everything is centred off the live screen size and spaced as a fraction of
 * the height rather than pinned to fixed coordinates, because the window can be
 * resized and run full screen -- the stock version of this screen put its text
 * at coordinates meant for an 800x600 window, which left the return prompt
 * floating two thirds of the way up ours.
 */
public class CreditsScreen extends Screen {

    // one grey throughout: the sizes and weights carry the hierarchy, not colour
    private static final Color GREY = new Color(206, 210, 218);
    private static final Color SKY_TOP = new Color(22, 20, 44);
    private static final Color SKY_BOTTOM = new Color(8, 10, 22);


    private static final String TEAM = "NOBLE STUDIOS";
    private static final String[] MEMBERS = { "Owen", "Luke", "Hayden", "Jeff", "Michael" };

    protected ScreenCoordinator screenCoordinator;
    protected KeyLocker keyLocker = new KeyLocker();

    public CreditsScreen(ScreenCoordinator screenCoordinator) {
        this.screenCoordinator = screenCoordinator;
    }

    @Override
    public void initialize() {
        keyLocker.lockKey(Key.SPACE);
    }

    public void update() {
        if (Keyboard.isKeyUp(Key.SPACE)) {
            keyLocker.unlockKey(Key.SPACE);
        }

        if (!keyLocker.isKeyLocked(Key.SPACE) && Keyboard.isKeyDown(Key.SPACE)) {
            screenCoordinator.setGameState(GameState.MENU);
        }
    }

    public void draw(GraphicsHandler graphicsHandler) {
        int w = ScreenManager.getScreenWidth();
        int h = ScreenManager.getScreenHeight();

        /*
         * Its own backdrop rather than the title screen map. That map is only
         * as big as its map file, so on this window -- let alone full screen --
         * it stops partway across and leaves a hard edge with bare black beyond
         * it, which looked like the screen had failed to finish drawing.
         */
        Graphics2D g = graphicsHandler.getGraphics();
        Paint was = g.getPaint();
        g.setPaint(new GradientPaint(0, 0, SKY_TOP, 0, h, SKY_BOTTOM));
        g.fillRect(0, 0, w, h);
        g.setPaint(was);

        centred(graphicsHandler, "CREDITS", row(h, 0.12f),
            new Font("Serif", Font.BOLD, 46), GREY);

        centred(graphicsHandler, TEAM, row(h, 0.26f),
            new Font("Serif", Font.BOLD, 32), GREY);
        centred(graphicsHandler, join(MEMBERS), row(h, 0.32f),
            new Font("Serif", Font.PLAIN, 24), GREY);

        centred(graphicsHandler, "MUSIC", row(h, 0.47f),
            new Font("Serif", Font.BOLD, 22), GREY);
        centred(graphicsHandler, "\"Go Straight\" from Streets of Rage 2", row(h, 0.53f),
            new Font("Serif", Font.PLAIN, 21), GREY);
        centred(graphicsHandler, "composed by Yuzo Koshiro", row(h, 0.57f),
            new Font("Serif", Font.ITALIC, 18), GREY);
        centred(graphicsHandler, "\"Faneto\" (instrumental)", row(h, 0.64f),
            new Font("Serif", Font.PLAIN, 21), GREY);
        centred(graphicsHandler, "Chief Keef", row(h, 0.68f),
            new Font("Serif", Font.ITALIC, 18), GREY);

        centred(graphicsHandler, "Press Space to return to the menu", h - 56,
            new Font("Serif", Font.PLAIN, 24), GREY);
    }

    /* a baseline a given fraction of the way down the screen */
    private int row(int height, float fraction) {
        return Math.round(height * fraction);
    }

    private String join(String[] names) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            if (i > 0) {
                line.append(i == names.length - 1 ? "  and  " : "  \u00b7  ");
            }
            line.append(names[i]);
        }
        return line.toString();
    }

    private void centred(GraphicsHandler graphicsHandler, String text, int y,
                         Font font, Color colour) {
        // measured rather than guessed from the character count: a proportional
        // font's width cannot be worked out from how many letters it has
        int width = graphicsHandler.getGraphics().getFontMetrics(font).stringWidth(text);
        graphicsHandler.drawStringWithOutline(text,
            ScreenManager.getScreenWidth() / 2 - width / 2, y,
            font, colour, new Color(0, 0, 0, colour.getAlpha()), 3);
    }
}
