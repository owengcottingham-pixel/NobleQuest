package Enemies;

import Builders.FrameBuilder;
import Engine.GraphicsHandler;
import Engine.ImageLoader;
import Engine.ScreenManager;
import GameObject.Rectangle;
import GameObject.SpriteSheet;
import Level.Enemy;
import Level.Player;
import Utils.Point;

import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Random;

/*
 * Cloud Glod -- the boss at the end of the cloud level.
 *
 * He flies, and the knight does not, so the whole fight is built on the one
 * thing this level already has: the bouncy clouds are the only way to put a
 * sword in his eye. A clean bounce off an arena cloud tops out exactly at the
 * height he hovers at, and nothing else in the arena reaches him. The crossbow
 * works from the floor for people who would rather not jump.
 *
 * Sword, crossbow bolt and dash all hurt him, and all of them count anywhere on
 * his body rather than on the eye alone. Gating damage to the eye read as the
 * weapon being broken: a bolt that visibly struck the gold ring simply did
 * nothing, with no way for the player to tell why.
 *
 * He is deliberately not very hard. Every attack is announced a long time
 * before it lands, nothing he does takes the clouds away from the player, and
 * touching him only hurts while he is actually mid-attack -- a boss that
 * punishes you for standing near it teaches you to stand far away, which is
 * the opposite of what a sword fight wants. The player has five hearts and a
 * second and a half of mercy after each one. The intent is that the fight
 * looks alarming and reads as dangerous while being quite survivable.
 */
public class CloudGlod extends Enemy {

    // ---- sheet ----------------------------------------------------------
    private static final int CELL_W = 120;
    private static final int CELL_H = 96;
    private static final float SCALE = 3f;
    private static final SpriteSheet SHEET =
        new SpriteSheet(ImageLoader.load("CloudGlod.png"), CELL_W, CELL_H);
    // the halo, lifted straight off the sheet so the thrown one matches the
    // one on his head
    private static final BufferedImage HALO_IMAGE =
        SHEET.getSubImage(0, 0).getSubimage(44, 7, 33, 13);

    // where the parts sit inside a cell, unscaled
    private static final int EYE_X = 46, EYE_Y = 43, EYE_W = 28, EYE_H = 18;
    private static final int RING_OUTER = 22;
    private static final int BODY_X = 37, BODY_Y = 29, BODY_W = 46, BODY_H = 46;

    // ---- tuning ---------------------------------------------------------
    private static final int MAX_HEALTH = 20;
    // Three quarters of a second between hits. This is the pacing dial: the
    // sword connects at the top of nearly every bounce, so without it the
    // whole fight is over in eight seconds of standing underneath him mashing
    // attack. Raising his health alone does not help, it just makes the same
    // eight seconds longer.
    private static final int HIT_COOLDOWN = 45;
    private static final int ENTRANCE_FRAMES = 150;
    private static final int ROAR_FRAMES = 100;
    private static final int DEATH_FRAMES = 170;
    private static final float DRIFT_SPEED = 2.4f;
    private static final int RETREAT_FRAMES = 75;
    private static final float SWORD_REACH = 34f;

    private static final int[] IDLE_GAP = { 112, 96, 80 };    // between attacks
    private static final int[] BEAM_WINDUP = { 82, 70, 58 };  // telegraph length
    private static final int BEAM_FIRE_FRAMES = 42;
    private static final int VOLLEY_WINDUP = 48;
    private static final int STORM_WINDUP = 62;
    private static final float HALO_SPEED = 6.2f;
    private static final float BEAM_HALF_WIDTH = 30f;
    private static final int KNOCKBACK_FRAMES = 16;
    private static final float KNOCKBACK_SPEED = 9.5f;
    private static final int FLASH_FRAMES = 60;

    private enum Phase { ENTERING, ONE, TWO, THREE, DYING, DEAD }

