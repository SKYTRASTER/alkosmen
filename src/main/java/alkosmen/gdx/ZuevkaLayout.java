package alkosmen.gdx;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.XmlReader;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/** Positions and sizes edited as objects in Tiled. Coordinates use the map image origin. */
final class ZuevkaLayout {
    private final Map<String, Rectangle> objects = new HashMap<>();
    private final List<Rectangle> fenceSegments = new ArrayList<>();
    record PlacedTile(String image, Rectangle bounds, boolean flipped, float rotation, String layer) { }
    private final List<PlacedTile> placedTiles = new ArrayList<>();
    private String houseImage = "house.png";
    record Lamp(Rectangle bounds, boolean flipped) {
        float baseX() {
            return bounds.x + (flipped ? 432f : 592f) * bounds.width / 1024f;
        }
        float baseImageY() { return bounds.y + 1517f * bounds.height / 1536f; }
    }
    private final List<Lamp> lamps = new ArrayList<>();

    ZuevkaLayout(FileHandle file) {
        XmlReader.Element map = new XmlReader().parse(file);
        long fenceGid = -1;
        long barracksGid = -1;
        long lampGid = -1;
        for (XmlReader.Element tileset : map.getChildrenByName("tileset")) {
            if (tileset.getAttribute("source", "").replace('\\', '/').endsWith("fence_segment.tsx")) {
                fenceGid = Long.parseLong(tileset.getAttribute("firstgid"));
            }
            if (tileset.getAttribute("source", "").replace('\\', '/').endsWith("wooden_barracks.tsx")) {
                barracksGid = Long.parseLong(tileset.getAttribute("firstgid"));
            }
            if (tileset.getAttribute("source", "").replace('\\', '/').endsWith("street_lamp.tsx")) {
                lampGid = Long.parseLong(tileset.getAttribute("firstgid"));
            }
        }
        for (XmlReader.Element group : map.getChildrenByName("objectgroup")) {
            String layer = group.getAttribute("name", "");
            float offsetX = group.getFloatAttribute("offsetx", 0f);
            float offsetY = group.getFloatAttribute("offsety", 0f);
            for (XmlReader.Element object : group.getChildrenByName("object")) {
                String name = object.getAttribute("name", "");
                float width = object.getFloatAttribute("width", 0f);
                float height = object.getFloatAttribute("height", 0f);
                float x = object.getFloatAttribute("x", 0f) + offsetX;
                float y = object.getFloatAttribute("y", 0f) + offsetY;
                if (object.hasAttribute("gid")) y -= height;
                Rectangle bounds = new Rectangle(x, y, width, height);
                if (!name.isEmpty()) objects.put(name, bounds);
                if (object.hasAttribute("gid")) {
                    long raw = Long.parseLong(object.getAttribute("gid"));
                    long id = raw & 0x0FFFFFFFL;
                    if (lampGid >= 0 && id == lampGid) {
                        lamps.add(new Lamp(bounds, (raw & 0x80000000L) != 0));
                    }
                    if (barracksGid >= 0 && id == barracksGid) {
                        objects.put("house", bounds);
                        houseImage = "wooden_barracks.png";
                    }
                    String image = id == 4 && name.isEmpty() ? "laundry.png"
                        : id == 9 ? "fence_intact_grey.png" : id == 10 ? "fence_broken_grey.png"
                        : id == 11 ? "spruce_draft.png" : id == 12 ? "street_sign_tile.png"
                        : id == 13 ? "birch_tile.png" : id == 14 ? "rock_tile.png"
                        : id == 15 ? "duck_tile.png" : id == 16 ? "smoke_frame_0.png" : null;
                    if (image != null) placedTiles.add(new PlacedTile(image, bounds,
                        (raw & 0x80000000L) != 0, object.getFloatAttribute("rotation", 0f), layer));
                }
                if (fenceGid >= 0 && object.hasAttribute("gid")
                        && (Long.parseLong(object.getAttribute("gid")) & 0x0FFFFFFFL) == fenceGid) {
                    fenceSegments.add(bounds);
                }
            }
        }
    }

    List<PlacedTile> placedTiles() { return placedTiles; }
    String houseImage() { return houseImage; }
    List<Lamp> lamps() { return lamps; }
    boolean has(String name) { return objects.containsKey(name); }

    List<Rectangle> fenceSegments() {
        return fenceSegments;
    }

    Rectangle get(String name) {
        Rectangle bounds = objects.get(name);
        if (bounds == null) throw new IllegalStateException("Нет объекта " + name + " в editor.tmx");
        return bounds;
    }
}
