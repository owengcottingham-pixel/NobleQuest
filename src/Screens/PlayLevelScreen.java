package Screens;

import Engine.GraphicsHandler;
import Engine.ImageLoader;
import Engine.Key;
import Engine.KeyBinds;
import Engine.KeyLocker;
import Engine.Keyboard;
import Engine.Screen;
import Engine.ScreenManager;
import Game.GameState;
import Game.ScreenCoordinator;
import GameObject.SpriteSheet;
import Level.Checklist;
import Level.Map;
import Level.NPC;
import Level.Player;
import Level.PlayerListener;
import Maps.CloudLevel;
import Maps.LavaBossLevel;
import Maps.Level1;
import Maps.Level2;
import Maps.TempleLevel;
import NPCs.DwarfShopkeeper;
import NPCs.WanderingMonk;
import Players.Knight;
import Utils.NumberDisplay;
import Utils.Point;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class PlayLevelScreen extends Screen implements PlayerListener {

    // level-complete transition
    private static final int FADE_OUT_TIME = 60;
    private static final int LEVEL_TRANSITION_TIME = 180;

    private static final int INTRO_HOLD_TIME = 90;
    private static final int INTRO_FADE_TIME = 60;

    // the music for ordinary play, kept a shade under the boss themes so it
    // sits behind the game rather than on top of it
    private static final String LEVEL_THEME = "LevelTheme.wav";
    private static final float LEVEL_THEME_VOLUME = 0.55f;

    // pause menu
    private static final String[] PAUSE_OPTIONS = { "Resume", "Restart Level", "Controls", "Main Menu" };
    private int pauseSelection = 0;
    private final KeyBindMenu keyBindMenu = new KeyBindMenu();
    private final KeyLocker keyLocker = new KeyLocker();
    private boolean showIntroOnInit = false;
    private int introTimer;

    protected ScreenCoordinator screenCoordinator;
    protected int currentLevel = 1;
    protected Map map;
    protected Player player;
    protected PlayLevelScreenState playLevelScreenState;
    protected int screenTimer;
    protected LevelClearedScreen levelClearedScreen;
    protected LevelLoseScreen levelLoseScreen;
    protected boolean levelCompletedStateChangeStart;
    protected NumberDisplay coinDisplay;
    protected BufferedImage coinIcon;

    // coin counter: a fixed 5-slot field pinned to the top right corner.
    // reads the real window size, so it stays in the corner if the window changes again.
    private static final int COIN_SLOTS = 5;
    private static final int HUD_MARGIN = 20;
    private static final int COIN_ICON_SIZE = 28;
    private static final int COIN_ICON_GAP = 10;
    private static final int HUD_TOP = 14;

    /*
     * Speedrun clock. It starts at zero when the play screen is created --
     * that is once per run, not once per level, so it carries across every
     * level transition -- and only advances while the game is actually
     * running, so pauses, intros and the between-level screens are free.
     * The map decides when it stops: see Map.stopsRunTimer.
     */
    protected int runTimerFrames = 0;

    public PlayLevelScreen(ScreenCoordinator screenCoordinator) {
        this.screenCoordinator = screenCoordinator;
    }

    @Override
    public void initialize() {
        // define/setup map
        this.map = createCurrentMap();
        checklist = map.getChecklist();
        Point spawn = map.getPlayerStartPosition();
        if (WanderingMonk.hasCheckpoint(map.getClass().getSimpleName())) {
            spawn = WanderingMonk.getCheckpoint();
        }
        player = new Knight(spawn.x, spawn.y);

        player.setMap(map);
        player.addListener(this);

        // Set up the coin display.
        coinIcon = ImageLoader.load("Coin.png");

        coinDisplay = new NumberDisplay(
            new SpriteSheet(ImageLoader.load("Digits.png"), 8, 10),
            3
        );

        // Set up the level completion and death screens.
        levelClearedScreen = new LevelClearedScreen();
        levelLoseScreen = new LevelLoseScreen(this);

        dwarf = findDwarf();          // null on levels without a stall
        shopMenu.close();             // never carry an open menu across a reload


        levelCompletedStateChangeStart = false;
        screenTimer = 0;
        pauseSelection = 0;

        if (showIntroOnInit) {
            playLevelScreenState = PlayLevelScreenState.LEVEL_INTRO;
            introTimer = INTRO_HOLD_TIME + INTRO_FADE_TIME;
            showIntroOnInit = false;
        } else {
            playLevelScreenState = PlayLevelScreenState.RUNNING;
        }

        // The background music for play. Asked for on every level load, which
        // keeps it running unbroken from one level into the next, and brings it
        // back after a death or a trip to the shop. A boss fight in progress
        // holds the speaker, so this cannot cut a boss theme off.
        //
        // A map can ask for quiet instead -- the monk temple does -- and the
        // music returns on the next level that wants it.
        if (map.hasLevelMusic()) {
            Engine.MusicPlayer.playLevelTheme(map.getLevelTheme(), LEVEL_THEME_VOLUME);
        } else {
            Engine.MusicPlayer.silenceLevelTheme();
        }
    }


    private boolean showControls = true;
    private Checklist checklist;
    private boolean hWasDown = false;



        private final ShopMenu shopMenu = new ShopMenu();
        private DwarfShopkeeper dwarf;

    private Map createCurrentMap() {
        switch (currentLevel) {
            case 1:
                return new Level1();
            case 2:
                return new Level2();
            case 3:
                return new LavaBossLevel();
            case 4:
                return new TempleLevel();
            case 5:
                return new CloudLevel();
            default:
                throw new IllegalStateException("Unknown level: " + currentLevel);
        }
    }

    // The stall's shopkeeper, if this level has one. Looked up once per level
    // rather than every frame.
    private DwarfShopkeeper findDwarf() {
        for (NPC npc : map.getNPCs()) {
            if (npc instanceof DwarfShopkeeper) {
                return (DwarfShopkeeper) npc;
            }
        }
        return null;
    }

    @Override
    public void update() {
        switch (playLevelScreenState) {

            case RUNNING:
                if (map == null || !map.stopsRunTimer()) {
                    runTimerFrames++;
                }
                updateKeyLocks();
                if (KeyBinds.isDown(KeyBinds.Action.TOGGLE_CONTROLS)) {
                    if (!hWasDown) {
                        showControls = !showControls;
                    }
                    hWasDown = true;
                } else {
                    hWasDown = false;
                }

                if (shopMenu.isOpen()) {
                    // the world is frozen while trading -- no player, no map, so
                    // you cannot walk off and leave the menu hanging in mid air
                    shopMenu.update(player);
                    if (dwarf != null) {
                        dwarf.setShopOpen(shopMenu.isOpen());
                    }
                    keyLocker.lockKey(pauseKey());
                    break;
                }

                if (Keyboard.isKeyDown(pauseKey()) && !keyLocker.isKeyLocked(pauseKey())) {
                    openPauseMenu();
                    break;
                }

                player.update();
                map.update(player);
                if (checklist != null) {
                    checklist.update(player);
                }

                if (dwarf != null && dwarf.consumeShopRequest()) {
                    shopMenu.open();
                    dwarf.setShopOpen(true);
                }
                break;

            case PAUSED:
                updatePauseMenu();
                break;

            case LEVEL_INTRO:
                introTimer--;
                if (introTimer <= 0) {
                    playLevelScreenState = PlayLevelScreenState.RUNNING;
                }
                break;

            case LEVEL_COMPLETED:
                if (levelCompletedStateChangeStart) {
                    screenTimer = LEVEL_TRANSITION_TIME;
                    levelCompletedStateChangeStart = false;
                } else {
                    levelClearedScreen.update();
                    screenTimer--;

                    if (screenTimer <= 0) {
                        if (currentLevel == 1) {
                            // Level 1 is complete. Start Level 2.
                            currentLevel = 2;
                            WanderingMonk.clearCheckpoint();
                            showIntroOnInit = true;
                            initialize();
                        } else if (currentLevel == 2) {
                            // Level 2 is complete. Start the Lava Boss level.
                            currentLevel = 3;
                            WanderingMonk.clearCheckpoint();
                            showIntroOnInit = true;
                            initialize();
                        } else if (currentLevel == 3) {
                            // The Lava Boss level is complete. Start the temple.
                            currentLevel = 4;
                            WanderingMonk.clearCheckpoint();
                            showIntroOnInit = true;
                            initialize();
                        } else if (currentLevel == 4) {
                            // The dragon flew you up from the temple. Start the Cloud level.
                            currentLevel = 5;
                            WanderingMonk.clearCheckpoint();
                            showIntroOnInit = true;
                            initialize();
                        } else {
                            // The Cloud level is complete. Return to the menu.
                            goBackToMenu();
                        }
                    }
                }
                break;

            case LEVEL_LOSE:
                levelLoseScreen.update();
                break;
        }
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {
        switch (playLevelScreenState) {

            case RUNNING:
                map.draw(graphicsHandler);
                player.draw(graphicsHandler);
                map.drawOverPlayer(graphicsHandler);
                drawCoinCounter(graphicsHandler);
                drawRunTimer(graphicsHandler);
                drawDashBar(graphicsHandler);
                drawHealthBar(graphicsHandler);
                drawControls(graphicsHandler);
                shopMenu.draw(graphicsHandler, player);
                break;

            case PAUSED:
                map.draw(graphicsHandler);
                player.draw(graphicsHandler);
                map.drawOverPlayer(graphicsHandler);
                drawCoinCounter(graphicsHandler);
                drawRunTimer(graphicsHandler);
                drawDashBar(graphicsHandler);
                drawHealthBar(graphicsHandler);
                drawControls(graphicsHandler);
                drawPauseMenu(graphicsHandler);
                break;

            case LEVEL_INTRO:
                drawLevelIntro(graphicsHandler);
                break;

            case LEVEL_COMPLETED:
                drawLevelCompleted(graphicsHandler);
                break;

            case LEVEL_LOSE:
                levelLoseScreen.draw(graphicsHandler);
                break;
        }
    }

    // pause menu

    private static Key pauseKey() {
        return KeyBinds.get(KeyBinds.Action.PAUSE);
    }

    private void updateKeyLocks() {
        if (Keyboard.isKeyUp(pauseKey())) keyLocker.unlockKey(pauseKey());
        if (Keyboard.isKeyUp(Key.ESC)) keyLocker.unlockKey(Key.ESC);
        if (Keyboard.isKeyUp(Key.ENTER)) keyLocker.unlockKey(Key.ENTER);
        if (Keyboard.isKeyUp(Key.UP)) keyLocker.unlockKey(Key.UP);
        if (Keyboard.isKeyUp(Key.DOWN)) keyLocker.unlockKey(Key.DOWN);
        if (Keyboard.isKeyUp(Key.W)) keyLocker.unlockKey(Key.W);
        if (Keyboard.isKeyUp(Key.S)) keyLocker.unlockKey(Key.S);
    }

    private void openPauseMenu() {
        playLevelScreenState = PlayLevelScreenState.PAUSED;
        pauseSelection = 0;
        keyBindMenu.close();
        keyLocker.lockKey(pauseKey());
        keyLocker.lockKey(Key.ESC);
        keyLocker.lockKey(Key.ENTER);
        keyLocker.lockKey(Key.UP);
        keyLocker.lockKey(Key.DOWN);
        keyLocker.lockKey(Key.W);
        keyLocker.lockKey(Key.S);
    }

    private void resumeFromPause() {
        playLevelScreenState = PlayLevelScreenState.RUNNING;
        keyBindMenu.close();
        keyLocker.lockKey(pauseKey());
        keyLocker.lockKey(Key.ESC);
    }

    private void updatePauseMenu() {
        // while the Controls screen is up it owns the input, otherwise the key
        // being bound would also work the pause menu underneath it
        if (keyBindMenu.isOpen()) {
            keyBindMenu.update();
            updateKeyLocks();
            keyLocker.lockKey(Key.ENTER);
            keyLocker.lockKey(pauseKey());
            keyLocker.lockKey(Key.ESC);
            return;
        }

        updateKeyLocks();

        boolean up = (Keyboard.isKeyDown(Key.UP) && !keyLocker.isKeyLocked(Key.UP))
                  || (Keyboard.isKeyDown(Key.W) && !keyLocker.isKeyLocked(Key.W));
        boolean down = (Keyboard.isKeyDown(Key.DOWN) && !keyLocker.isKeyLocked(Key.DOWN))
                    || (Keyboard.isKeyDown(Key.S) && !keyLocker.isKeyLocked(Key.S));

        if (up) {
            pauseSelection = (pauseSelection + PAUSE_OPTIONS.length - 1) % PAUSE_OPTIONS.length;
            keyLocker.lockKey(Key.UP);
            keyLocker.lockKey(Key.W);
        } else if (down) {
            pauseSelection = (pauseSelection + 1) % PAUSE_OPTIONS.length;
            keyLocker.lockKey(Key.DOWN);
            keyLocker.lockKey(Key.S);
        }

        boolean leave = (Keyboard.isKeyDown(Key.ESC) && !keyLocker.isKeyLocked(Key.ESC))
                || (Keyboard.isKeyDown(pauseKey()) && !keyLocker.isKeyLocked(pauseKey()));

        if (leave) {
            resumeFromPause();
        } else if (Keyboard.isKeyDown(Key.ENTER) && !keyLocker.isKeyLocked(Key.ENTER)) {
            keyLocker.lockKey(Key.ENTER);
            switch (pauseSelection) {
                case 0:
                    resumeFromPause();
                    break;
                case 1:
                    WanderingMonk.clearCheckpoint();
                    resetLevel();
                    break;
                case 2:
                    keyBindMenu.open();
                    break;
                case 3:
                    goBackToMenu();
                    break;
            }
        }
    }

    private void drawPauseMenu(GraphicsHandler graphicsHandler) {
        // the Controls screen replaces the pause menu rather than sitting on top
        // of it -- two stacked panels left the pause options showing through
        if (keyBindMenu.isOpen()) {
            keyBindMenu.draw(graphicsHandler);
            return;
        }

        int w = ScreenManager.getScreenWidth();
        int h = ScreenManager.getScreenHeight();

        // dim the frozen game
        graphicsHandler.drawFilledRectangle(0, 0, w, h, new Color(0, 0, 0, 170));

        // Panel sized from the window rather than fixed at 420x330, which
        // the four options plus the hint line overflowed -- "Main Menu" was
        // drawn through the bottom border with the hint on top of it.
        int panelW = Math.max(460, Math.min(680, Math.round(w * 0.56f)));
        int panelH = Math.max(380, Math.min(560, Math.round(h * 0.66f)));
        int panelX = (w - panelW) / 2;
        int panelY = (h - panelH) / 2;
        graphicsHandler.drawFilledRectangleWithBorder(
            panelX, panelY, panelW, panelH,
            new Color(25, 25, 35, 235), Color.white, 3
        );

        drawCenteredText(graphicsHandler, "PAUSED", panelY + Math.round(panelH * 0.14f),
            new Font("Arial", Font.BOLD, 46), Color.white);

        Font optionFont = new Font("Arial", Font.PLAIN, 30);
        int optionY = panelY + Math.round(panelH * 0.36f);
        int optionGap = Math.round(panelH * 0.135f);
        for (int i = 0; i < PAUSE_OPTIONS.length; i++) {
            boolean selected = (i == pauseSelection);
            String label = selected ? "> " + PAUSE_OPTIONS[i] + " <" : PAUSE_OPTIONS[i];
            drawCenteredText(graphicsHandler, label, optionY + i * optionGap, optionFont,
                selected ? new Color(255, 215, 80) : new Color(200, 200, 200));
        }

        drawCenteredText(graphicsHandler, "Up/Down to select   Enter to confirm   Esc to resume",
            panelY + panelH - 30, new Font("Arial", Font.PLAIN, 15), new Color(170, 170, 170));
    }

    // level transition

    private void drawLevelCompleted(GraphicsHandler graphicsHandler) {
        int w = ScreenManager.getScreenWidth();
        int h = ScreenManager.getScreenHeight();
        int elapsed = LEVEL_TRANSITION_TIME - screenTimer;

        if (elapsed < FADE_OUT_TIME) {
            // keep showing the finished level while it fades to black
            map.draw(graphicsHandler);
            player.draw(graphicsHandler);
            map.drawOverPlayer(graphicsHandler);
            int alpha = Math.min(255, elapsed * 255 / FADE_OUT_TIME);
            graphicsHandler.drawFilledRectangle(0, 0, w, h, new Color(0, 0, 0, alpha));
        } else {
            graphicsHandler.drawFilledRectangle(0, 0, w, h, Color.black);

            // fade the text in over the first half second of the black screen
            int textAlpha = Math.min(255, (elapsed - FADE_OUT_TIME) * 255 / 30);
            String completionMessage = currentLevel == 3
                ? "Boss Cleared! Congratulations!"
                : currentLevel == 4
                ? "Up into the clouds..."
                : "Level " + currentLevel + " Cleared!";
            drawCenteredText(graphicsHandler, completionMessage, h / 2 - 40,
                new Font("Arial", Font.BOLD, 44), new Color(255, 255, 255, textAlpha));
            if (currentLevel == 1) {
                drawCenteredText(graphicsHandler, "Get ready for Level 2...", h / 2 + 30,
                    new Font("Arial", Font.PLAIN, 22), new Color(200, 200, 200, textAlpha));
            } else if (currentLevel == 2) {
                drawCenteredText(graphicsHandler, "Warning: A boss fight is coming!", h / 2 + 30,
                    new Font("Arial", Font.BOLD, 22), new Color(255, 190, 110, textAlpha));
            }
        }
    }

    private void drawLevelIntro(GraphicsHandler graphicsHandler) {
        int w = ScreenManager.getScreenWidth();
        int h = ScreenManager.getScreenHeight();

        // the new level is already loaded underneath the title card
        map.draw(graphicsHandler);
        player.draw(graphicsHandler);
        map.drawOverPlayer(graphicsHandler);
        drawCoinCounter(graphicsHandler);
        drawDashBar(graphicsHandler);
        drawHealthBar(graphicsHandler);

        int elapsed = INTRO_HOLD_TIME + INTRO_FADE_TIME - introTimer;
        int alpha = 255;
        if (elapsed > INTRO_HOLD_TIME) {
            alpha = 255 - (elapsed - INTRO_HOLD_TIME) * 255 / INTRO_FADE_TIME;
        }
        alpha = Math.max(0, Math.min(255, alpha));

        graphicsHandler.drawFilledRectangle(0, 0, w, h, new Color(0, 0, 0, alpha));
        String introTitle = currentLevel == 3 ? "Lava Boss Fight"
            : currentLevel == 4 ? "The Monk's Temple"
            : "Level " + currentLevel;
        drawCenteredText(graphicsHandler, introTitle, h / 2 - 30,
            new Font("Arial", Font.BOLD, 56), new Color(255, 255, 255, alpha));
    }

    private void drawCenteredText(GraphicsHandler graphicsHandler, String text, int y, Font font, Color color) {
        Graphics2D g = graphicsHandler.getGraphics();
        FontMetrics fm = g.getFontMetrics(font);
        int x = (ScreenManager.getScreenWidth() - fm.stringWidth(text)) / 2;
        graphicsHandler.drawString(text, x, y + fm.getAscent(), font, color);
    }

    public PlayLevelScreenState getPlayLevelScreenState() {
        return playLevelScreenState;
    }

    // Coin icon plus a reserved 5-digit field, right edge a fixed margin from the
    // window edge. The field is reserved up front, so the icon and slot 0 never move
    // no matter how many digits the count has.
    /** mm:ss.cc, centred at the top, between the dash bar and the coins. */
    private void drawRunTimer(GraphicsHandler graphicsHandler) {
        String time = formatRunTime(runTimerFrames);
        Font font = new Font("Consolas", Font.BOLD, 26);
        int width = graphicsHandler.getGraphics().getFontMetrics(font).stringWidth(time);
        int x = ScreenManager.getScreenWidth() / 2 - width / 2;
        graphicsHandler.drawFilledRectangle(
            x - 14, HUD_TOP - 4, width + 28, 34, new Color(14, 20, 38, 150));
        graphicsHandler.drawStringWithOutline(
            time, x, HUD_TOP + 22, font, new Color(255, 236, 170), Color.black, 3);
    }

    public static String formatRunTime(int frames) {
        int totalHundredths = Math.round(frames * 100f / 60f);
        int minutes = totalHundredths / 6000;
        int seconds = (totalHundredths / 100) % 60;
        int hundredths = totalHundredths % 100;
        return String.format("%d:%02d.%02d", minutes, seconds, hundredths);
    }

    private void drawCoinCounter(GraphicsHandler graphicsHandler) {
        int fieldWidth = coinDisplay.fieldWidth(COIN_SLOTS);
        int blockWidth = COIN_ICON_SIZE + COIN_ICON_GAP + fieldWidth;
        int blockX = ScreenManager.getScreenWidth() - HUD_MARGIN - blockWidth;

        graphicsHandler.drawImage(coinIcon, blockX, HUD_TOP, COIN_ICON_SIZE, COIN_ICON_SIZE);

        int digitsX = blockX + COIN_ICON_SIZE + COIN_ICON_GAP;
        int digitsY = HUD_TOP + (COIN_ICON_SIZE - coinDisplay.slotHeight()) / 2;
        coinDisplay.drawInSlots(graphicsHandler, player.getCoins(), digitsX, digitsY, COIN_SLOTS);
    }

    private void drawDashBar(GraphicsHandler graphicsHandler)
    {
        int x = 20;
        int y = 20;
        int width = 100;
        int height = 12;

        float fill = 1f;

        if (player.getDashCooldownTimer() > 0) {
            fill = 1f - (
                (float) player.getDashCooldownTimer()
                / player.getDashCooldown()
            );
        }

        fill = Math.max(0f, Math.min(1f, fill));

        int fillWidth = (int) (width * fill);

        graphicsHandler.drawFilledRectangle(
            x, y, width, height,
            new Color(40, 40, 40)
        );

        Color fillColor = fill >= 1f
            ? new Color(80, 220, 100)
            : new Color(230, 150, 50);

        if (fillWidth > 0) {
            graphicsHandler.drawFilledRectangle(
                x, y, fillWidth, height, fillColor
            );
        }

        graphicsHandler.drawRectangle(
            x, y, width, height, Color.white, 2
        );
    }

    private void drawHealthBar(GraphicsHandler graphicsHandler) {
        int x = 20;
        int y = 45;
        int width = 120;
        int height = 14;

        float fill = (float) player.getHealth()
            / player.getMaxHealth();

        fill = Math.max(0f, Math.min(1f, fill));

        int fillWidth = (int) (width * fill);

        graphicsHandler.drawFilledRectangle(
            x, y, width, height,
            new Color(40, 40, 40)
        );

        Color color = fill > 0.5f
            ? new Color(80, 200, 90)
            : fill > 0.25f
                ? new Color(230, 170, 40)
                : new Color(210, 50, 45);

        if (fillWidth > 0) {
            graphicsHandler.drawFilledRectangle(
                x, y, fillWidth, height, color
            );
        }

        graphicsHandler.drawRectangle(
            x, y, width, height, Color.white, 2
        );
    }

    private void drawControls(GraphicsHandler graphicsHandler) {
        if (showControls && checklist != null) {
            checklist.draw(graphicsHandler);
        }
    }

    @Override
    public void onLevelCompleted() {
        if (playLevelScreenState != PlayLevelScreenState.LEVEL_COMPLETED) {
            playLevelScreenState = PlayLevelScreenState.LEVEL_COMPLETED;
            levelCompletedStateChangeStart = true;
        }
    }

    @Override
    public void onDeath() {
        if (playLevelScreenState != PlayLevelScreenState.LEVEL_LOSE) {
            playLevelScreenState = PlayLevelScreenState.LEVEL_LOSE;
        }
    }

    public void resetLevel() {
        // Restart the current level, not always Level 1.
        initialize();
    }

    public void goBackToMenu() {
        // whatever was playing belongs to the level, not to the menu
        Engine.MusicPlayer.stopAll();
        WanderingMonk.clearCheckpoint();
        screenCoordinator.setGameState(GameState.MENU);
    }

    private enum PlayLevelScreenState {
        RUNNING,
        PAUSED,
        LEVEL_INTRO,
        LEVEL_COMPLETED,
        LEVEL_LOSE
    }
}