    private enum Move {
        IDLE, ROAR,
        BEAM_WINDUP_STATE, BEAM_FIRING,
        VOLLEY_WINDUP_STATE,
        HALO_AWAY,
        STORM_WINDUP_STATE, STORM_FIRING
    }

    private static final Random RNG = new Random();

    private final float arenaLeft;
    private final float arenaRight;
    private final float arenaFloorY;
    private final float hoverY;

    private Phase phase = Phase.ENTERING;
    private Move move = Move.IDLE;
    private int moveTimer;
    private int stateTimer;
    private int health = MAX_HEALTH;
    private int hitCooldown;
    private int flashTimer;
    private int attackIndex;

    private float driftTargetX;
    private int retreatTimer;
    private float bobPhase;
    private float shake;
    private float entranceStartY;

    private int knockbackTimer;
    private float knockbackDirection;

    private float beamX;
    private boolean haloThrown;
    private int haloTimer;
    private float haloX, haloY, haloVX;
    private float haloSpin;

    private final ArrayList<float[]> feathers = new ArrayList<>();   // x,y,vx,vy,age,sway
    private final ArrayList<float[]> bolts = new ArrayList<>();      // x,y,vx,vy,age

    public CloudGlod(Point location, float arenaLeft, float arenaRight, float arenaFloorY) {
        super(location.x, location.y,
              new FrameBuilder(SHEET.getSubImage(0, 0))
                  .withScale(SCALE)
                  .withBounds(new Rectangle(BODY_X, BODY_Y, BODY_W, BODY_H))
                  .build());
        this.arenaLeft = arenaLeft;
        this.arenaRight = arenaRight;
        this.arenaFloorY = arenaFloorY;
        this.hoverY = location.y;
        this.entranceStartY = location.y - 760f;
        this.driftTargetX = location.x;
        setY(entranceStartY);
        // the arena is wider than the camera's update range; a boss that stops
        // updating when the player runs to a corner is not a boss
        setIsUpdateOffScreen(true);
    }

    // ---- what the level asks about --------------------------------------

    public boolean isDead() {
        return phase == Phase.DEAD;
    }

    public boolean isFightOver() {
        return phase == Phase.DYING || phase == Phase.DEAD;
    }

    public float getShake() {
        return shake;
    }

    public int getHealth() {
        return health;
    }

    // ---- update ---------------------------------------------------------

    @Override
    public void update(Player player) {
        if (phase == Phase.DEAD) {
            updateFeathers();
            return;
        }

        bobPhase += 0.045f;
        if (hitCooldown > 0) {
            hitCooldown--;
        }
        if (flashTimer > 0) {
            flashTimer--;
        }
        shake *= 0.90f;
        if (shake < 0.05f) {
            shake = 0f;
        }
        if (phase == Phase.THREE) {
            shake = Math.max(shake, 2.2f);          // he never quite settles
        }

        if (phase == Phase.ENTERING) {
            updateEntrance();
        } else if (phase == Phase.DYING) {
            updateDeath();
        } else {
            updateFight(player);
        }

        updateFeathers();
        updateBolts(player);
        updateHalo(player);

        if (isContactDangerous() && intersects(player)) {
            strike(player, ringCenterX());
        }
        applyKnockback(player);
        if (phase != Phase.ENTERING && phase != Phase.DYING) {
            checkPlayerAttacks(player);
        }
    }

    private void updateEntrance() {
        stateTimer++;
        float progress = Math.min(1f, stateTimer / (float) ENTRANCE_FRAMES);
        // slow at the top, quick through the middle, settling at the bottom
        float eased = progress < 0.5f
            ? 2f * progress * progress
            : 1f - (float) Math.pow(-2f * progress + 2f, 2) / 2f;
        setY(entranceStartY + (hoverY - entranceStartY) * eased);
        if (progress >= 1f) {
            phase = Phase.ONE;
            move = Move.IDLE;
            moveTimer = IDLE_GAP[0];
            stateTimer = 0;
            shake = 9f;
            shedFeathers(6);
        }
    }

