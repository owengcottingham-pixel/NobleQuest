package Players;

import Builders.FrameBuilder;
import Engine.Config;
import Engine.GraphicsHandler;
import Engine.ImageLoader;
import Engine.Mouse;
import Engine.KeyBinds;
import GameObject.Frame;
import GameObject.ImageEffect;
import GameObject.SpriteSheet;
import Level.LevelState;
import Level.Player;
import Level.Combat;
import Utils.Direction;


import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.ArrayList;

public class Knight extends Player {

    // The knight's own sheet has a blue crest on the helmet, right where a hat
    // goes. The bare sheet is the same art with the crest taken off, so wearing
    // a hat swaps to that one and taking it off swaps back.
    private static final String CRESTED_SHEET = "CAPEKnight.png";
    private static final String BARE_SHEET = "CAPEKnightBare.png";

    // static, so a hat survives dying and the level reloading -- a new Knight is
    // built every time the level restarts, and losing a bought hat to a goblin
    // would be a rough deal
    private static int equippedHat = HatSet.NONE;

    private String sheetInUse;

    private static String sheetFor(int hatIndex) {
        return hatIndex == HatSet.NONE ? CRESTED_SHEET : BARE_SHEET;
    }

    public Knight(float x, float y) {
        super(new SpriteSheet(ImageLoader.load(sheetFor(equippedHat)), 112, 84), x, y, "STAND_RIGHT");
        sheetInUse = sheetFor(equippedHat);
        gravity = .5f;
        terminalVelocityY = 6f;
        jumpHeight = 14.5f;
        jumpDegrade = .5f;
        walkSpeed = 3.5f;
        momentumYIncrease = .5f;
    }
    
    // WEAPONS: left click uses whichever one you're holding, Q swaps
    private boolean holdingBow = false;
    private boolean mouseWasDown = false;
    private boolean swordClick = false;

    // CROSSBOW
    private static final int FULL_CHARGE = 36;            // frames to fully charge
    private static final int RELEASE_TIME = 18;           // the shooting animation after you let go
    private static final float MIN_BOLT_SPEED = 9f;       // tap
    private static final float MAX_BOLT_SPEED = 16f;      // full charge
    private static final float MAX_BOLT_GRAVITY = 0.35f;  // a tap drops fast...
    private static final float MIN_BOLT_GRAVITY = 0.04f;  // ...a full charge flies almost straight
    private static final float NORMAL_WALK_SPEED = 3.5f;
    private static final float CHARGING_WALK_SPEED = 1.4f;
    private static final BufferedImage ARROW_ICON = ImageLoader.load("Arrow.png", new Color(0, 0, 0, 0));
    private int chargeTimer = 0;
    private int shootTimer = 0;
    private Direction aimSide = Direction.RIGHT;
    private final ArrayList<CrossbowBolt> bolts = new ArrayList<>();

    @Override
    public void update() {
        // a click is the frame the button goes down, so holding it doesn't keep swinging
        boolean mouseDown = Mouse.isLeftDown();
        boolean clicked = mouseDown && !mouseWasDown;
        mouseWasDown = mouseDown;
        swordClick = false;

        if (levelState == LevelState.RUNNING && !isFrozen()) {
            if (actionPressed(KeyBinds.Action.SWITCH_WEAPON)) {
                lockAction(KeyBinds.Action.SWITCH_WEAPON);
                holdingBow = !holdingBow;
                chargeTimer = 0;
                shootTimer = 0;
            }
            if (holdingBow) {
                updateBow(mouseDown);
            } else {
                swordClick = clicked;
            }
        } else {
            chargeTimer = 0;
        }

        // slow down while charging
        walkSpeed = chargeTimer > 0 ? CHARGING_WALK_SPEED : NORMAL_WALK_SPEED;

        super.update();

        for (int i = bolts.size() - 1; i >= 0; i--) {
            CrossbowBolt bolt = bolts.get(i);
            bolt.update(map, this);
            if (bolt.isDone()) {
                bolts.remove(i);
            }
        }
    }

    private void updateBow(boolean mouseDown) {
        if (shootTimer > 0) {
            shootTimer--;
        }
        if (playerState == Player.PlayerState.DASHING) {
            chargeTimer = 0;
            return;
        }
        if (mouseDown && shootTimer == 0) {
            // charge up
            chargeTimer = Math.min(chargeTimer + 1, FULL_CHARGE);
            aimSide = mouseMapX() < getBounds().getX1() + getBounds().getWidth() / 2f ? Direction.LEFT : Direction.RIGHT;
        } else if (!mouseDown && chargeTimer > 0) {
            // shoot
            fireBolt(chargeTimer / (float) FULL_CHARGE);
            chargeTimer = 0;
            shootTimer = RELEASE_TIME;
        }
    }

