package Engine;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/*
 * The JFrame that holds the GamePanel
 * Just does some setup and exposes the gamePanel's screenManager to allow an external class to setup their own content and attach it to this engine.
 */
public class GameWindow {
	private JFrame gameWindow;
	private GamePanel gamePanel;
	private Rectangle windowedBounds;
	private JMenuBar windowedMenuBar;
	private JCheckBoxMenuItem fullscreenItem;
	private KeyEventDispatcher fullscreenKeyDispatcher;
	private boolean fullscreen;
	private boolean toggleKeyDown;

	private static final String TITLE = "NobleQuest";
	private static final String ICON_FILE = "GameIcon.png";
	// the sizes Windows, macOS and Linux ask for between them
	private static final int[] ICON_SIZES = { 16, 20, 24, 32, 48, 64, 128, 256 };

	public GameWindow() {
		gameWindow = new JFrame(TITLE);
		setWindowIcon();
		gamePanel = new GamePanel();
		gamePanel.setFocusable(true);
		gameWindow.setContentPane(gamePanel);
		setupWindowMenu();
		gameWindow.setSize(Config.GAME_WINDOW_WIDTH, Config.GAME_WINDOW_HEIGHT);
		gameWindow.setLocationRelativeTo(null);
		gameWindow.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // it'd be nice if this actually worked more than 1/3rd of the time
		gameWindow.setVisible(true);
		gamePanel.setupGame();
		setupFullscreenKeyDispatcher();
		gamePanel.requestFocusInWindow();
	}

	/*
	 * The knight's helm on the title bar, the alt-tab list and the taskbar.
	 *
	 * The icon is read straight with ImageIO rather than through ImageLoader,
	 * because ImageLoader rebuilds every image around the magenta key and
	 * throws the alpha channel away -- fine for sprites drawn on a map, wrong
	 * for an icon, which needs real transparency or it sits in a square.
	 *
	 * Windows picks whichever size fits the slot it is filling, so it is handed
	 * the whole set, scaled with nearest neighbour to keep the pixel art sharp;
	 * only the sizes smaller than the art are smoothed, where sharp would just
	 * drop every other pixel. macOS takes its dock icon from the Taskbar class
	 * instead, which does not exist on every platform, hence the guard.
	 *
	 * None of this is worth a crash on a machine where the file is missing, so
	 * a failure leaves the default coffee cup and the game carries on.
	 */
	private void setWindowIcon() {
		try {
			BufferedImage icon = ImageIO.read(new File(Config.RESOURCES_PATH + ICON_FILE));
			if (icon == null) {
				return;
			}
			List<Image> sizes = new ArrayList<Image>();
			for (int size : ICON_SIZES) {
				sizes.add(scaled(icon, size));
			}
			gameWindow.setIconImages(sizes);
			try {
				if (Taskbar.isTaskbarSupported()) {
					Taskbar.getTaskbar().setIconImage(scaled(icon, 256));
				}
			} catch (UnsupportedOperationException | SecurityException ignored) {
				// the dock icon is a nicety; the window icon above is the real one
			}
		} catch (Exception e) {
			System.out.println("Could not load " + ICON_FILE + ", using the default window icon. " + e);
		}
	}

	private Image scaled(BufferedImage icon, int size) {
		BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
				size >= icon.getWidth() ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
						: RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(icon, 0, 0, size, size, null);
		g.dispose();
		return out;
	}

	private void setupWindowMenu() {
		windowedMenuBar = new JMenuBar();
		JMenu viewMenu = new JMenu("View");
		fullscreenItem = new JCheckBoxMenuItem("Fullscreen (F11)");
		fullscreenItem.addActionListener(event -> toggleFullscreen());
		viewMenu.add(fullscreenItem);
		windowedMenuBar.add(viewMenu);
		gameWindow.setJMenuBar(windowedMenuBar);
		gameWindow.setResizable(true);
	}

	private void setupFullscreenKeyDispatcher() {
		fullscreenKeyDispatcher = event -> {
			int keyCode = event.getKeyCode();
			if (event.getID() == KeyEvent.KEY_RELEASED
					&& (keyCode == KeyEvent.VK_F11 || keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_ESCAPE)) {
				toggleKeyDown = false;
				return false;
			}

			boolean toggleKey = keyCode == KeyEvent.VK_F11
					|| (keyCode == KeyEvent.VK_ENTER && event.isAltDown());
			boolean exitKey = fullscreen && keyCode == KeyEvent.VK_ESCAPE;
			if (!toggleKey && !exitKey) {
				return false;
			}

			if (gameWindow.isActive() && event.getID() == KeyEvent.KEY_PRESSED && !toggleKeyDown) {
				toggleKeyDown = true;
				if (toggleKey || fullscreen) {
					SwingUtilities.invokeLater(this::toggleFullscreen);
				}
				event.consume();
			}
			return event.isConsumed();
		};
		KeyboardFocusManager.getCurrentKeyboardFocusManager()
				.addKeyEventDispatcher(fullscreenKeyDispatcher);
		gameWindow.addWindowListener(new WindowAdapter() {
			@Override
			public void windowActivated(WindowEvent event) {
				SwingUtilities.invokeLater(gamePanel::requestFocusInWindow);
			}

			@Override
			public void windowClosed(WindowEvent event) {
				KeyboardFocusManager.getCurrentKeyboardFocusManager()
						.removeKeyEventDispatcher(fullscreenKeyDispatcher);
			}
		});
	}

	private void toggleFullscreen() {
		if (fullscreen) {
			gameWindow.dispose();
			gameWindow.setUndecorated(false);
			gameWindow.setBounds(windowedBounds);
			gameWindow.setJMenuBar(windowedMenuBar);
			gameWindow.setVisible(true);
			fullscreen = false;
		} else {
			windowedBounds = gameWindow.getBounds();
			Rectangle screenBounds = gameWindow.getGraphicsConfiguration().getBounds();
			gameWindow.dispose();
			gameWindow.setUndecorated(true);
			gameWindow.setJMenuBar(null);
			gameWindow.setBounds(screenBounds);
			gameWindow.setVisible(true);
			fullscreen = true;
		}
		fullscreenItem.setSelected(fullscreen);
		gameWindow.getRootPane().revalidate();
		gameWindow.toFront();
		gameWindow.requestFocus();
		SwingUtilities.invokeLater(gamePanel::requestFocusInWindow);
	}

	// triggers the game loop to start as defined in the GamePanel class
	public void startGame() {
		gamePanel.startGame();
	}

	public ScreenManager getScreenManager() {
		return gamePanel.getScreenManager();
	}
}