    private void updateDeath() {
        stateTimer++;
        setY(getY() + Math.min(5.5f, stateTimer * 0.07f));
        setX(getX() + (float) Math.sin(stateTimer * 0.09f) * 1.6f);
        if (stateTimer % 7 == 0) {
            shedFeathers(2);
        }
        if (stateTimer % 24 == 0) {
            shake = Math.max(shake, 7f);
        }
        if (stateTimer >= DEATH_FRAMES) {
            phase = Phase.DEAD;
            shedFeathers(18);
        }
    }

    private void updateFight(Player player) {
        drift(player);

        if (moveTimer > 0) {
            moveTimer--;
        }

        switch (move) {
            case IDLE:
                if (moveTimer <= 0) {
                    beginNextAttack(player);
                }
                break;

            case ROAR:
                if (moveTimer % 6 == 0) {
                    shake = Math.max(shake, 13f);
                }
                if (moveTimer <= 0) {
                    toIdle();
                }
                break;

            case BEAM_WINDUP_STATE:
                // the beam keeps tracking for the first half of the windup and
                // then locks, so the tell is honest: once it stops sliding,
                // that is where it is going to land
                if (moveTimer > beamWindup() / 2) {
                    beamX = approach(beamX, playerCenterX(player), 4.5f);
                }
                if (moveTimer <= 0) {
                    move = Move.BEAM_FIRING;
                    moveTimer = BEAM_FIRE_FRAMES;
                    shake = Math.max(shake, 6f);
                }
                break;

            case BEAM_FIRING:
                damageInBeam(player);
                if (moveTimer <= 0) {
                    toIdle();
                }
                break;

            case VOLLEY_WINDUP_STATE:
                if (moveTimer <= 0) {
                    throwFeatherVolley();
                    toIdle();
                }
                break;

            case STORM_WINDUP_STATE:
                if (moveTimer <= 0) {
                    fireEyeStorm();
                    move = Move.STORM_FIRING;
                    moveTimer = 40;
                    shake = Math.max(shake, 8f);
                }
                break;

            case STORM_FIRING:
                if (moveTimer <= 0) {
                    toIdle();
                }
                break;

            case HALO_AWAY:
                if (!haloThrown) {
                    toIdle();
                }
                break;
        }
    }

    private void toIdle() {
        move = Move.IDLE;
        moveTimer = IDLE_GAP[phaseIndex()];
    }

    private void beginNextAttack(Player player) {
        Move[] rotation = attackRotation();
        Move next = rotation[attackIndex % rotation.length];
        attackIndex++;

        switch (next) {
            case BEAM_WINDUP_STATE:
                beamX = playerCenterX(player);
                move = Move.BEAM_WINDUP_STATE;
                moveTimer = beamWindup();
                break;
            case VOLLEY_WINDUP_STATE:
                move = Move.VOLLEY_WINDUP_STATE;
                moveTimer = VOLLEY_WINDUP;
                break;
            case STORM_WINDUP_STATE:
                move = Move.STORM_WINDUP_STATE;
                moveTimer = STORM_WINDUP;
                break;
            case HALO_AWAY:
                throwHalo(player);
                move = Move.HALO_AWAY;
                moveTimer = 600;
                break;
            default:
                toIdle();
                break;
        }
    }

    private Move[] attackRotation() {
        switch (phase) {
            case TWO:
                return new Move[] {
                    Move.BEAM_WINDUP_STATE, Move.VOLLEY_WINDUP_STATE, Move.HALO_AWAY
                };
            case THREE:
                return new Move[] {
                    Move.BEAM_WINDUP_STATE, Move.STORM_WINDUP_STATE,
                    Move.VOLLEY_WINDUP_STATE, Move.HALO_AWAY
                };
            default:
                return new Move[] {
                    Move.BEAM_WINDUP_STATE, Move.VOLLEY_WINDUP_STATE
                };
        }
    }

