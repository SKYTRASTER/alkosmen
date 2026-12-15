package alkosmen.gdx;

import alkosmen.gdx.render.IllustrationTexture;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.XmlReader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

/** Оба этажа используют одну планировку. Позиции на карте задаются в Tiled. */
final class House13 implements Disposable {
    enum Place { YARD, FIRST, SECOND, FLAT }
    enum Door { LEFT, RIGHT, STAIRS, DOWN, YARD, RETURN }
    private final EnumMap<Door, Rectangle> doors = new EnumMap<>(Door.class);
    private static final String BASE = "alkosmen/maps/zuevka/house_13/";
    private record Room(Rectangle area, String name, int material) {}
    private final List<Room> rooms = new ArrayList<>();
    private final List<Rectangle> walls = new ArrayList<>(), windows = new ArrayList<>();
    private final List<Rectangle> stoves = new ArrayList<>(), solids = new ArrayList<>();
    private final Texture wood = IllustrationTexture.load(BASE + "floor.png");
    private final Texture stove = IllustrationTexture.load(BASE + "stove.png");
    private final Texture entrance = IllustrationTexture.load(BASE + "entrance.png");
    private final Texture upstairs = IllustrationTexture.load(BASE + "upstairs.png");
    private final TextureRegion[] materials = new TextureRegion[4];
    private final Texture pixel;
    private final Rectangle hall = new Rectangle(), walk = new Rectangle();
    final Vector2 entry = new Vector2();
    final float width, height;

    House13() {
        var root = new XmlReader().parse(Gdx.files.internal(BASE + "house.tmx"));
        width = root.getIntAttribute("width") * root.getIntAttribute("tilewidth");
        height = root.getIntAttribute("height") * root.getIntAttribute("tileheight");
        load(root);
        load(new XmlReader().parse(Gdx.files.internal(BASE + "entrance.tmx")));
        int side = wood.getWidth() / 2;
        for (int i = 0; i < materials.length; i++) {
            materials[i] = new TextureRegion(wood, (i % 2) * side + 4, (i / 2) * side + 4, side - 8, side - 8);
        }
        Pixmap p = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        p.setColor(Color.WHITE);
        p.fill();
        pixel = new Texture(p);
        p.dispose();
    }

    private void load(XmlReader.Element root) {
        for (var layer : root.getChildrenByName("objectgroup")) {
            for (var object : layer.getChildrenByName("object")) {
                float w = object.getFloatAttribute("width"), h = object.getFloatAttribute("height");
                int gid = object.getIntAttribute("gid", 0);
                // У тайла начало в левом нижнем углу, у прямоугольника — в левом верхнем.
                Rectangle r = new Rectangle(object.getFloatAttribute("x"),
                    height - object.getFloatAttribute("y") - (gid == 0 ? h : 0), w, h);
                switch (object.getAttribute("type", "")) {
                    case "floor" -> rooms.add(new Room(r, object.getAttribute("name"), gid - 1));
                    case "hall" -> hall.set(r);
                    case "walk" -> walk.set(r);
                    case "wall" -> walls.add(r);
                    case "window" -> windows.add(r);
                    case "stove" -> {
                        stoves.add(r);
                        // По бокам рисунка печки прозрачные поля.
                        solids.add(new Rectangle(r.x + w * .24f, r.y, w * .52f, h * .75f));
                    }
                    case "entry" -> r.getCenter(entry);
                    case "LEFT", "RIGHT", "STAIRS", "DOWN", "YARD", "RETURN" ->
                        doors.put(Door.valueOf(object.getAttribute("type")), r);
                }
            }
        }
    }

    Door at(Place place, Vector2 mouse) {
        for (var link : doors.entrySet()) {
            Door door = link.getKey();
            if ((door == Door.RETURN) != (place == Place.FLAT)) continue;
            if ((door == Door.YARD || door == Door.STAIRS) && place != Place.FIRST) continue;
            if (door == Door.DOWN && place != Place.SECOND) continue;
            if (link.getValue().contains(mouse)) return door;
        }
        return null;
    }

    Vector2 stairsStart(Place place) {
        return approach(place == Place.FIRST ? Door.STAIRS : Door.DOWN);
    }

    // Два ракурса одной лестницы. Маршрут спуска повторяет подъём в обратную сторону.
    List<Vector2> flight(Place place, boolean arriving) {
        Vector2 start = stairsStart(place);
        ArrayList<Vector2> path = new ArrayList<>();
        path.add(start);
        if (place == Place.FIRST) {
            path.add(new Vector2(start.x + 7, hall.y + .79f * hall.height));
            path.add(new Vector2(hall.x + .50f * hall.width, hall.y + .81f * hall.height));
        } else {
            path.add(new Vector2(start.x, hall.y + .63f * hall.height));
        }
        return arriving ? path.reversed() : path;
    }

