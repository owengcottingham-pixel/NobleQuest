
package Screens;

import Engine.*;
import Game.GameState;
import Game.ScreenCoordinator;
import SpriteFont.SpriteFont;
import java.awt.Canvas;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.image.BufferedImage;

public class MenuScreen extends Screen {

    protected ScreenCoordinator screenCoordinator;

    protected int currentMenuItemHovered = 0;

    protected SpriteFont playGame;
    protected SpriteFont settings;
    protected SpriteFont credits;

    // Images
    protected BufferedImage logo;
    protected BufferedImage menuButton;
    protected BufferedImage backgroundImage;

    // Screen dimensions
    protected int screenWidth = 800;
    protected int screenHeight = 600;

    // Logo dimensions and position
    protected int logoWidth = 450;
    protected int logoHeight = 450;
    protected int logoX;
    protected int logoY = -50;

    // Button dimensions
    protected int buttonWidth = 250;
    protected int buttonHeight = 150;
    protected int buttonX;

    // Button positions
    protected int playButtonY = 275;
    protected int settingsButtonY = 375;
    protected int creditsButtonY = 475;

    // Text settings
    protected int fontSize = 30;

    // Keyboard controls
    protected int keyPressTimer = 0;
    protected KeyLocker keyLocker = new KeyLocker();

    // Colors
    protected Color normalColor = Color.WHITE;
    protected Color selectedColor = new Color(255, 215, 0);

    /*
     * SETTINGS opens the same Controls panel the pause menu uses, rather than a
     * second copy of it. It draws itself over whatever is behind it, so the menu
     * stays on screen underneath and Esc drops straight back to it.
     */
    private final KeyBindMenu keyBindMenu = new KeyBindMenu();

    public MenuScreen(ScreenCoordinator screenCoordinator) {
        this.screenCoordinator = screenCoordinator;
    }

    @Override
    public void initialize() {

        // Load images
        // the file on disk is Logo.PNG: Windows does not care about the case
        // but Linux and macOS do, and the menu was crashing on them
        logo = ImageLoader.load("Logo.PNG");
        menuButton = ImageLoader.load("Menubutton.PNG");
        backgroundImage = ImageLoader.load("Background.png");

        // Center logo and buttons
        logoX = (screenWidth - logoWidth) / 2;
        buttonX = (screenWidth - buttonWidth) / 2;

        // Font settings
        Font menuFont = new Font(
            "Arial",
            Font.PLAIN,
            fontSize
        );

        FontMetrics metrics =
            new Canvas().getFontMetrics(menuFont);

        int playX = (screenWidth -
            metrics.stringWidth("PLAY GAME")) / 2;

        int settingsX = (screenWidth -
            metrics.stringWidth("SETTINGS")) / 2;

        int creditsX = (screenWidth -
            metrics.stringWidth("CREDITS")) / 2;

        int textOffset =
            (buttonHeight - metrics.getHeight()) / 2;

        // PLAY GAME
        playGame = new SpriteFont(
            "PLAY GAME",
            playX,
            playButtonY + textOffset,
            "Arial",
            fontSize,
            normalColor
        );

        playGame.setOutlineColor(Color.BLACK);
        playGame.setOutlineThickness(3);

        // SETTINGS
        settings = new SpriteFont(
            "SETTINGS",
            settingsX,
            settingsButtonY + textOffset,
            "Arial",
            fontSize,
            normalColor
        );

        settings.setOutlineColor(Color.BLACK);
        settings.setOutlineThickness(3);

        // CREDITS
        credits = new SpriteFont(
            "CREDITS",
            creditsX,
            creditsButtonY + textOffset,
            "Arial",
            fontSize,
            normalColor
        );

        credits.setOutlineColor(Color.BLACK);
        credits.setOutlineThickness(3);

        layoutMenu();

        // Reset menu selection
        currentMenuItemHovered = 0;
        keyPressTimer = 0;

        keyLocker.lockKey(Key.ENTER);
        keyBindMenu.close();
    }