    private void drift(Player player) {
        if (retreatTimer > 0) {
            // just been hit: hold the far corner he picked and make the player
            // come to him. Without this he hovers obligingly over whoever is
            // hitting him and the fight becomes a stationary punching bag
            // whose length is decided entirely by the hit cooldown.
            retreatTimer--;
        } else if (Math.abs(driftTargetX - playerCenterX(player)) > 150f) {
            // otherwise he hangs over the player, but lazily, so there is
            // always a way to get out from under him
            driftTargetX = playerCenterX(player) - CELL_W * SCALE / 2f;
        }
        float minX = arenaLeft;
        float maxX = arenaRight - CELL_W * SCALE;
        float target = Math.max(minX, Math.min(maxX, driftTargetX));
        setX(approach(getX(), target, DRIFT_SPEED));
        setY(hoverY + (float) Math.sin(bobPhase) * 11f);
    }

    // ---- attacks --------------------------------------------------------

    private void damageInBeam(Player player) {
        float left = beamX - BEAM_HALF_WIDTH;
        float right = beamX + BEAM_HALF_WIDTH;
        float top = eyeCenterY();
        if (overlaps(player, left, top, right - left, arenaFloorY - top)) {
            strike(player, beamX);
        }
    }

    private void throwFeatherVolley() {
        float originX = eyeCenterX();
        float originY = eyeCenterY();
        int count = phase == Phase.THREE ? 7 : 5;
        for (int i = 0; i < count; i++) {
            float spread = (i - (count - 1) / 2f) * 1.25f;
            feathers.add(new float[] {
                originX, originY, spread, 2.2f + RNG.nextFloat() * 0.5f,
                0f, RNG.nextFloat() * 6.28f, 1f
            });
        }
    }

    private void fireEyeStorm() {
        // one bolt per eye on the ring, starting at the ring itself rather
        // than at his centre -- fired from the middle they spend their first
        // half second travelling through his own body, which reads as jewelry
        // rather than as something about to hit you
        float originX = ringCenterX();
        float originY = eyeCenterY();
        float radius = RING_OUTER * SCALE;
        int count = 14;
        for (int i = 0; i < count; i++) {
            double angle = Math.toRadians(i * (360.0 / count) - 90.0);
            float dx = (float) Math.cos(angle);
            float dy = (float) Math.sin(angle);
            bolts.add(new float[] {
                originX + dx * radius, originY + dy * radius,
                dx * 4.2f, dy * 4.2f,
                0f
            });
        }
    }

    private void throwHalo(Player player) {
        haloThrown = true;
        haloX = ringCenterX();
        haloY = getY() + 13 * SCALE;
        haloVX = playerCenterX(player) < ringCenterX() ? -HALO_SPEED : HALO_SPEED;
        haloSpin = 0f;
        haloTimer = 0;
    }

    private void updateHalo(Player player) {
        if (!haloThrown) {
            return;
        }
        haloX += haloVX;
        haloSpin += 0.26f;
        if (haloX < arenaLeft + 40f && haloVX < 0) {
            haloVX = -haloVX;
        } else if (haloX > arenaRight - 40f && haloVX > 0) {
            haloVX = -haloVX;
        }
        if (overlaps(player, haloX - 50f, haloY - 18f, 100f, 36f)) {
            strike(player, haloX);
        }
        // It comes home once it is back level with him -- but he is drifting
        // while it flies, so that can take a long time to line up, and a halo
        // still in the air is an attack still running. The timer is the
        // backstop: without it he can spend ten seconds doing nothing else
        // while it rattles between the walls.
        haloTimer++;
        if ((Math.abs(haloX - ringCenterX()) < 40f && haloTimer > 30) || haloTimer > 200) {
            haloThrown = false;
        }
    }

