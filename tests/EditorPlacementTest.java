import Engine.Config;
import Engine.ScreenManager;
import Level.EditorPlacement;
import Level.Enemy;
import Level.EnhancedMapTile;
import Level.Map;
import MapEditor.EditorControlPanel;
import MapEditor.MenuBar;
import MapEditor.SelectedTileIndexHolder;
import MapEditor.TileBuilder;
import Players.Knight;
import Tilesets.Level2Tileset;

import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class EditorPlacementTest {
    private static class EditorTestMap extends Map {
        EditorTestMap(String fileName) {
            super(fileName, new Level2Tileset());
        }
    }

    private static Point at(int x, int y) {
        return new Point(x * 48 + 4, y * 48 + 4);
    }

    public static void main(String[] args) throws Exception {
        new ScreenManager().setScreenSize(1050, 794);
        Path file = Files.createTempFile(java.nio.file.Paths.get(Config.MAP_FILES_PATH), "editor-placement-test-", ".txt");
        try {
            StringBuilder contents = new StringBuilder("40 25\n");
            for (int y = 0; y < 25; y++) {
                for (int x = 0; x < 40; x++) contents.append("6 ");
                contents.append('\n');
            }
            contents.append("COIN 240 240\nSPRING 4 4 2 LOW\n");
            Files.write(file, contents.toString().getBytes(StandardCharsets.UTF_8));
            EditorTestMap map = new EditorTestMap(file.getFileName().toString());
            TileBuilder editor = new TileBuilder(new SelectedTileIndexHolder(), new JLabel());
            editor.setMap(map);
            MenuBar menu = new MenuBar(editor);
            JMenu placeMenu = menu.getMenu(1);
            int platformItems = 0, enemyItems = 0;
            for (int n = 0; n < placeMenu.getItemCount(); n++) {
                JMenuItem item = placeMenu.getItem(n);
                if (!(item instanceof JMenu)) continue;
                JMenu section = (JMenu) item;
                if ("Platforms".equals(section.getText())) {
                    platformItems = section.getItemCount();
                    section.getItem(0).doClick();
                    if (!editor.getShowEnhancedMapTiles()) throw new AssertionError("Platforms were not made visible");
                } else if ("Enemies".equals(section.getText())) {
                    enemyItems = section.getItemCount();
                    section.getItem(0).doClick();
                    if (!editor.getShowEnemies()) throw new AssertionError("Enemies were not made visible");
                }
            }
            if (platformItems == 0 || enemyItems == 0) {
                throw new AssertionError("Place menu is missing platform or enemy options");
            }

            int i = 0;
            for (EditorPlacement.Kind kind : EditorPlacement.Kind.values()) {
                int x = 2 + i % 6 * 5, y = 2 + i / 6 * 4;
                editor.setPlaceEntity(kind);
                editor.tileSelected(at(x, y));
                if (kind.path != EditorPlacement.Path.NONE) {
                    if (map.getEditorPlacements().size() != i) {
                        throw new AssertionError(kind + " was placed before selecting an endpoint");
                    }
                    editor.tileSelected(at(x + 2, y + 2));
                }
                if (map.getEditorPlacements().size() != ++i) {
                    throw new AssertionError("Could not place " + kind);
                }
                EditorPlacement placement = map.getEditorPlacements().get(i - 1);
                if (kind.enemy != (placement.getEntity() instanceof Enemy)
                    || !kind.enemy && !(placement.getEntity() instanceof EnhancedMapTile)) {
                    throw new AssertionError("Wrong entity type for " + kind);
                }
            }

            StringWriter saved = new StringWriter();
            EditorControlPanel.writeMap(map, saved);
            Files.write(file, saved.toString().getBytes(StandardCharsets.UTF_8));
            EditorTestMap reloaded = new EditorTestMap(file.getFileName().toString());
            if (reloaded.getEditorPlacements().size() != map.getEditorPlacements().size()) {
                throw new AssertionError("Not all placed objects survived reload");
            }
            if (reloaded.getEditorEnhancedMapTiles().size() != 2) {
                throw new AssertionError("Existing editor objects did not survive reload");
            }
            for (int n = 0; n < map.getEditorPlacements().size(); n++) {
                EditorPlacement before = map.getEditorPlacements().get(n);
                EditorPlacement after = reloaded.getEditorPlacements().get(n);
                if (!before.editorLine().equals(after.editorLine())
                    || !(after.kind.enemy ? reloaded.getEnemies() : reloaded.getEnhancedMapTiles()).contains(after.getEntity())) {
                    throw new AssertionError("Placement did not round-trip: " + before.kind);
                }
            }

            EditorPlacement moving = reloaded.getEditorPlacements().stream()
                .filter(p -> p.kind == EditorPlacement.Kind.MOVING_GREEN_HORIZONTAL).findFirst().get();
            float startX = moving.getEntity().getX();
            Knight player = new Knight(0, 0);
            player.setMap(reloaded);
            ((EnhancedMapTile) moving.getEntity()).update(player);
            if (moving.getEntity().getX() <= startX) {
                throw new AssertionError("Reloaded moving platform did not follow its path");
            }
            StringWriter movedSave = new StringWriter();
            EditorControlPanel.writeMap(reloaded, movedSave);
            if (!movedSave.toString().contains(moving.editorLine())) {
                throw new AssertionError("Moving an object changed its saved starting position");
            }

            for (EditorPlacement.Kind kind : new EditorPlacement.Kind[] {
                EditorPlacement.Kind.MOVING_GREEN_HORIZONTAL, EditorPlacement.Kind.MUSHROOM,
                EditorPlacement.Kind.DINOSAUR, EditorPlacement.Kind.MOVING_GREEN_VERTICAL }) {
                EditorPlacement reverse = new EditorPlacement(kind, 35, 20, 32, 17, reloaded);
                float x = reverse.getEntity().getX(), y = reverse.getEntity().getY();
                if (kind.path == EditorPlacement.Path.VERTICAL) {
                    if (y != 20 * 48) throw new AssertionError("Vertical platform started at the wrong endpoint");
                    ((EnhancedMapTile) reverse.getEntity()).update(player);
                    if (reverse.getEntity().getY() >= y) throw new AssertionError("Vertical platform did not move up");
                } else {
                    if (x != 35 * 48) throw new AssertionError(kind + " started at the wrong endpoint");
                    if (reverse.getEntity() instanceof Enemy) {
                        ((Enemy) reverse.getEntity()).update(player);
                    } else {
                        ((EnhancedMapTile) reverse.getEntity()).update(player);
                    }
                    if (reverse.getEntity().getX() >= x) throw new AssertionError(kind + " did not move left");
                }
            }

            editor.setMap(reloaded);
            editor.setSize(reloaded.getWidthPixels(), reloaded.getHeightPixels());
            BufferedImage preview = new BufferedImage(reloaded.getWidthPixels(), reloaded.getHeightPixels(),
                BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D graphics = preview.createGraphics();
            editor.paint(graphics);
            graphics.dispose();
            EditorPlacement first = reloaded.getEditorPlacements().get(0);
            Point click = at(first.x, first.y);
            editor.dispatchEvent(new MouseEvent(editor, MouseEvent.MOUSE_PRESSED, 0, 0,
                click.x, click.y, 1, false, MouseEvent.BUTTON3));
            if (reloaded.getEditorPlacements().contains(first)
                || reloaded.getEnhancedMapTiles().contains(first.getEntity())) {
                throw new AssertionError("Right-click did not remove the editor platform");
            }
            EditorPlacement enemy = reloaded.getEditorPlacements().stream()
                .filter(p -> p.kind == EditorPlacement.Kind.GOBLIN).findFirst().get();
            click = at(enemy.x, enemy.y);
            editor.dispatchEvent(new MouseEvent(editor, MouseEvent.MOUSE_PRESSED, 0, 0,
                click.x, click.y, 1, false, MouseEvent.BUTTON3));
            if (reloaded.getEditorPlacements().contains(enemy) || reloaded.getEnemies().contains(enemy.getEntity())) {
                throw new AssertionError("Right-click did not remove the editor enemy");
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
