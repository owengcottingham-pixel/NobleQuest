package Maps;

import Enemies.CloudGlod;
import EnhancedMapTiles.ArenaCloud;
import EnhancedMapTiles.ArenaGate;
import EnhancedMapTiles.BouncyPlatform;
import EnhancedMapTiles.BookOfKnowledge;
import Engine.GraphicsHandler;
import Engine.ImageLoader;
import Engine.MusicPlayer;
import Engine.ScreenManager;
import GameObject.Rectangle;
import Level.EnhancedMapTile;
import Level.Map;
import Level.MapTile;
import Level.NPC;
import Level.Player;
import NPCs.WanderingMonk;
import Tilesets.CloudTileset;
import Utils.Point;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Random;

/*
 * Level 5 - the cloud level, reached from the monk temple.
 *
 * The first three quarters is the run Michael laid out: open sky with almost
 * nothing solid in it, crossed by bouncing rather than jumping. Past the end of
 * that run the map is widened in code into a boss arena. Walking in trips a
 * trigger, cloud walls boil up behind and ahead, a second tier of clouds fades
 * into existence to give the player somewhere higher to stand, and Cloud Glod
 * drops in from above.
 *
 * The arena is appended at runtime instead of being drawn into
 * cloud_level_map.txt on purpose. The map file is the shared one, and widening
 * it by hand would put thirty columns of churn in everyone else's diff for a
 * change that is really just "the level keeps going".
 */
public class CloudLevel extends Map {

    private static final int TILE_SCALE = 3;
    private static final int TILE = 48;                 // 16px tile at scale 3

    // the arena, in tile columns past the end of the authored map
    private static final int ARENA_EXTRA_COLUMNS = 34;
    private static final int LEFT_GATE_COLUMN = 188;
    private static final int RIGHT_GATE_COLUMN = 219;
    private static final int TRIGGER_COLUMN = 193;
    private static final int FLOOR_ROW = 33;
    private static final int LOWER_TIER_ROW = 29;
    private static final int GLOD_EYE_ROW = 22;
    // The gates have to out-reach the player in both directions. The best
    // bounce in the arena tops out around row 18.7, and a gap in the floor
    // beside a gate lets them walk out underneath it, so these run from well
    // above that apex down past the bottom of the map.
    // The scroll settles just above the arena floor so it is walked into
    // rather than bounced at -- the fight is over by then, and making the
    // prize another platforming problem is a poor way to end it.
    private static final int BOOK_REST_ROW = 31;
    private static final int GATE_TOP_ROW = 14;
    // CloudWall.png is 36x48 and tiles vertically; eleven of them scaled by
    // three is 1584px, which is thirty-three tile rows -- from row 14 that
    // reaches past the bottom of the map
    private static final int WALL_WIDTH = 36;
    private static final int WALL_HEIGHT = 48;
    private static final int WALL_REPEATS = 11;

    // how far down inside Glod's sprite his eye sits, scaled
    private static final int GLOD_EYE_OFFSET = (43 + 9) * TILE_SCALE;
    private static final int GLOD_HALF_WIDTH = 120 * TILE_SCALE / 2;

    private static final int CLOUD_SPAWN_GAP = 16;      // frames between each

    private static final String BOSS_THEME = "BossTheme.wav";

    // a monk is 105px from his top edge to the soles of his feet, and a cloud
    // shelf's surface sits 9px down inside its tile: 105 - 9 = 96
    private static final int MONK_LIFT = 96;

    private enum Puff {
        SMALL("CloudBouncySmall.png", 1, 3, 31),
        MEDIUM("CloudBouncyMedium.png", 2, 3, 45),
        LARGE("CloudBouncyLarge.png", 3, 3, 76);

        private final String sheet;
        private final int x, y, width;

        Puff(String sheet, int x, int y, int width) {
            this.sheet = sheet;
            this.x = x;
            this.y = y;
            this.width = width;
        }

        private Rectangle bounds() {
            return new Rectangle(x, y, width, 4);
        }
    }

    // where the conjured second tier appears, and how hard each one throws
    /*
     * The second tier, conjured once the fight starts. It has to sit below the
     * bottom of Glod's sprite or he drifts straight through it, and high enough
     * that a bounce off it clears his eye -- that is the whole point of it
     * appearing. Rows 26 and 27 are the band that satisfies both.
     */
    private static final int[][] SUMMONED_CLOUDS = {
        { 194, 26, 17 },
        { 201, 27, 17 },
        { 208, 26, 17 },
        { 214, 27, 17 },
        { 197, 26, 17 },
        { 211, 27, 17 },
    };

    private final Random random = new Random();

