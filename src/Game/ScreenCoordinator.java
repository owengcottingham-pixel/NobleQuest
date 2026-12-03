package Game;

import Engine.DefaultScreen;
import Engine.GraphicsHandler;
import Engine.Screen;
import Screens.CreditsScreen;
import Screens.MenuScreen;
import Screens.PlayLevelScreen;
import Screens.StoryIntroScreen;

public class ScreenCoordinator extends Screen {

    protected Screen currentScreen = new DefaultScreen();

    protected GameState gameState;
    protected GameState previousGameState;

    private StoryIntroScreen transitionStory;

    private boolean storyPlaying = false;

    private int currentStoryLevel = 1;

    private boolean wasLevelIntro = false;

    public GameState getGameState() {
        return gameState;
    }

    public void setGameState(GameState gameState) {
        this.gameState = gameState;
    }

    @Override
    public void initialize() {

        gameState = GameState.MENU;

        storyPlaying = false;
        transitionStory = null;
        currentStoryLevel = 1;
        wasLevelIntro = false;
    }

    @Override
    public void update() {

        // Freeze gameplay while a cutscene is playing.
        if (storyPlaying) {

            transitionStory.update();

            if (transitionStory.isFinished()) {

                storyPlaying = false;
                transitionStory = null;
            }

            return;
        }

        do {

            if (previousGameState != gameState) {

                switch (gameState) {

                    case MENU:

                        currentScreen = new MenuScreen(this);

                        storyPlaying = false;
                        transitionStory = null;
                        currentStoryLevel = 1;
                        wasLevelIntro = false;

                        break;

                    case STORY_INTRO:

                        currentScreen =
                            new StoryIntroScreen(this);

                        break;

                    case LEVEL:

                        currentScreen =
                            new PlayLevelScreen(this);

                        currentStoryLevel = 1;
                        wasLevelIntro = false;

                        break;

                    case CREDITS:

                        currentScreen =
                            new CreditsScreen(this);

                        break;
                }

                currentScreen.initialize();
            }

            previousGameState = gameState;

            currentScreen.update();

            // Detect transitions between levels.
            if (gameState == GameState.LEVEL
                    && currentScreen instanceof PlayLevelScreen) {

                PlayLevelScreen playScreen =
                    (PlayLevelScreen) currentScreen;

                Object state =
                    playScreen.getPlayLevelScreenState();

                boolean isLevelIntro =
                    "LEVEL_INTRO".equals(String.valueOf(state));

                // Only trigger once when entering LEVEL_INTRO.
                if (isLevelIntro && !wasLevelIntro) {

                    wasLevelIntro = true;

                    currentStoryLevel++;

                    // Play the Level 2 or Level 3 cutscene.
                    if (currentStoryLevel == 2
                            || currentStoryLevel == 3) {

                        transitionStory =
                            new StoryIntroScreen(
                                this,
                                currentStoryLevel
                            );

                        transitionStory.initialize();

                        storyPlaying = true;

                        return;
                    }
                }

                wasLevelIntro = isLevelIntro;
            }

        } while (previousGameState != gameState);
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {

        if (storyPlaying && transitionStory != null) {

            transitionStory.draw(graphicsHandler);

        } else {

            currentScreen.draw(graphicsHandler);
        }
    }
}