package EnhancedMapTiles;

import Engine.Config;
import Engine.GraphicsHandler;
import GameObject.IntersectableRectangle;
import GameObject.Rectangle;
import Level.Player;
import Level.TileType;
import Utils.AirGroundState;
import Utils.ImageUtils;
import Utils.Point;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

public class LavaBossPlatform extends StationaryPlatform {
    private static final float PLATFORM_SCALE = 0.1f;
    private static final int PLATFORM_SURFACE_HEIGHT = 16;
    private static final int[][] PLATFORM_IMAGE_BOUNDS = {
        {60, 705, 495, 450},
        {690, 705, 525, 525},
        {1320, 705, 540, 450}
    };
    private static final int PLATFORM_IMAGE_WIDTH =
        PLATFORM_IMAGE_BOUNDS[0][2] + PLATFORM_IMAGE_BOUNDS[1][2] + PLATFORM_IMAGE_BOUNDS[2][2];
    private static final BufferedImage PLATFORM_IMAGE = loadPlatformImage();

    private static final int STAND_FRAMES = 60;
    private static final int RESPAWN_FRAMES = 3 * 60;
    private static final int WARNING_FRAMES = 30;

    private int standingTimer = 0;
    private int goneTimer = 0;
    private boolean gone = false;

    private final boolean bossArena;

    public LavaBossPlatform(Point location) {
        this(location, false);
    }

    // bossArena marks the platforms of the boss fight itself, as opposed to the lava run
    public LavaBossPlatform(Point location, boolean bossArena) {
        super(
            PLATFORM_IMAGE,
            location,
            PLATFORM_SCALE,
            new Rectangle(0, 0, PLATFORM_IMAGE_WIDTH, PLATFORM_SURFACE_HEIGHT),
            1
        );
        this.bossArena = bossArena;
        setIsUpdateOffScreen(true);
    }

    public boolean isBossArena() {
        return bossArena;
    }

    private boolean goneForGood = false;

    // used by the boss's third stage, when the arena platforms are taken away
    public void vanishForGood() {
        goneForGood = true;
        gone = true;
        goneTimer = 0;
        standingTimer = 0;
        tileType = TileType.PASSABLE;
    }

    @Override
    public void update(Player player) {
        if (gone) {
            if (!goneForGood && ++goneTimer >= RESPAWN_FRAMES) {
                gone = false;
                goneTimer = 0;
                standingTimer = 0;
                tileType = TileType.JUMP_THROUGH_PLATFORM;
            }
            return;
        }

        boolean standing = touching(player)
            && Math.abs((player.getBounds().getY2() + 1) - getBounds().getY1()) <= 2
            && player.getAirGroundState() == AirGroundState.GROUND;
        standingTimer = standing ? standingTimer + 1 : 0;

        if (standingTimer >= STAND_FRAMES) {
            gone = true;
            goneTimer = 0;
            standingTimer = 0;
            tileType = TileType.PASSABLE;
            return;
        }
        super.update(player);
    }

    @Override
    public boolean intersects(IntersectableRectangle other) {
        return !gone && super.intersects(other);
    }

    @Override
    public boolean touching(IntersectableRectangle other) {
        return !gone && super.touching(other);
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {
        if (gone) {
            return;
        }
        int framesLeft = STAND_FRAMES - standingTimer;
        Graphics2D g = graphicsHandler.getGraphics();
        if (framesLeft >= WARNING_FRAMES || g == null) {
            super.draw(graphicsHandler);
            return;
        }
        // flicker and fade through the last second before it crumbles
        Composite oldComposite = g.getComposite();
        float alpha = Math.max(0.3f, framesLeft / (float) WARNING_FRAMES);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        int shake = standingTimer % 4 < 2 ? -1 : 1;
        graphicsHandler.drawImage(
            currentFrame.getImage(),
            Math.round(getCalibratedXLocation()) + shake,
            Math.round(getCalibratedYLocation()),
            getWidth(),
            getHeight(),
            currentFrame.getImageEffect()
        );
        g.setComposite(oldComposite);
    }

    public boolean containsVisiblePixel(float worldX, float worldY) {
        if (gone) {
            return false;
        }
        float localX = worldX - getX();
        float localY = worldY - getY();
        if (localX < 0 || localY < 0 || localX >= getWidth() || localY >= getHeight()) {
            return false;
        }

        int imageX = (int) (localX / getWidth() * PLATFORM_IMAGE.getWidth());
        int imageY = (int) (localY / getHeight() * PLATFORM_IMAGE.getHeight());
        return (PLATFORM_IMAGE.getRGB(imageX, imageY) >>> 24) != 0;
    }

    private static BufferedImage loadPlatformImage() {
        try {
            BufferedImage sourceImage = ImageIO.read(new File(Config.RESOURCES_PATH + "RockPlatforms.PNG"));
            if (sourceImage == null) {
                throw new IOException("The rock platforms image could not be decoded.");
            }
            BufferedImage platformImage = new BufferedImage(
                PLATFORM_IMAGE_WIDTH,
                PLATFORM_IMAGE_BOUNDS[1][3],
                BufferedImage.TYPE_INT_ARGB
            );
            Graphics2D graphics = platformImage.createGraphics();
            int x = 0;
            for (int index = 0; index < PLATFORM_IMAGE_BOUNDS.length; index++) {
                int[] bounds = PLATFORM_IMAGE_BOUNDS[index];
                BufferedImage piece = sourceImage.getSubimage(
                    bounds[0],
                    bounds[1],
                    bounds[2],
                    bounds[3]
                );
                graphics.drawImage(
                    ImageUtils.transformColorToTransparency(piece, Config.TRANSPARENT_COLOR),
                    x,
                    0,
                    null
                );
                x += bounds[2];
            }
            graphics.dispose();
            return platformImage;
        } catch (IOException e) {
            throw new RuntimeException("Unable to load the rock platforms image.", e);
        }
    }
}