    private void updateFeathers() {
        for (int i = feathers.size() - 1; i >= 0; i--) {
            float[] f = feathers.get(i);
            f[5] += 0.11f;
            f[0] += f[2] + (float) Math.sin(f[5]) * 1.4f;
            f[1] += f[3];
            f[4]++;
            if (f[1] > arenaFloorY || f[4] > 420f) {
                feathers.remove(i);
            }
        }
    }

    private void updateBolts(Player player) {
        for (int i = bolts.size() - 1; i >= 0; i--) {
            float[] b = bolts.get(i);
            b[0] += b[2];
            b[1] += b[3];
            b[4]++;
            if (overlaps(player, b[0] - 11f, b[1] - 11f, 22f, 22f)) {
                strike(player, b[0]);
                bolts.remove(i);
                continue;
            }
            if (b[4] > 150f || b[1] > arenaFloorY) {
                bolts.remove(i);
            }
        }
    }

    /** Harmless feathers for the shedding, which is pure decoration. */
    private void shedFeathers(int count) {
        for (int i = 0; i < count; i++) {
            feathers.add(new float[] {
                getX() + 20f + RNG.nextFloat() * (CELL_W * SCALE - 40f),
                getY() + 40f + RNG.nextFloat() * (CELL_H * SCALE - 80f),
                (RNG.nextFloat() - 0.5f) * 1.6f,
                1.1f + RNG.nextFloat() * 0.8f,
                0f, RNG.nextFloat() * 6.28f, 0f
            });
        }
    }

    // ---- taking damage --------------------------------------------------

    @Override
    public void touchedPlayer(Player player) {
        // deliberately NOT the inherited behaviour, which kills the player
        // outright on contact with any enemy
        if (isContactDangerous()) {
            strike(player, ringCenterX());
        }
    }

    @Override
    public boolean hitByBolt(Player player) {
        return takeHit();
    }

    @Override
    public boolean hitByBoltAt(Player player, float x, float y) {
        // CrossbowBolt only calls this once the bolt is inside his bounds, so
        // reaching here already means it struck him
        return takeHit();
    }

    /*
     * The sword and the dash. The sword gets a little reach past his body
     * because it is swung from outside it; the dash has to actually make
     * contact, which is the point of it being a commitment.
     */
    private void checkPlayerAttacks(Player player) {
        if (hitCooldown > 0) {
            return;
        }
        boolean swinging = player.isAttacking();
        boolean dashing = player.getPlayerState() == Player.PlayerState.DASHING;
        if (!swinging && !dashing) {
            return;
        }
        float reach = swinging ? SWORD_REACH : 0f;
        float left = getX() + BODY_X * SCALE - reach;
        float top = getY() + BODY_Y * SCALE - reach;
        float width = BODY_W * SCALE + reach * 2f;
        float height = BODY_H * SCALE + reach * 2f;
        if (overlaps(player, left, top, width, height)) {
            takeHit();
        }
    }

    private boolean takeHit() {
        if (phase == Phase.ENTERING || phase == Phase.DYING || phase == Phase.DEAD
                || hitCooldown > 0 || move == Move.ROAR) {
            return false;
        }
        health--;
        hitCooldown = HIT_COOLDOWN;
        flashTimer = 10;
        shedFeathers(2);
        retreat();

        if (health <= 0) {
            health = 0;
            phase = Phase.DYING;
            stateTimer = 0;
            shake = 16f;
            feathersFromDeath();
            return true;
        }
        Phase next = phaseForHealth();
        if (next != phase) {
            phase = next;
            move = Move.ROAR;
            moveTimer = ROAR_FRAMES;
            shake = 15f;
            haloThrown = false;
            bolts.clear();
            shedFeathers(10);
        }
        return true;
    }

    /** Flinch away to the far half of the arena. */
    private void retreat() {
        retreatTimer = RETREAT_FRAMES;
        float span = arenaRight - arenaLeft - CELL_W * SCALE;
        boolean leftHalf = ringCenterX() < (arenaLeft + arenaRight) / 2f;
        driftTargetX = leftHalf
            ? arenaLeft + span * 0.78f
            : arenaLeft + span * 0.22f;
    }

