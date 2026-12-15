package alkosmen.gdx;

import alkosmen.gdx.GnomeQuest.Spot;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import java.util.EnumMap;
import java.util.Collection;

/** Кликабельная часть декорации и отдельная точка подхода на земле. */
final class GnomeLandmarks {
    record Target(Spot spot, Rectangle bounds, float x, float y, float radius) {
        float centerX() { return bounds.x + bounds.width / 2; }
        float centerY() { return bounds.y + bounds.height / 2; }
    }

    private final EnumMap<Spot, Target> targets = new EnumMap<>(Spot.class);
    private final float height;

    GnomeLandmarks(ZuevkaSectorMap map) {
        height = map.height;
        Rectangle house = map.layout.get("house");
        float plateX = house.x + house.width * .34f;
        add(Spot.NUMBER, plateX, house.y + house.height * .66f, 58, 46,
            plateX, house.y + house.height + 20, 60);

        for (var tile : map.layout.sceneTiles()) {
            Rectangle b = tile.bounds();
            float cx = b.x + b.width / 2;
            if (tile.image().endsWith("/street_sign_tile.png")) {
                add(Spot.SIGN, cx, b.y + b.height * .18f, b.width, b.height * .35f,
                    cx, b.y + b.height + 15, 68);
            } else if (tile.image().endsWith("/laundry.png")) {
                add(Spot.LAUNDRY, cx, b.y + b.height / 2, b.width, b.height,
                    cx, b.y + b.height + 95, 62);
            }
        }
        if (map.layout.has("manhole")) {
            Rectangle hatch = map.layout.get("manhole");
            float cx = hatch.x + hatch.width / 2, cy = hatch.y + hatch.height / 2;
            // Герой стучит слева от люка, крышка отъезжает вправо.
            add(Spot.MANHOLE, cx, cy, hatch.width, hatch.height, hatch.x - 12, cy, 12);
        }
        add(Spot.HOUSE_KEY, 1300, 397, 48, 40, 1300, 451, 54);
    }

    private void add(Spot spot, float cx, float imageY, float w, float h,
                     float x, float approachImageY, float radius) {
        Rectangle bounds = new Rectangle(cx - w / 2, height - imageY - h / 2, w, h);
        targets.put(spot, new Target(spot, bounds, x, height - approachImageY, radius));
    }

    Collection<Target> all() { return targets.values(); }

    Target at(Vector2 mouse, GnomeQuest quest) {
        for (Target target : all()) {
            if (target.bounds().contains(mouse) && quest.available(target.spot())) return target;
        }
        return null;
    }
}
