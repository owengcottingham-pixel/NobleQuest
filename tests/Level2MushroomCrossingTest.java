import Enemies.MushrumEnemy;
import Engine.KeyBinds;
import Engine.Keyboard;
import Engine.ScreenManager;
import Level.Enemy;
import Maps.Level2;
import Players.Knight;

import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.util.ArrayList;

public class Level2MushroomCrossingTest {
    private static ArrayList<MushrumEnemy> crossingMushrooms(Level2 map) {
        ArrayList<MushrumEnemy> mushrooms = new ArrayList<>();
        float floorY = map.getMapTile(62, 123).getY() + 8;
        for (Enemy enemy : map.getEnemies()) {
            if (enemy instanceof MushrumEnemy && enemy.getY() < floorY) {
                mushrooms.add((MushrumEnemy) enemy);
            }
        }
        if (mushrooms.size() != 4) {
            throw new AssertionError("Expected four mushrooms, got " + mushrooms.size());
        }
        return mushrooms;
    }

    public static void main(String[] args) {
        new ScreenManager().setScreenSize(1050, 794);
        KeyBinds.restoreDefaults();
        Level2 map = new Level2();
        ArrayList<MushrumEnemy> mushrooms = crossingMushrooms(map);
        Knight dummy = new Knight(0, 0);
        float floorY = map.getMapTile(62, 123).getY() + 8;

        for (int i = 0; i < mushrooms.size(); i++) {
            MushrumEnemy mushroom = mushrooms.get(i);
            float startX = map.getMapTile(62 + i * 5, 123).getX();
            float endX = map.getMapTile(66 + i * 5, 123).getX() - (i == 3 ? 4 : 0);
            float minX = mushroom.getX();
            float maxX = mushroom.getX();
            for (int tick = 0; tick < 800; tick++) {
                mushroom.update(dummy);
                minX = Math.min(minX, mushroom.getX());
                maxX = Math.max(maxX, mushroom.getX());
                if (Math.abs(mushroom.getBounds().getY2() - (floorY - 1)) > 0.01f) {
                    throw new AssertionError("Mushroom left its lowered patrol surface");
                }
            }
            if (minX < startX || maxX > endX || maxX - minX < endX - startX - 1) {
                throw new AssertionError("Mushroom did not patrol its four-tile route");
            }
        }

        map = new Level2();
        mushrooms = crossingMushrooms(map);
        MushrumEnemy first = mushrooms.get(3);
        Knight player = new Knight(first.getX() + 10, first.getBounds().getY1() - 90);
        player.setMap(map);
        Canvas input = new Canvas();
        int initialHealth = player.getHealth();
        int bounces = 0;
        int target = 3;
        boolean rising = false;
        for (int tick = 0; tick < 600 && player.getX() >= 61 * 48; tick++) {
            float goal = target >= 0
                ? mushrooms.get(target).getBounds().getX1() + mushrooms.get(target).getBounds().getWidth() / 2f
                : 2920;
            float playerCenter = player.getBounds().getX1() + player.getBounds().getWidth() / 2f;
            int direction = playerCenter > goal + 7 ? KeyEvent.VK_A
                : playerCenter < goal - 7 ? KeyEvent.VK_D : 0;
            for (int key : new int[] { KeyEvent.VK_A, KeyEvent.VK_D }) {
                boolean pressed = key == direction;
                KeyEvent event = new KeyEvent(input, pressed ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED,
                    0, 0, key, (char) key);
                if (pressed) {
                    Keyboard.getKeyListener().keyPressed(event);
                } else {
                    Keyboard.getKeyListener().keyReleased(event);
                }
            }
            player.update();
            map.update(player);
            boolean nowRising = player.getLastAmountMovedY() < 0;
            if (nowRising && !rising) {
                bounces++;
                target--;
            }
            rising = nowRising;
            if (player.getHealth() != initialHealth) {
                throw new AssertionError("Player took damage crossing the spikes");
            }
        }
        if (player.getX() >= 61 * 48 || bounces != 4) {
            throw new AssertionError("Player did not bounce across all four mushrooms");
        }
    }
}