    private void feathersFromDeath() {
        shedFeathers(22);
        bolts.clear();
        haloThrown = false;
    }

    private Phase phaseForHealth() {
        if (health > 13) {
            return Phase.ONE;
        }
        if (health > 6) {
            return Phase.TWO;
        }
        return Phase.THREE;
    }

    // ---- drawing --------------------------------------------------------

    /*
     * Nothing here: the camera draws every enemy before it draws the enhanced
     * map tiles, so painting him at this point puts a bouncy cloud across his
     * face. The level calls drawWorld below, after the clouds and the player,
     * which is where a boss this size belongs anyway.
     */
    @Override
    public void draw(GraphicsHandler graphicsHandler) {
    }

    public void drawWorld(GraphicsHandler graphicsHandler) {
        float cameraX = getX() - getCalibratedXLocation();
        float cameraY = getY() - getCalibratedYLocation();

        if (phase == Phase.DEAD) {
            // gone. Only the feathers he shed are still coming down.
            drawFeathers(graphicsHandler, cameraX, cameraY);
            return;
        }

        if (move == Move.BEAM_WINDUP_STATE) {
            drawBeamTell(graphicsHandler, cameraX, cameraY);
        }
        if (move == Move.BEAM_FIRING) {
            drawBeam(graphicsHandler, cameraX, cameraY);
        }

        drawBody(graphicsHandler);

        if (haloThrown) {
            drawThrownHalo(graphicsHandler, cameraX, cameraY);
        }
        drawBolts(graphicsHandler, cameraX, cameraY);
        drawFeathers(graphicsHandler, cameraX, cameraY);
    }

    private void drawBody(GraphicsHandler graphicsHandler) {
        int row = phaseRow();
        int column = currentColumn();
        BufferedImage frame = SHEET.getSubImage(row, column);
        int drawX = Math.round(getCalibratedXLocation());
        int drawY = Math.round(getCalibratedYLocation());
        int width = Math.round(CELL_W * SCALE);
        int height = Math.round(CELL_H * SCALE);

        graphicsHandler.drawImage(frame, drawX, drawY, width, height);

        if (flashTimer > 0 && flashTimer % 4 < 2) {
            // a pale wash over the eye so a landed hit is unmistakable
            graphicsHandler.drawFilledRectangle(
                Math.round(eyeCenterX() - getX() + drawX - EYE_W * SCALE / 2f),
                Math.round(eyeCenterY() - getY() + drawY - EYE_H * SCALE / 2f),
                Math.round(EYE_W * SCALE), Math.round(EYE_H * SCALE),
                new Color(255, 255, 255, 120));
        }
    }

    private int currentColumn() {
        if (move == Move.BEAM_FIRING || move == Move.STORM_FIRING) {
            return 5;
        }
        if (move == Move.BEAM_WINDUP_STATE || move == Move.STORM_WINDUP_STATE
                || move == Move.VOLLEY_WINDUP_STATE || move == Move.ROAR) {
            return 4;
        }
        int speed = phase == Phase.THREE ? 7 : (phase == Phase.TWO ? 9 : 11);
        return (int) ((bobPhase * 60f / speed) % 4);
    }

    private int phaseRow() {
        switch (phase) {
            case TWO:
                return 1;
            case THREE:
            case DYING:
            case DEAD:
                return 2;
            default:
                return 0;
        }
    }

    private void drawBeamTell(GraphicsHandler graphicsHandler, float cameraX, float cameraY) {
        int screenX = Math.round(beamX - cameraX);
        int top = Math.round(eyeCenterY() - cameraY);
        int bottom = Math.round(arenaFloorY - cameraY);
        boolean locked = moveTimer <= beamWindup() / 2;
        Color colour = locked ? new Color(255, 228, 120, 150) : new Color(255, 255, 255, 70);
        graphicsHandler.drawFilledRectangle(screenX - 2, top, 4, bottom - top, colour);
        // a pool of light on the clouds where it is going to come down
        int pool = locked ? 44 : 30;
        graphicsHandler.drawFilledRectangle(
            screenX - pool / 2, bottom - 10, pool, 10,
            new Color(255, 228, 120, locked ? 170 : 90));
    }