    @Override
    public void update() {

        // While the Controls panel is up it owns the keyboard: the menu must
        // not scroll behind it, and Enter in there binds a key rather than
        // picking a menu item.
        if (keyBindMenu.isOpen()) {
            keyBindMenu.update();
            if (!keyBindMenu.isOpen()) {
                // closing it must not let the Enter that closed it fall
                // through and immediately reopen the panel
                keyLocker.lockKey(Key.ENTER);
            }
            return;
        }

        // Move selection down
        if (Keyboard.isKeyDown(Key.DOWN)
                && keyPressTimer == 0) {

            currentMenuItemHovered++;
            keyPressTimer = 14;
            MusicPlayer.playOnce(MusicPlayer.MENU_SELECT, 0.65f);

        } else if (Keyboard.isKeyDown(Key.UP)
                && keyPressTimer == 0) {

            currentMenuItemHovered--;
            keyPressTimer = 14;
            MusicPlayer.playOnce(MusicPlayer.MENU_SELECT, 0.65f);

        } else if (keyPressTimer > 0) {
            keyPressTimer--;
        }

        // Loop through menu options
        if (currentMenuItemHovered > 2) {
            currentMenuItemHovered = 0;
        } else if (currentMenuItemHovered < 0) {
            currentMenuItemHovered = 2;
        }

        // Reset text colors
        playGame.setColor(normalColor);
        settings.setColor(normalColor);
        credits.setColor(normalColor);

        // Highlight selected option
        if (currentMenuItemHovered == 0) {
            playGame.setColor(selectedColor);

        } else if (currentMenuItemHovered == 1) {
            settings.setColor(selectedColor);

        } else if (currentMenuItemHovered == 2) {
            credits.setColor(selectedColor);
        }

        // Unlock ENTER when released
        if (Keyboard.isKeyUp(Key.ENTER)) {
            keyLocker.unlockKey(Key.ENTER);
        }

        // Select menu option
        if (!keyLocker.isKeyLocked(Key.ENTER)
                && Keyboard.isKeyDown(Key.ENTER)) {

            keyLocker.lockKey(Key.ENTER);
            MusicPlayer.playOnce(MusicPlayer.MENU_SELECT, 0.75f);

            if (currentMenuItemHovered == 0) {

                // PLAY GAME
                // Open the story intro before Level 1
                screenCoordinator.setGameState(
                    GameState.STORY_INTRO
                );

            } else if (currentMenuItemHovered == 1) {

                // SETTINGS
                keyBindMenu.open();

            } else if (currentMenuItemHovered == 2) {

                // CREDITS
                screenCoordinator.setGameState(
                    GameState.CREDITS
                );
            }
        }
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {

        layoutMenu();

        // Draw background across entire screen
        if (backgroundImage != null) {

            graphicsHandler.drawImage(
                backgroundImage,
                0,
                0,
                screenWidth,
                screenHeight
            );

        } else {

            // Fallback sky-blue background
            graphicsHandler.drawFilledRectangle(
                0,
                0,
                screenWidth,
                screenHeight,
                new Color(135, 206, 235)
            );
        }

        // Draw centered logo
        if (logo != null) {

            graphicsHandler.drawImage(
                logo,
                logoX,
                logoY,
                logoWidth,
                logoHeight
            );
        }

        // Draw button images behind text
        if (menuButton != null) {

            // PLAY GAME button
            graphicsHandler.drawImage(
                menuButton,
                buttonX,
                playButtonY,
                buttonWidth,
                buttonHeight
            );

            // SETTINGS button
            graphicsHandler.drawImage(
                menuButton,
                buttonX,
                settingsButtonY,
                buttonWidth,
                buttonHeight
            );

            // CREDITS button
            graphicsHandler.drawImage(
                menuButton,
                buttonX,
                creditsButtonY,
                buttonWidth,
                buttonHeight
            );
        }

        // Draw text on top of buttons
        playGame.draw(graphicsHandler);
        settings.draw(graphicsHandler);
        credits.draw(graphicsHandler);

        if (keyBindMenu.isOpen()) {
            keyBindMenu.draw(graphicsHandler);
        }
    }

    private void layoutMenu() {

        screenWidth = ScreenManager.getScreenWidth();
        screenHeight = ScreenManager.getScreenHeight();

        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }

        float scale = Math.min(
            screenWidth / 800.0f,
            screenHeight / 650.0f
        );

        float offsetX =
            (screenWidth - 800 * scale) / 2;

        float offsetY =
            (screenHeight - 650 * scale) / 2;

        // Scale logo
        logoWidth = Math.round(450 * scale);
        logoHeight = Math.round(450 * scale);

        logoX = (screenWidth - logoWidth) / 2;
        logoY = Math.round(offsetY - 50 * scale);

        // Scale buttons
        buttonWidth = Math.round(250 * scale);
        buttonHeight = Math.round(150 * scale);

        buttonX = (screenWidth - buttonWidth) / 2;

        playButtonY =
            Math.round(offsetY + 275 * scale);

        settingsButtonY =
            Math.round(offsetY + 375 * scale);

        creditsButtonY =
            Math.round(offsetY + 475 * scale);

        fontSize = Math.max(
            1,
            Math.round(30 * scale)
        );

        // Update text positions
        Font menuFont = new Font(
            "Arial",
            Font.PLAIN,
            fontSize
        );

        FontMetrics metrics =
            new Canvas().getFontMetrics(menuFont);

        int textOffset =
            (buttonHeight - metrics.getHeight()) / 2;

        playGame.setFontSize(fontSize);
        playGame.setLocation(
            (screenWidth -
                metrics.stringWidth("PLAY GAME")) / 2,
            playButtonY + textOffset
        );

        settings.setFontSize(fontSize);
        settings.setLocation(
            (screenWidth -
                metrics.stringWidth("SETTINGS")) / 2,
            settingsButtonY + textOffset
        );

        credits.setFontSize(fontSize);
        credits.setLocation(
            (screenWidth -
                metrics.stringWidth("CREDITS")) / 2,
            creditsButtonY + textOffset
        );
    }
}
