import Engine.KeyBinds;
import Engine.ScreenManager;
import Level.MapTile;
import Level.TileType;
import Maps.Level2;
import Players.Knight;
import Tilesets.Level2Tileset;

public class Level2LavaTileTest {
    private static void assertTileHurtsPlayer(int tileIndex, TileType type, boolean bounces) {
        Level2 map = new Level2();
        int tileX = 120;
        int tileY = 120;
        MapTile lavaTile = map.getTileset().getTile(tileIndex).build(tileX * 48, tileY * 48);
        if (lavaTile.getTileType() != type) {
            throw new AssertionError("Tile " + tileIndex + " has the wrong hazard type");
        }
        map.setMapTile(tileX, tileY, lavaTile);

        Knight player = new Knight(0, 0);
        float boundsCenterX = (player.getBounds().getX1() + player.getBounds().getX2()) / 2f;
        player.setLocation(tileX * 48 + 24 - boundsCenterX, tileY * 48 - 60);
        player.setMap(map);
        int initialHealth = player.getHealth();
        for (int frame = 0; frame < 60 && player.getHealth() == initialHealth; frame++) {
            player.update();
        }
        if (player.getHealth() >= initialHealth) {
            throw new AssertionError("Tile " + tileIndex + " did not hurt the player");
        }
        player.update();
        if ((player.getLastAmountMovedY() < 0) != bounces) {
            throw new AssertionError("Tile " + tileIndex + " has the wrong bounce behavior");
        }
    }

    private static void assertFlameEdgesAreSafe() {
        Level2 map = new Level2();
        int tileX = 120 * 48;
        int tileY = 120 * 48;
        MapTile flame = map.getTileset().getTile(Level2Tileset.FLAME_TILE_INDEX).build(tileX, tileY);
        map.setMapTile(120, 120, flame);

        for (int frame = 0; frame < 250; frame++) {
            for (boolean left : new boolean[] { true, false }) {
                Knight player = new Knight(0, 0);
                player.setMap(map);
                float boundsOffsetX = left ? player.getBounds().getX2() : player.getBounds().getX1();
                float boundsOffsetY = player.getBounds().getY1();
                player.setLocation((left ? tileX + 5 : tileX + 48 - 5) - boundsOffsetX,
                    tileY + 15 - boundsOffsetY);
                player.update();
                if (player.getHealth() != player.getMaxHealth()) {
                    throw new AssertionError("Flame hurt player at its outer edge on frame " + frame);
                }
            }
            flame.update();
        }
    }

    public static void main(String[] args) {
        new ScreenManager().setScreenSize(1050, 794);
        KeyBinds.restoreDefaults();
        assertTileHurtsPlayer(Level2Tileset.FLAME_TILE_INDEX, TileType.FIRE, false);
        assertFlameEdgesAreSafe();
        assertTileHurtsPlayer(Level2Tileset.R_BLOCK_TILE_INDEX, TileType.LAVA, true);
        assertTileHurtsPlayer(Level2Tileset.S_BLOCK_TILE_INDEX, TileType.LAVA, true);
    }
}