    private void drawBeam(GraphicsHandler graphicsHandler, float cameraX, float cameraY) {
        int screenX = Math.round(beamX - cameraX);
        int top = Math.round(eyeCenterY() - cameraY);
        int bottom = Math.round(arenaFloorY - cameraY);
        int height = bottom - top;
        int flicker = (moveTimer / 2) % 3;
        graphicsHandler.drawFilledRectangle(
            screenX - Math.round(BEAM_HALF_WIDTH) - flicker, top,
            Math.round(BEAM_HALF_WIDTH * 2) + flicker * 2, height,
            new Color(beamColour().getRed(), beamColour().getGreen(), beamColour().getBlue(), 120));
        graphicsHandler.drawFilledRectangle(
            screenX - 16, top, 32, height, new Color(255, 255, 255, 210));
    }

    private Color beamColour() {
        switch (phase) {
            case TWO:
                return new Color(255, 152, 56);
            case THREE:
                return new Color(255, 70, 56);
            default:
                return new Color(63, 214, 200);
        }
    }

    private void drawThrownHalo(GraphicsHandler graphicsHandler, float cameraX, float cameraY) {
        int width = Math.max(8, Math.round(33 * SCALE * Math.abs((float) Math.cos(haloSpin))));
        int height = Math.round(13 * SCALE);
        graphicsHandler.drawImage(
            HALO_IMAGE,
            Math.round(haloX - cameraX) - width / 2,
            Math.round(haloY - cameraY) - height / 2,
            width, height);
    }