    private void fireBolt(float charge) {
        float tipX = getX() + (aimSide == Direction.RIGHT ? 86 : 26);
        float tipY = getY() + 41;
        float dx = mouseMapX() - tipX;
        float dy = mouseMapY() - tipY;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 1) {
            dx = aimSide == Direction.RIGHT ? 1 : -1;
            dy = 0;
            length = 1;
        }
        float speed = MIN_BOLT_SPEED + (MAX_BOLT_SPEED - MIN_BOLT_SPEED) * charge;
        float gravity = MAX_BOLT_GRAVITY - (MAX_BOLT_GRAVITY - MIN_BOLT_GRAVITY) * charge;
        bolts.add(new CrossbowBolt(tipX, tipY, dx / length * speed, dy / length * speed, Combat.bowDamage(charge), gravity));
    }

    @Override
    protected boolean swordPressed() {
        if (swordClick) {
            swordClick = false;            // one click = one swing
            return true;
        }
        return false;
    }

    @Override
    protected boolean canDash() {
        return chargeTimer == 0;           // no dashing while charging
    }

    public boolean isHoldingBow() {
        return holdingBow;
    }

    private float mouseMapX() {
        return Mouse.getX() + map.getCamera().getX();
    }

    private float mouseMapY() {
        return Mouse.getY() + map.getCamera().getY();
    }

    @Override
    protected void handlePlayerAnimation() {
        super.handlePlayerAnimation();
        if (chargeTimer > 0) {
            facingDirection = aimSide;             // face where you're aiming
            currentAnimationName = aimSide == Direction.RIGHT ? "CHARGE_RIGHT" : "CHARGE_LEFT";
        } else if (shootTimer > 0) {
            facingDirection = aimSide;
            currentAnimationName = aimSide == Direction.RIGHT ? "RELEASE_RIGHT" : "RELEASE_LEFT";
        }
    }

    @Override
    public void draw(GraphicsHandler graphicsHandler) {
        super.draw(graphicsHandler);
        drawWeaponHud(graphicsHandler);
        for (CrossbowBolt bolt : bolts) {
            bolt.draw(graphicsHandler, map);
        }
    }

    // a little icon over his head for what he's holding, plus the charge bar while charging
    private void drawWeaponHud(GraphicsHandler graphicsHandler) {
        int centerX = Math.round(getBounds().getX1() + getBounds().getWidth() / 2f - map.getCamera().getX());
        int top = Math.round(getBounds().getY1() - map.getCamera().getY()) - 14;

        if (holdingBow) {
            graphicsHandler.drawImage(ARROW_ICON, centerX - 10, top - 4, 20, 8);
        } else {
            graphicsHandler.drawFilledRectangleWithBorder(centerX - 12, top - 2, 6, 4, new Color(110, 70, 40), Color.BLACK, 1);
            graphicsHandler.drawFilledRectangleWithBorder(centerX - 6, top - 6, 3, 12, new Color(230, 190, 60), Color.BLACK, 1);
            graphicsHandler.drawFilledRectangleWithBorder(centerX - 3, top - 2, 15, 4, new Color(220, 225, 235), Color.BLACK, 1);
        }

        if (chargeTimer > 0) {
            boolean full = chargeTimer >= FULL_CHARGE;
            int width = 40;
            int filled = Math.round(width * chargeTimer / (float) FULL_CHARGE);
            graphicsHandler.drawFilledRectangle(centerX - width / 2 - 1, top - 15, width + 2, 7, Color.BLACK);
            graphicsHandler.drawFilledRectangle(centerX - width / 2, top - 14, filled, 5,
                    full ? new Color(255, 210, 70) : Color.WHITE);
        }
    }

    @Override
    public int getHat() {
        return equippedHat;
    }

    @Override
    public void setHat(int hatIndex) {
        equippedHat = hatIndex;
        String wanted = sheetFor(hatIndex);
        if (wanted.equals(sheetInUse)) {
            return;
        }
        // Keep the animation and the frame he is on. Resetting to frame 0 here
        // would snap him back to the start of his stride the instant he puts a
        // hat on, which reads as a stutter.
        String animation = currentAnimationName;
        int frame = currentFrameIndex;
        this.animations = loadAnimations(new SpriteSheet(ImageLoader.load(wanted), 112, 84));
        this.sheetInUse = wanted;
        this.currentAnimationName = animation;
        this.currentFrameIndex = frame;
        updateCurrentFrame();
    }

    @Override
    protected void drawCosmetics(GraphicsHandler graphicsHandler) {
        if (equippedHat == HatSet.NONE) {
            return;
        }
        int[] anchor = HatSet.anchor(currentAnimationName, currentFrameIndex);
        if (anchor == null) {
            return;                 // no upright head this frame (he is on the floor)
        }
        boolean facingLeft = currentAnimationName.endsWith("_LEFT");
        graphicsHandler.drawImage(
                HatSet.image(equippedHat),
                Math.round(getCalibratedXLocation()) + HatSet.drawX(anchor, facingLeft),
                Math.round(getCalibratedYLocation()) + HatSet.drawY(anchor),
                HatSet.CELL_W,
                HatSet.CELL_H,
                facingLeft ? ImageEffect.FLIP_HORIZONTAL : ImageEffect.NONE);
    }

    // Rebuilds every animation from a different sheet, then refreshes the frame
    // being shown so the change is visible immediately rather than on the next
    // animation switch.
    @Override
    public void setCostume(String imageFileName) {
        HashMap<String, Frame[]> previous = this.animations;
        try {
            this.animations = loadAnimations(new SpriteSheet(ImageLoader.load(imageFileName), 112, 84));
            this.currentFrameIndex = 0;
            updateCurrentFrame();
        } catch (Exception e) {
            // A sheet with a different grid (Knight.png is 3x6, this one needs
            // 7x8) would throw while slicing frames and take the game down mid
            // frame. Put the old costume back instead.
            this.animations = previous;
            this.currentFrameIndex = 0;
            updateCurrentFrame();
            System.out.println("Costume '" + imageFileName
                    + "' does not fit the knight's sheet layout - keeping the current one. " + e);
        }
    }

    @Override
    public HashMap<String, Frame[]>loadAnimations(SpriteSheet spriteSheet) {
        HashMap<String, Frame[]> animations = new HashMap<>();

        for (String side : new String[] { "RIGHT", "LEFT" }) {
            boolean left = side.equals("LEFT");

            // row, starting column, delay for each frame (0 = stay on that frame)
            animations.put("STAND_" + side,      animate(spriteSheet, 0, 0, new int[] { 10, 10, 10, 10 }, left));
            animations.put("WALK_" + side,       animate(spriteSheet, 1, 0, new int[] { 5, 5, 5, 5, 5, 5, 5 }, left));
            animations.put("JUMP_" + side,       animate(spriteSheet, 2, 0, new int[] { 3, 4, 0 }, left));
            animations.put("FALL_" + side,       animate(spriteSheet, 2, 3, new int[] { 6, 6, 0 }, left));
            animations.put("ATTACK_" + side,     animate(spriteSheet, 3, 0, new int[] { 2, 2, 2, 3, 3 }, left));
            animations.put("AIR_ATTACK_" + side, animate(spriteSheet, 4, 0, new int[] { 3, 3, 3, 3 }, left));
            animations.put("DASH_" + side,       animate(spriteSheet, 5, 0, new int[] { 3, 5, 0 }, left));
            animations.put("SHOOT_" + side,      animate(spriteSheet, 6, 0, new int[] { 8, 3, 5, 5, 5 }, left));
            animations.put("SWIM_STAND_" + side, animate(spriteSheet, 0, 0, new int[] { 10, 10, 10, 10 }, left));
            animations.put("CROUCH_" + side,     animate(spriteSheet, 0, 0, new int[] { 0 }, left));
            animations.put("CHARGE_" + side,     animate(spriteSheet, 6, 0, new int[] { 0 }, left));
            animations.put("RELEASE_" + side,    animate(spriteSheet, 6, 1, new int[] { 3, 5, 5, 5 }, left));
            animations.put("DEATH_" + side,      animate(spriteSheet, 7, 0, new int[] { 6, 6, 6, 6, 8, 0 }, left));
        }

        return animations;
    }
    // frames go left to right along one row of the sprite sheet
    private Frame[] animate(SpriteSheet sheet, int row, int startCol, int[] delays, boolean left) {
        Frame[] frames = new Frame[delays.length];
        for (int i = 0; i < delays.length; i++) {
            FrameBuilder builder = new FrameBuilder(sheet.getSprite(row, startCol + i), delays[i]).withScale(1);
            if (left) {
                builder = builder.withImageEffect(ImageEffect.FLIP_HORIZONTAL).withBounds(44, 10, 25, 70);
            } else {
                builder = builder.withBounds(43, 10, 25, 70);
            }
            frames[i] = builder.build();
        }
        return frames;
    }
}