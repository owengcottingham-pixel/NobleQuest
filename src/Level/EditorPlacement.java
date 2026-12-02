package Level;

import Enemies.DinosaurEnemy;
import Enemies.Goblin;
import Enemies.HobGoblin;
import Enemies.KelpEel;
import Enemies.MushrumEnemy;
import Enemies.RollingBoulder;
import Enemies.StoneEnemy;
import Enemies.VerticalStoneEnemy;
import EnhancedMapTiles.BouncyPlatform;
import EnhancedMapTiles.DisappearingPlatform;
import EnhancedMapTiles.HorizontalMovingBouncyPlatform;
import EnhancedMapTiles.HorizontalMovingPlatform;
import EnhancedMapTiles.LavaBossPlatform;
import EnhancedMapTiles.StationaryPlatform;
import EnhancedMapTiles.SuperBouncyPlatform;
import EnhancedMapTiles.SunkenLog;
import EnhancedMapTiles.VerticalMovingPlatform;
import Engine.ImageLoader;
import GameObject.Rectangle;
import Utils.Direction;
import Utils.Point;

import java.awt.image.BufferedImage;

// An editor-placed entity and its original placement, independent of runtime movement.
public final class EditorPlacement {
    public enum Path { NONE, HORIZONTAL, VERTICAL, EEL }

    public enum Kind {
        GREEN_PLATFORM("Green platform", false, Path.NONE),
        WOOD_PLATFORM("Wood platform", false, Path.NONE),
        VINE_PLATFORM("Vine platform", false, Path.NONE),
        BOUNCY_PLATFORM("Bouncy platform", false, Path.NONE),
        SUPER_BOUNCY_PLATFORM("Super bouncy platform", false, Path.NONE),
        CLOUD_SMALL("Small bouncy cloud", false, Path.NONE),
        CLOUD_MEDIUM("Medium bouncy cloud", false, Path.NONE),
        CLOUD_LARGE("Large bouncy cloud", false, Path.NONE),
        ROCK_PLATFORM("Lava boss rock platform", false, Path.NONE),
        FLOATING_LOG("Floating log", false, Path.NONE),
        CRUMBLING_VINE("Disappearing vine platform", false, Path.NONE),
        MOVING_GREEN_HORIZONTAL("Moving green platform (horizontal)", false, Path.HORIZONTAL),
        MOVING_WOOD_HORIZONTAL("Moving wood platform (horizontal)", false, Path.HORIZONTAL),
        MOVING_VINE_HORIZONTAL("Moving vine platform (horizontal)", false, Path.HORIZONTAL),
        MOVING_GREEN_VERTICAL("Moving green platform (vertical)", false, Path.VERTICAL),
        MOVING_WOOD_VERTICAL("Moving wood platform (vertical)", false, Path.VERTICAL),
        MOVING_VINE_VERTICAL("Moving vine platform (vertical)", false, Path.VERTICAL),
        MOVING_BOUNCY("Moving bouncy platform", false, Path.HORIZONTAL),
        GOBLIN("Goblin", true, Path.NONE),
        HOBGOBLIN("Hobgoblin", true, Path.NONE),
        STONE_ENEMY("Stone enemy", true, Path.NONE),
        VERTICAL_STONE_ENEMY("Vertical stone enemy", true, Path.VERTICAL),
        MUSHROOM("Mushroom enemy", true, Path.HORIZONTAL),
        DINOSAUR("Dinosaur", true, Path.HORIZONTAL),
        KELP_EEL("Kelp eel", true, Path.EEL),
        BOULDER("Rolling boulder", true, Path.NONE);

        public final String label;
        public final boolean enemy;
        public final Path path;

        Kind(String label, boolean enemy, Path path) {
            this.label = label;
            this.enemy = enemy;
            this.path = path;
        }
    }

    public final Kind kind;
    public final int x, y, endX, endY;
    private final MapEntity entity;

    public EditorPlacement(Kind kind, int x, int y, int endX, int endY, Map map) {
        if (x < 0 || y < 0 || endX < 0 || endY < 0) {
            throw new IllegalArgumentException("Placement coordinates cannot be negative");
        }
        if ((kind.path == Path.HORIZONTAL || kind.path == Path.EEL) && x == endX
            || kind.path == Path.VERTICAL && y == endY) {
            throw new IllegalArgumentException("The endpoint must be on a different "
                + (kind.path == Path.VERTICAL ? "row" : "column"));
        }
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.endX = endX;
        this.endY = endY;
        this.entity = createEntity(map);
        this.entity.setMap(map);
    }

    public MapEntity getEntity() {
        return entity;
    }

    public String editorLine() {
        return "EDITOR_ENTITY " + kind.name() + " " + x + " " + y + " " + endX + " " + endY;
    }

    public static EditorPlacement fromLine(String[] fields, Map map) {
        if (fields.length != 6) {
            throw new IllegalArgumentException("Expected EDITOR_ENTITY type x y endX endY");
        }
        return new EditorPlacement(Kind.valueOf(fields[1]), Integer.parseInt(fields[2]),
            Integer.parseInt(fields[3]), Integer.parseInt(fields[4]), Integer.parseInt(fields[5]), map);
    }