    private void drawBolts(GraphicsHandler graphicsHandler, float cameraX, float cameraY) {
        Color colour = beamColour();
        Color glow = new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), 190);
        for (float[] b : bolts) {
            int x = Math.round(b[0] - cameraX);
            int y = Math.round(b[1] - cameraY);
            // stacked bands make a diamond, which reads as a mote of light;
            // a plain square reads as a missing texture
            graphicsHandler.drawFilledRectangle(x - 4, y - 10, 8, 20, glow);
            graphicsHandler.drawFilledRectangle(x - 8, y - 6, 16, 12, glow);
            graphicsHandler.drawFilledRectangle(x - 10, y - 3, 20, 6, glow);
            graphicsHandler.drawFilledRectangle(x - 3, y - 5, 6, 10, Color.white);
            graphicsHandler.drawFilledRectangle(x - 5, y - 3, 10, 6, Color.white);
        }
    }

    private void drawFeathers(GraphicsHandler graphicsHandler, float cameraX, float cameraY) {
        for (float[] f : feathers) {
            int x = Math.round(f[0] - cameraX);
            int y = Math.round(f[1] - cameraY);
            boolean tilted = Math.sin(f[5]) > 0;
            int width = tilted ? 16 : 10;
            int height = tilted ? 7 : 11;
            graphicsHandler.drawFilledRectangle(x - width / 2, y - height / 2, width, height,
                new Color(236, 240, 248, 235));
            graphicsHandler.drawFilledRectangle(x - width / 4, y - height / 4,
                Math.max(2, width / 2), Math.max(2, height / 2),
                new Color(255, 255, 255, 255));
        }
    }

    /** The health bar. Drawn by the level after the shake is undone. */
    public void drawHealthBar(GraphicsHandler graphicsHandler) {
        if (phase == Phase.ENTERING || phase == Phase.DEAD) {
            return;
        }
        int barWidth = 420;
        int barHeight = 16;
        int barX = ScreenManager.getScreenWidth() / 2 - barWidth / 2;
        int barY = 74;
        int fillWidth = Math.round(barWidth * health / (float) MAX_HEALTH);

        graphicsHandler.drawFilledRectangle(
            barX - 4, barY - 4, barWidth + 8, barHeight + 8, new Color(18, 24, 44, 220));
        graphicsHandler.drawFilledRectangle(
            barX, barY, barWidth, barHeight, new Color(44, 54, 86));
        if (fillWidth > 0) {
            Color colour = beamColour();
            graphicsHandler.drawFilledRectangle(barX, barY, fillWidth, barHeight, colour);
            graphicsHandler.drawFilledRectangle(barX, barY, fillWidth, 4,
                new Color(255, 255, 255, 110));
        }
        for (int boundary = 1; boundary < 3; boundary++) {
            int boundaryX = barX + barWidth * boundary / 3;
            graphicsHandler.drawFilledRectangle(boundaryX - 1, barY - 3, 2, barHeight + 6, Color.white);
        }
        graphicsHandler.drawStringWithOutline(
            "CLOUD GLOD",
            barX, barY - 9,
            new Font("Arial", Font.BOLD, 19),
            new Color(255, 219, 110), Color.black, 3);
    }

    // ---- small helpers --------------------------------------------------

    /*
     * Everything Glod does to the player goes through here: a hit, a flash and
     * a shove away from whatever landed it. Routing it through one method is
     * what keeps the beam, the halo, the bolts and plain contact feeling like
     * the same creature hitting you.
     */
    private void strike(Player player, float sourceX) {
        if (player.isHurtInvincible()) {
            return;
        }
        player.damage(1);
        player.hurtFlash(FLASH_FRAMES);
        knockbackDirection = playerCenterX(player) < sourceX ? -1f : 1f;
        knockbackTimer = KNOCKBACK_FRAMES;
        player.bounce(7.5f);        // a little lift, so it throws rather than shoves
    }

    /*
     * Applied over a handful of frames and easing off, rather than as one
     * teleport. Moved through moveXHandleCollision so the shove still respects
     * the arena walls -- shoving the player straight through a closed gate
     * would be a cheap way out of the fight.
     */
    private void applyKnockback(Player player) {
        if (knockbackTimer <= 0) {
            return;
        }
        knockbackTimer--;
        float remaining = knockbackTimer / (float) KNOCKBACK_FRAMES;
        player.moveXHandleCollision(knockbackDirection * KNOCKBACK_SPEED * remaining);
    }

    private boolean isContactDangerous() {
        return move == Move.BEAM_FIRING || move == Move.STORM_FIRING || move == Move.ROAR;
    }

    private int phaseIndex() {
        switch (phase) {
            case TWO:
                return 1;
            case THREE:
                return 2;
            default:
                return 0;
        }
    }

    private int beamWindup() {
        return BEAM_WINDUP[phaseIndex()];
    }

    private float ringCenterX() {
        return getX() + CELL_W * SCALE / 2f;
    }

    private float eyeCenterX() {
        return getX() + (EYE_X + EYE_W / 2f) * SCALE;
    }

    private float eyeCenterY() {
        return getY() + (EYE_Y + EYE_H / 2f) * SCALE;
    }

    private boolean withinEye(float x, float y, float slack) {
        return Math.abs(x - eyeCenterX()) <= EYE_W * SCALE / 2f + slack
            && Math.abs(y - eyeCenterY()) <= EYE_H * SCALE / 2f + slack;
    }

    private float playerCenterX(Player player) {
        return player.getBounds().getX1() + player.getBounds().getWidth() / 2f;
    }

    private boolean overlaps(Player player, float x, float y, float width, float height) {
        GameObject.Rectangle bounds = player.getBounds();
        return bounds.getX1() < x + width
            && bounds.getX2() > x
            && bounds.getY1() < y + height
            && bounds.getY2() > y;
    }

    private static float approach(float current, float target, float step) {
        if (Math.abs(target - current) <= step) {
            return target;
        }
        return current + (target > current ? step : -step);
    }
}
