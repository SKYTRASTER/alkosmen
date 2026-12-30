package alkosmen.gdx;

import alkosmen.gdx.House13.Place;
import alkosmen.gdx.render.WalkCycle;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.XmlReader;
import java.util.HashMap;

/** Проверка пути относительно реальных площадок Tiled без графического контекста. */
final class StairWalkTest {
    static void check() {
        var root = new XmlReader().parse(new FileHandle(
            "src/main/resources/alkosmen/maps/zuevka/house_13/entrance.tmx"));
        float height = root.getIntAttribute("height") * root.getIntAttribute("tileheight");
        var zones = new HashMap<String, Rectangle>();
        for (var object : root.getChildByName("objectgroup").getChildrenByName("object")) {
            float h = object.getFloatAttribute("height");
            zones.put(object.getAttribute("type"), new Rectangle(object.getFloatAttribute("x"),
                height - object.getFloatAttribute("y") - (object.hasAttribute("gid") ? 0 : h),
                object.getFloatAttribute("width"), h));
        }
        Rectangle hall = zones.get("hall"), walk = zones.get("walk");
        float y = walk.y + walk.height - 44;
        Vector2 left = new Vector2(zones.get("STAIRS").getCenter(new Vector2()).x, y);
        Vector2 right = new Vector2(zones.get("DOWN").getCenter(new Vector2()).x, y);
        for (var entrance : new Rectangle[] {zones.get("STAIRS"), zones.get("DOWN")}) {
            float x = entrance.getCenter(new Vector2()).x;
            assert StairWalk.atEntrance(entrance, x, y + 6);
            assert !StairWalk.atEntrance(entrance, x, y - 60);
            assert !StairWalk.atEntrance(entrance, entrance.x, y + 6);
        }
        for (int fps : new int[] {20, 30, 60, 144}) {
            traverse(hall, walk, Place.FIRST, left, right, fps);
            traverse(hall, walk, Place.SECOND, right, left, fps);
        }
        traverse(hall, walk, Place.FIRST, new Vector2(left.x + 30, 505), right, 60);
    }

    private static void traverse(Rectangle hall, Rectangle walk, Place from, Vector2 start, Vector2 end, int fps) {
        StairWalk stairs = new StairWalk(hall, from, start, end);
        WalkCycle cycle = new WalkCycle(24, 6);
        int changes = 0, contacts = 0, frames = 0;
        while (!stairs.finished() && frames < fps * 8) {
            Place before = stairs.floor();
            float y = stairs.feet().y, previous = stairs.step();
            stairs.advance(1f / fps);
            frames++;
            cycle.stairStep(previous, stairs.step());
            if (cycle.footfall()) {
                contacts++;
                int heel = contacts % 2 == 1 ? 18 : 6;
                assert cycle.frameIndex() >= heel && cycle.frameIndex() <= heel + 48 / fps
                    : "Heel strike out of phase at " + fps + " FPS";
            }
            if (stairs.floor() != before) {
                changes++;
                assert stairs.fade() >= .89f : "Visible jump between floors";
            } else {
                assert stairs.arriving() ? stairs.feet().y <= y : stairs.feet().y >= y;
            }
            if (stairs.feet().y > walk.y + walk.height) {
                float x = stairs.feet().x - hall.x;
                assert stairs.floor() == Place.FIRST ? x > 95 && x < 155 : x > 200 && x < 291
                    : "Crossed railing";
            }
        }
        assert stairs.finished() && changes == 1;
        assert contacts == 23 && Math.abs(frames / (float) fps - 5.75f) <= 1.01f / fps;
        assert stairs.feet().epsilonEquals(end, .001f);
        assert walk.contains(AlkosmenPlayer.footprint(end.x, end.y));
        assert stairs.height() == StairWalk.HALL_HEIGHT && stairs.fade() == 0;
    }
}
