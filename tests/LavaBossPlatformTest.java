import EnhancedMapTiles.LavaBossPlatform;
import Level.Player;
import Level.TileType;
import Players.Knight;
import Utils.AirGroundState;
import Utils.Point;

public class LavaBossPlatformTest {
    static class GroundedKnight extends Knight {
        GroundedKnight() {
            super(0, 0);
        }

        @Override
        public AirGroundState getAirGroundState() {
            return AirGroundState.GROUND;
        }
    }

    public static void main(String[] args) {
        Player player = new GroundedKnight();
        LavaBossPlatform platform = new LavaBossPlatform(new Point(500, 500));

        stand(player, platform);
        for (int i = 0; i < 59; i++) {
            platform.update(player);
        }
        check(platform.getTileType() == TileType.JUMP_THROUGH_PLATFORM, "gone before 1 second");
        platform.update(player);
        check(platform.getTileType() == TileType.PASSABLE, "still solid after 1 second");

        for (int i = 0; i < 179; i++) {
            platform.update(player);
        }
        check(platform.getTileType() == TileType.PASSABLE, "back before 3 seconds");
        platform.update(player);
        check(platform.getTileType() == TileType.JUMP_THROUGH_PLATFORM, "did not reappear after 3 seconds");

        // stepping off resets the countdown
        for (int i = 0; i < 30; i++) {
            platform.update(player);
        }
        player.setLocation(0, 0);
        platform.update(player);
        stand(player, platform);
        for (int i = 0; i < 30; i++) {
            platform.update(player);
        }
        check(platform.getTileType() == TileType.JUMP_THROUGH_PLATFORM, "timer was not reset");

        platform.vanishForGood();
        for (int i = 0; i < 600; i++) {
            platform.update(player);
        }
        check(platform.getTileType() == TileType.PASSABLE, "platform came back after the boss removed it");
        System.out.println("LavaBossPlatformTest passed");
    }

    private static void stand(Player player, LavaBossPlatform platform) {
        player.setLocation(platform.getX() + 100, platform.getY());
        float dy = (platform.getBounds().getY1() - 1) - player.getBounds().getY2();
        player.setLocation(player.getX(), player.getY() + dy);
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }
}