    Vector2 approach(Door door) {
        Rectangle area = doors.get(door);
        Vector2 p = area.getCenter(new Vector2());
        switch (door) {
            case RETURN -> p.x = area.x - 42;
            case LEFT -> p.x = walk.x + 42;
            case RIGHT -> p.x = walk.x + walk.width - 42;
            case STAIRS, DOWN -> p.y = walk.y + walk.height - 44;
            case YARD -> p.y = walk.y + 48;
        }
        return p;
    }

    boolean blocks(Place place, Rectangle feet) {
        if (place != Place.FLAT) return !walk.contains(feet);
        for (Rectangle wall : walls) if (wall.overlaps(feet)) return true;
        for (Rectangle solid : solids) if (solid.overlaps(feet)) return true;
        for (Room room : rooms) {
            if (room.area.contains(feet.x + feet.width / 2, feet.y + feet.height / 2)) return false;
        }
        return true;
    }

    String location(Place place, float x, float y) {
        if (place != Place.FLAT) return "Дом №13  ·  Подъезд  ·  " + (place == Place.FIRST ? "1-й этаж" : "2-й этаж");
        for (Room room : rooms.reversed()) {
            if (room.area.contains(x, y)) return "Дом №13  ·  Кв. 1  ·  " + room.name;
        }
        return "Дом №13  ·  Кв. 1";
    }

    void draw(SpriteBatch batch, BitmapFont font, Place place, boolean onStairs) {
        batch.setColor(Color.WHITE);
        font.getData().setScale(.8f);
        if (place == Place.FLAT) {
            drawFlat(batch);
            label(batch, font, Door.RETURN, "В подъезд");
        } else {
            boolean first = place == Place.FIRST;
            batch.draw(first ? entrance : upstairs, hall.x, hall.y, hall.width, hall.height);
            label(batch, font, Door.LEFT, first ? "№1" : "№3");
            label(batch, font, Door.RIGHT, first ? "№2" : "№4");
            if (!onStairs) label(batch, font, first ? Door.STAIRS : Door.DOWN, first ? "На 2-й этаж" : "На 1-й этаж");
            if (first) label(batch, font, Door.YARD, "Во двор");
        }
        font.getData().setScale(1);
        font.setColor(Color.WHITE);
        batch.setColor(Color.WHITE);
    }

    private void drawFlat(SpriteBatch batch) {
        batch.setColor(.92f, .88f, .84f, 1);
        for (Room room : rooms) {
            Rectangle r = room.area;
            batch.draw(materials[room.material], r.x, r.y, r.width, r.height);
        }
        for (Rectangle r : walls) {
            batch.setColor(.09f, .05f, .03f, .44f);
            batch.draw(pixel, r.x - 4, r.y - 8, r.width + 8, r.height + 16);
            batch.setColor(.32f, .26f, .24f, 1);
            batch.draw(materials[3], r.x, r.y, r.width, r.height + 10);
            batch.setColor(.86f, .79f, .67f, 1);
            batch.draw(materials[0], r.x + 2, r.y + 11, r.width - 4, r.height - 4);
            batch.setColor(.8f, .62f, .4f, 1);
            batch.draw(pixel, r.x, r.y + r.height + 7, r.width, 2);
        }
        for (Rectangle r : windows) {
            batch.setColor(.84f, .7f, .5f, 1);
            batch.draw(pixel, r.x, r.y + 4, r.width, 26);
            batch.setColor(.32f, .49f, .55f, 1);
            for (int i = 0; i < 3; i++) {
                batch.draw(pixel, r.x + i * r.width / 3 + 2, r.y + 8, r.width / 3 - 4, 17);
            }
        }
        batch.setColor(Color.WHITE);
        for (Rectangle r : stoves) batch.draw(stove, r.x, r.y, r.width, r.height);
    }

    private void label(SpriteBatch batch, BitmapFont font, Door door, String text) {
        Rectangle r = doors.get(door);
        float x = r.x + r.width / 2, y = r.y + r.height / 2;
        boolean number = door == Door.LEFT || door == Door.RIGHT;
        if (number) y += 52;
        if (door == Door.STAIRS || door == Door.DOWN) y = r.y + 40;
        float half = number ? 22 : Math.min(r.width / 2, 65);
        batch.setColor(.71f, .53f, .28f, 1);
        batch.draw(pixel, x - half, y - 16, half * 2, 32);
        batch.setColor(.18f, .11f, .07f, 1);
        batch.draw(pixel, x - half + 2, y - 14, half * 2 - 4, 28);
        batch.setColor(Color.WHITE);
        font.setColor(1f, .91f, .72f, 1f);
        font.draw(batch, text, x - 62, y + font.getCapHeight() / 2, 124, Align.center, false);
    }

    @Override public void dispose() {
        pixel.dispose();
        wood.dispose();
        stove.dispose();
        entrance.dispose();
        upstairs.dispose();
    }
}