    private CloudGlod glod;
    private ArenaGate leftGate;
    private ArenaGate rightGate;
    private BookOfKnowledge book;
    private final ArrayList<ArenaCloud> arenaClouds = new ArrayList<>();

    private boolean fightStarted;
    private boolean fightFinished;
    private int summonTimer;
    private int summonIndex;
    private float shake;
    private boolean shakeApplied;

    public CloudLevel() {
        super("cloud_level_map.txt", new CloudTileset());

        // two rows above the shelf, so the player drops onto it rather than
        // beginning embedded in it
        MapTile start = getMapTile(4, 30);
        if (start != null) {
            this.playerStartPosition = start.getLocation();
        }

        this.background = ImageLoader.load("SkyBackground.png");

        extendIntoArena();
        buildApproachAndFloor();

    }

    @Override
    public void reset() {
        super.reset();
        glod = null;
        leftGate = null;
        rightGate = null;
        book = null;
        arenaClouds.clear();
        fightStarted = false;
        fightFinished = false;
        summonTimer = 0;
        summonIndex = 0;
        shake = 0f;
        // the player died and the level is rebuilding: drop his theme and
        // let the level music back in. The fight starts his again when they
        // walk into the arena a second time.
        MusicPlayer.endOverride();
        extendIntoArena();
        buildApproachAndFloor();

    }

    // ---- the authored run ----------------------------------------------

    @Override
    public ArrayList<EnhancedMapTile> loadEnhancedMapTiles() {
        ArrayList<EnhancedMapTile> tiles = new ArrayList<>();

        // opening run, low and gentle
        addCloud(tiles, 13, 30, Puff.MEDIUM, 17f);
        addCloud(tiles, 20, 28, Puff.SMALL, 16f);
        addCloud(tiles, 25, 31, Puff.MEDIUM, 18f);
        addCloud(tiles, 32, 27, Puff.SMALL, 16f);
        addCloud(tiles, 37, 30, Puff.LARGE, 19f);
        addCloud(tiles, 47, 26, Puff.MEDIUM, 17f);
        addCloud(tiles, 54, 29, Puff.SMALL, 16f);

        // climbing towards the high run
        addCloud(tiles, 66, 27, Puff.MEDIUM, 18f);
        addCloud(tiles, 73, 23, Puff.SMALL, 16f);
        addCloud(tiles, 78, 26, Puff.MEDIUM, 17f);
        addCloud(tiles, 85, 22, Puff.SMALL, 17f);
        addCloud(tiles, 91, 25, Puff.LARGE, 20f);     // the big launch
        addCloud(tiles, 102, 19, Puff.MEDIUM, 17f);
        addCloud(tiles, 109, 22, Puff.SMALL, 16f);
        addCloud(tiles, 114, 26, Puff.MEDIUM, 17f);

        // the descent to the finish
        addCloud(tiles, 128, 28, Puff.MEDIUM, 18f);
        addCloud(tiles, 135, 24, Puff.SMALL, 16f);
        addCloud(tiles, 140, 27, Puff.LARGE, 19f);
        addCloud(tiles, 150, 23, Puff.MEDIUM, 17f);
        addCloud(tiles, 157, 26, Puff.SMALL, 16f);
        addCloud(tiles, 162, 29, Puff.MEDIUM, 18f);
        addCloud(tiles, 169, 27, Puff.SMALL, 16f);

        // the end-level box used to sit on the finish shelf. The level no
        // longer ends there -- it ends when Glod does -- so it is spawned in
        // the arena once he is beaten instead.
        return tiles;
    }

    /*
     * Checkpoints, the same way the rest of the game does them: a Wandering
     * Monk you walk into lights his lantern and becomes the respawn point.
     *
     * There are only four pieces of solid footing in the whole run, so the
     * monks go on three of them -- the two rest shelves and the one at the end
     * of the parkour, which is the last safe ground before the arena seals.
     *
     * The lift is 96 rather than Level1's 58 because a cloud shelf's surface
     * is nine pixels down inside its tile, not at the bottom of it. Reusing
     * the ground-level number stands the monk shin-deep in the cloud.
     */
    @Override
    public ArrayList<NPC> loadNPCs() {
        ArrayList<NPC> npcs = new ArrayList<>();

        npcs.add(new WanderingMonk(onShelf(61, 24),
            "Rest a moment, young knight. \nThe clouds below will not \nhold you -- they throw you. \nAim, do not leap."));

        npcs.add(new WanderingMonk(onShelf(123, 30),
            "You are halfway now. \nThe sky climbs steeper ahead, \nand the gaps grow wide. \nTrust the big clouds."));

        npcs.add(new WanderingMonk(onShelf(177, 26),
            "Go no further unprepared. \nBeyond this shelf the sky \ncloses behind you, and Glod \nis waiting with his many eyes."));

        return npcs;
    }