    private MapEntity createEntity(Map map) {
        int tw = map.getTileset().getScaledSpriteWidth();
        int th = map.getTileset().getScaledSpriteHeight();
        Point start = new Point(x * tw, y * th);
        Point end = new Point(endX * tw, endY * th);
        Rectangle bounds = new Rectangle(0, 6, 16, 4);
        Direction horizontal = endX < x ? Direction.LEFT : Direction.RIGHT;

        switch (kind) {
            case GREEN_PLATFORM:
            case WOOD_PLATFORM:
            case VINE_PLATFORM:
                return new StationaryPlatform(platformImage(), start, 3, bounds, 1);
            case BOUNCY_PLATFORM:
                return new BouncyPlatform(ImageLoader.load("BouncyPlatform.png"), start, 3, bounds);
            case SUPER_BOUNCY_PLATFORM:
                return new SuperBouncyPlatform(ImageLoader.load("SuperBouncyPlatform.png"), start, 3, bounds);
            case CLOUD_SMALL:
            case CLOUD_MEDIUM:
            case CLOUD_LARGE:
                return cloud(start);
            case ROCK_PLATFORM:
                return new LavaBossPlatform(start);
            case FLOATING_LOG: {
                SunkenLog log = new SunkenLog(start, 8);
                log.release();
                return log;
            }
            case CRUMBLING_VINE:
                return new DisappearingPlatform(ImageLoader.load("VinePlatform.png"), start.x, start.y, 3, bounds, 1);
            case MOVING_GREEN_HORIZONTAL:
            case MOVING_WOOD_HORIZONTAL:
            case MOVING_VINE_HORIZONTAL:
                return new HorizontalMovingPlatform(platformImage(), start, new Point(end.x, start.y),
                    TileType.JUMP_THROUGH_PLATFORM, 3, bounds, horizontal);
            case MOVING_GREEN_VERTICAL:
            case MOVING_WOOD_VERTICAL:
            case MOVING_VINE_VERTICAL: {
                Point top = new Point(start.x, Math.min(start.y, end.y));
                Point bottom = new Point(start.x, Math.max(start.y, end.y));
                VerticalMovingPlatform platform = new VerticalMovingPlatform(platformImage(), top, bottom,
                    TileType.JUMP_THROUGH_PLATFORM, 3, bounds, start.y < end.y ? Direction.DOWN : Direction.UP);
                if (start.y > end.y) platform.setStartOffset((start.y - end.y) / 48f);
                return platform;
            }
            case MOVING_BOUNCY:
                return new HorizontalMovingBouncyPlatform(ImageLoader.load("BouncyPlatform.png"), start,
                    new Point(end.x, start.y), 3, bounds, horizontal, 1);
            case GOBLIN:
                return new Goblin(start, Direction.LEFT);
            case HOBGOBLIN:
                return new HobGoblin(start, Direction.LEFT);
            case STONE_ENEMY:
                return new StoneEnemy(start, Direction.LEFT);
            case VERTICAL_STONE_ENEMY:
                return new VerticalStoneEnemy(start, Direction.LEFT, Math.min(start.y, end.y), Math.max(start.y, end.y));
            case MUSHROOM:
                return new MushrumEnemy(start, new Point(end.x, start.y), horizontal);
            case DINOSAUR: {
                DinosaurEnemy dinosaur = new DinosaurEnemy(new Point(Math.min(start.x, end.x), start.y),
                    new Point(Math.max(start.x, end.x) + tw, start.y), horizontal);
                dinosaur.setLocation(start.x, start.y);
                return dinosaur;
            }
            case KELP_EEL:
                return new KelpEel(start, horizontal, Math.abs(end.x - start.x),
                    Math.min(start.y, end.y), Math.max(start.y, end.y));
            case BOULDER:
                return new RollingBoulder(start);
            default:
                throw new IllegalStateException("Unsupported placement: " + kind);
        }
    }

    private BufferedImage platformImage() {
        switch (kind) {
            case WOOD_PLATFORM:
            case MOVING_WOOD_HORIZONTAL:
            case MOVING_WOOD_VERTICAL:
                return ImageLoader.load("WoodPlatform.png");
            case VINE_PLATFORM:
            case MOVING_VINE_HORIZONTAL:
            case MOVING_VINE_VERTICAL:
                return ImageLoader.load("VinePlatform.png");
            default:
                return ImageLoader.load("GreenPlatform.png");
        }
    }

    private BouncyPlatform cloud(Point start) {
        String image;
        Rectangle cloudBounds;
        if (kind == Kind.CLOUD_SMALL) {
            image = "CloudBouncySmall.png";
            cloudBounds = new Rectangle(1, 3, 31, 4);
        } else if (kind == Kind.CLOUD_MEDIUM) {
            image = "CloudBouncyMedium.png";
            cloudBounds = new Rectangle(2, 3, 45, 4);
        } else {
            image = "CloudBouncyLarge.png";
            cloudBounds = new Rectangle(3, 3, 76, 4);
        }
        BouncyPlatform platform = new BouncyPlatform(ImageLoader.load(image), start, 3, cloudBounds);
        platform.setBounceForce(17f);
        return platform;
    }
}