    private Point onShelf(int column, int row) {
        MapTile tile = getMapTile(column, row);
        if (tile == null) {
            return new Point(column * TILE, row * TILE - MONK_LIFT);
        }
        return tile.getLocation().subtractY(MONK_LIFT);
    }

    private void addCloud(ArrayList<EnhancedMapTile> tiles, int col, int row,
                          Puff puff, float bounceForce) {
        MapTile anchor = getMapTile(col, row);
        if (anchor == null) {
            return;
        }
        BouncyPlatform cloud = new BouncyPlatform(
                ImageLoader.load(puff.sheet),
                anchor.getLocation(),
                TILE_SCALE,
                puff.bounds());
        // Each cloud gets its own force instead of the 23f default, which throws
        // the player about 11 tiles and overshoots everything here. 16-20 keeps
        // the bounce big enough to feel weightless and small enough to aim.
        cloud.setBounceForce(bounceForce);
        tiles.add(cloud);
    }

    // ---- growing the arena ----------------------------------------------

    private void extendIntoArena() {
        int oldWidth = width;
        int newWidth = oldWidth + ARENA_EXTRA_COLUMNS;
        if (oldWidth >= newWidth) {
            return;
        }
        int tileWidth = tileset.getScaledSpriteWidth();
        int tileHeight = tileset.getScaledSpriteHeight();
        MapTile[] grown = new MapTile[newWidth * height];

        for (int row = 0; row < height; row++) {
            System.arraycopy(mapTiles, row * oldWidth, grown, row * newWidth, oldWidth);
            for (int column = oldWidth; column < newWidth; column++) {
                MapTile sky = tileset.getTile(0).build(column * tileWidth, row * tileHeight);
                sky.setMap(this);
                grown[column + row * newWidth] = sky;
            }
        }

        width = newWidth;
        mapTiles = grown;
        endBoundX = getWidthPixels();
    }

    /*
     * The clouds that are there before the fight starts: a couple of stepping
     * stones from the end of the authored run, and a bank along the bottom of
     * the arena wide enough that a missed bounce costs you height rather than
     * your life.
     */
    private void buildApproachAndFloor() {
        summonCloud(181, 28, Puff.MEDIUM, 18f, false);
        summonCloud(186, 30, Puff.MEDIUM, 18f, false);

        // unbroken from gate to gate: a Large cloud covers a little under five
        // columns, and any gap between them is a hole the player falls through
        // and escapes the arena by
        for (int column = LEFT_GATE_COLUMN; column <= RIGHT_GATE_COLUMN; column += 4) {
            summonCloud(column, FLOOR_ROW, Puff.LARGE, 19f, false);
        }
        summonCloud(192, LOWER_TIER_ROW, Puff.MEDIUM, 18f, false);
        summonCloud(200, LOWER_TIER_ROW, Puff.MEDIUM, 18f, false);
        summonCloud(208, LOWER_TIER_ROW, Puff.MEDIUM, 18f, false);
    }

    private void summonCloud(int column, int row, Puff puff, float force, boolean materialise) {
        ArenaCloud cloud = new ArenaCloud(
            ImageLoader.load(puff.sheet),
            new Point(column * TILE, row * TILE),
            TILE_SCALE,
            puff.bounds(),
            materialise);
        cloud.setBounceForce(force);
        addEnhancedMapTile(cloud);
        arenaClouds.add(cloud);
    }

    // ---- the fight ------------------------------------------------------

    @Override
    public void update(Player player) {
        super.update(player);

        if (!fightStarted) {
            if (player.getBounds().getX1() > TRIGGER_COLUMN * TILE) {
                startFight();
            }
            return;
        }

        if (summonIndex < SUMMONED_CLOUDS.length) {
            if (summonTimer > 0) {
                summonTimer--;
            } else {
                int[] spec = SUMMONED_CLOUDS[summonIndex++];
                summonCloud(spec[0], spec[1], Puff.MEDIUM, spec[2], true);
                summonTimer = CLOUD_SPAWN_GAP;
            }
        }

        if (glod != null) {
            shake = glod.getShake();
            if (shake > 0.4f) {
                // the clouds rattle harder than the camera does, so the arena
                // itself is what reads as unsteady
                for (ArenaCloud cloud : arenaClouds) {
                    cloud.shake(shake * 1.35f);
                }
            }
            if (glod.isDead() && !fightFinished) {
                finishFight();
            }
        }
    }

    private void startFight() {
        fightStarted = true;
        // his theme, from the moment he appears over the arena, taking the
        // speaker from the level music until the fight is done
        MusicPlayer.playOverride(BOSS_THEME, 0.75f);

        BufferedImage pillar = buildGatePillar();

        // a fresh Rectangle per gate: a Frame keeps the instance it is handed
        // and positions it, so one shared object leaves both gates sharing a
        // single collision box and only the second one ever stops anybody
        leftGate = new ArenaGate(pillar,
            new Point(LEFT_GATE_COLUMN * TILE, GATE_TOP_ROW * TILE), TILE_SCALE,
            new Rectangle(0, 0, WALL_WIDTH, WALL_HEIGHT * WALL_REPEATS));
        rightGate = new ArenaGate(pillar,
            new Point(RIGHT_GATE_COLUMN * TILE, GATE_TOP_ROW * TILE), TILE_SCALE,
            new Rectangle(0, 0, WALL_WIDTH, WALL_HEIGHT * WALL_REPEATS));
        addEnhancedMapTile(leftGate);
        addEnhancedMapTile(rightGate);

        float arenaLeft = (LEFT_GATE_COLUMN + 1) * TILE;
        float arenaRight = RIGHT_GATE_COLUMN * TILE;
        float centreX = (arenaLeft + arenaRight) / 2f - GLOD_HALF_WIDTH;

        glod = new CloudGlod(
            new Point(centreX, GLOD_EYE_ROW * TILE - GLOD_EYE_OFFSET),
            arenaLeft, arenaRight, FLOOR_ROW * TILE);
        addEnemy(glod);
    }

    @Override
    public boolean stopsRunTimer() {
        return book != null && book.isClaimed();
    }

    private void finishFight() {
        fightFinished = true;
        MusicPlayer.endOverride();
        if (leftGate != null) {
            leftGate.open();
        }
        if (rightGate != null) {
            rightGate.open();
        }
        // What he was guarding, descending out of the space he occupied. It is
        // the level exit as well as the prize, so the fight ends on the reward
        // rather than on a gold box in the corner.
        int centreColumn = (LEFT_GATE_COLUMN + RIGHT_GATE_COLUMN) / 2;
        book = new BookOfKnowledge(
            new Point(centreColumn * TILE - 60, BOOK_REST_ROW * TILE));
        addEnhancedMapTile(book);
    }

    private BufferedImage buildGatePillar() {
        BufferedImage segment = ImageLoader.load("CloudWall.png");
        BufferedImage pillar = new BufferedImage(
            WALL_WIDTH, WALL_HEIGHT * WALL_REPEATS, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = pillar.createGraphics();
        for (int i = 0; i < WALL_REPEATS; i++) {
            graphics.drawImage(segment, 0, i * WALL_HEIGHT, null);
        }
        graphics.dispose();
        return pillar;
    }

    // ---- drawing --------------------------------------------------------

    /*
     * The shake is applied here and undone in drawOverPlayer, which brackets
     * the player's own draw call. That way the world and the knight rattle
     * together -- shaking the clouds but not the person standing on them looks
     * like a rendering fault -- while the HUD that PlayLevelScreen draws
     * afterwards stays perfectly still.
     */
    @Override
    public void draw(GraphicsHandler graphicsHandler) {
        shakeApplied = false;

        // The sky is painted before the shake is applied and never moves. Map
        // draws it at exactly screen size, so shaking it as well slides it off
        // its own edges and leaves black bars around the picture.
        if (background != null) {
            graphicsHandler.drawImage(background, 0, 0,
                ScreenManager.getScreenWidth(), ScreenManager.getScreenHeight());
        }

        if (shake > 0.4f) {
            Graphics2D graphics = graphicsHandler.getGraphics();
            float amount = Math.min(shake, 16f);
            graphics.translate(
                Math.round((random.nextFloat() - 0.5f) * 2f * amount),
                Math.round((random.nextFloat() - 0.5f) * 2f * amount));
            shakeApplied = true;
        }

        camera.draw(graphicsHandler);
        // after the clouds so no platform cuts across his face, but before
        // PlayLevelScreen draws the knight, so the player is never lost behind
        // three hundred pixels of boss
        if (glod != null) {
            glod.drawWorld(graphicsHandler);
        }
    }

    @Override
    public void drawOverPlayer(GraphicsHandler graphicsHandler) {
        if (shakeApplied) {
            Graphics2D graphics = graphicsHandler.getGraphics();
            AffineTransform transform = graphics.getTransform();
            transform.setToIdentity();
            graphics.setTransform(transform);
            shakeApplied = false;
        }
        if (glod != null) {
            glod.drawHealthBar(graphicsHandler);
        }
        if (book != null) {
            book.drawBanner(graphicsHandler);
        }
    }
}
