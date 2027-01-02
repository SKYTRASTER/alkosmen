package alkosmen.gdx;

import alkosmen.gdx.render.IllustrationTexture;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.XmlReader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

/** Оба этажа используют одну планировку. Позиции на карте задаются в Tiled. */
final class House13 implements Disposable {
    enum Place { YARD, FIRST, SECOND, FLAT }
    enum Door {
        ENTER, LEFT, RIGHT, STAIRS, DOWN, YARD, RETURN;

        boolean available(Place place) {
            return switch (this) {
                case ENTER -> place == Place.YARD;
                case YARD, STAIRS -> place == Place.FIRST;
                case DOWN -> place == Place.SECOND;
                case RETURN -> place == Place.FLAT;
                case LEFT, RIGHT -> place == Place.FIRST || place == Place.SECOND;
            };
        }

        String hint(Place place) {
            return switch (this) {
                case ENTER -> "E  Войти в дом №13";
                case LEFT -> place == Place.FIRST ? "E  Квартира №1" : "E  Постучать в №3";
                case RIGHT -> place == Place.FIRST ? "E  Постучать в №2" : "E  Постучать в №4";
                case STAIRS -> "E  На 2-й этаж";
                case DOWN -> "E  На 1-й этаж";
                case RETURN -> "E  В подъезд";
                case YARD -> "E  Во двор";
            };
        }
    }
    enum DoorSound { HALL_OPEN, HALL_CLOSE, FLAT_OPEN, FLAT_CLOSE, DOOR_LOCKED, DOOR_KNOCK }
    private final EnumMap<DoorSound, Sound> doorSounds = new EnumMap<>(DoorSound.class);
    private Sound lastDoor;
    private final EnumMap<Door, Rectangle> doors = new EnumMap<>(Door.class);
    private static final String BASE = "alkosmen/maps/zuevka/house_13/";
    private record Room(Rectangle area, String name, int material) {}
    private final List<Room> rooms = new ArrayList<>();
    private final List<Rectangle> walls = new ArrayList<>(), windows = new ArrayList<>();
    private final List<Rectangle> stoves = new ArrayList<>(), solids = new ArrayList<>();
    private final Texture wood = IllustrationTexture.load(BASE + "floor.png");
    private final Texture stove = IllustrationTexture.load(BASE + "stove.png");
    private final Landing entrance = Landing.load("entrance.png");
    private final Landing upstairs = Landing.load("upstairs.png");
    private final Music tv = Gdx.audio.newMusic(Gdx.files.internal("alkosmen/sounds/zuevka/hall_tv.ogg"));
    private final Music roomSong, hallSong;
    private float doorMix;
    private final Sound creak = Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/zuevka/board_creak.ogg"));
    private int stepsToCreak = 2;
    private float lampTime;
    private final TextureRegion[] materials = new TextureRegion[4];
    private final Texture pixel;
    private final Rectangle hall = new Rectangle(), walk = new Rectangle();
    final Vector2 entry = new Vector2();
    final HallCat cat = new HallCat();
    final float width, height;

    House13() {
        tv.setLooping(true);
        var room = Gdx.files.internal("alkosmen/sounds/zuevka/apartment_1.ogg");
        var hall = Gdx.files.internal("alkosmen/sounds/zuevka/apartment_1_hall.ogg");
        if (room.exists() && hall.exists()) {
            roomSong = Gdx.audio.newMusic(room);
            hallSong = Gdx.audio.newMusic(hall);
            roomSong.setLooping(true);
            hallSong.setLooping(true);
        } else {
            roomSong = hallSong = null;
        }
        for (DoorSound sound : DoorSound.values()) {
            String path = "alkosmen/sounds/zuevka/" + sound.name().toLowerCase(Locale.ROOT) + ".ogg";
            doorSounds.put(sound, Gdx.audio.newSound(Gdx.files.internal(path)));
        }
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
                    case "cat" -> cat.place(r);
                    case "LEFT", "RIGHT", "STAIRS", "DOWN", "YARD", "RETURN" ->
                        doors.put(Door.valueOf(object.getAttribute("type")), r);
                }
            }
        }
    }

    Door at(Place place, Vector2 mouse) {
        // На краях рисунка области ступеней и дверей квартир частично пересекаются.
        if (place == Place.FIRST && doors.get(Door.STAIRS).contains(mouse)) return Door.STAIRS;
        if (place == Place.SECOND && doors.get(Door.DOWN).contains(mouse)) return Door.DOWN;
        for (var link : doors.entrySet()) {
            Door door = link.getKey();
            if (door.available(place) && link.getValue().contains(mouse)) return door;
        }
        return null;
    }

    Door nearby(Place place, float x, float y) {
        return nearby(doors, place, x, y);
    }

    static Door nearby(EnumMap<Door, Rectangle> doors, Place place, float x, float y) {
        Door nearest = null;
        float best = 52 * 52;
        for (var link : doors.entrySet()) {
            Door door = link.getKey();
            if (!door.available(place)) continue;
            Rectangle bounds = link.getValue();
            if (door == Door.STAIRS || door == Door.DOWN) {
                if (StairWalk.atEntrance(bounds, x, y)) return door;
                continue;
            }
            float distance = Vector2.dst2(x, y, MathUtils.clamp(x, bounds.x, bounds.x + bounds.width),
                MathUtils.clamp(y, bounds.y, bounds.y + bounds.height));
            if (distance < best) {
                nearest = door;
                best = distance;
            }
        }
        return nearest;
    }

    Vector2 stairsStart(Place place) {
        return approach(place == Place.FIRST ? Door.STAIRS : Door.DOWN);
    }

    boolean atStairs(Place place, float x, float y) {
        return StairWalk.atEntrance(doors.get(place == Place.FIRST ? Door.STAIRS : Door.DOWN), x, y);
    }

    StairWalk climb(Place place, float x, float y) {
        Place next = place == Place.FIRST ? Place.SECOND : Place.FIRST;
        return new StairWalk(hall, place, new Vector2(x, y), stairsStart(next));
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
        if (place != Place.FLAT) return !walk.contains(feet) || (place == Place.FIRST && cat.blocks(feet));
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

    void update(Place place, float x, float y, float delta, boolean musicEnabled) {
        if (place == Place.FIRST) cat.update(delta);
        lampTime += delta;
        boolean radio = roomSong != null && musicEnabled && place != Place.SECOND;
        Rectangle door = doors.get(place == Place.FIRST && roomSong == null ? Door.RIGHT : Door.LEFT);
        float dx = door.x + door.width / 2 - x;
        float distance = Vector2.len(dx, door.y + door.height / 2 - y);
        float near = MathUtils.clamp(1f - distance / 330f, 0, 1);
        float pan = MathUtils.clamp(dx / 400f, -.45f, .45f);
        if (radio) {
            if (tv.isPlaying()) tv.pause();
            // Обе версии звучат синхронно. При открытии двери за 0,4 с меняем только громкость.
            doorMix = MathUtils.clamp(doorMix + (place == Place.FLAT ? delta : -delta) * 2.5f, 0, 1);
            float volume = .055f + .29f * near * near;
            if (cat.petting()) volume *= .45f;
            hallSong.setPan(pan, volume * (1 - doorMix));
            roomSong.setVolume(doorMix);
            if (!hallSong.isPlaying()) hallSong.play();
            if (!roomSong.isPlaying()) roomSong.play();
        } else {
            pauseRadio();
            if (place == Place.SECOND || (place == Place.FIRST && roomSong == null)) {
                tv.setPan(pan, .055f + .72f * near * near);
                if (!tv.isPlaying()) tv.play();
            } else if (tv.isPlaying()) tv.pause();
        }
    }

    private void pauseRadio() {
        if (roomSong == null) return;
        if (roomSong.isPlaying()) roomSong.pause();
        if (hallSong.isPlaying()) hallSong.pause();
        doorMix = 0;
    }

    void silence() {
        if (lastDoor != null) lastDoor.stop();
        cat.stop();
        tv.pause();
        pauseRadio();
        creak.stop();
    }

    void playDoor(DoorSound sound) {
        if (lastDoor != null) lastDoor.stop();
        lastDoor = doorSounds.get(sound);
        lastDoor.play(switch (sound) {
            case FLAT_CLOSE -> .28f;
            case HALL_CLOSE -> .4f;
            case HALL_OPEN -> .55f;
            case DOOR_KNOCK -> .65f;
            case FLAT_OPEN, DOOR_LOCKED -> .8f;
        });
    }

    void footstep() {
        if (--stepsToCreak > 0) return;
        creak.play(.12f, MathUtils.random(.82f, 1.08f), 0);
        stepsToCreak = MathUtils.random(3, 6);
    }

    private record Landing(Texture scene, Texture backdrop) implements Disposable {
        static Landing load(String file) {
            Pixmap pixels = new Pixmap(Gdx.files.internal(BASE + file));
            try {
                Texture scene = IllustrationTexture.load(pixels);
                // Уменьшаем копию один раз при загрузке, мягкий фон берёт цвета с этого же этажа.
                while (pixels.getWidth() > 32) {
                    Pixmap half = new Pixmap(pixels.getWidth() / 2, pixels.getHeight() / 2, Pixmap.Format.RGBA8888);
                    half.setBlending(Pixmap.Blending.None);
                    half.drawPixmap(pixels, 0, 0, pixels.getWidth(), pixels.getHeight(), 0, 0, half.getWidth(), half.getHeight());
                    pixels.dispose();
                    pixels = half;
                }
                return new Landing(scene, IllustrationTexture.load(pixels));
            } finally {
                pixels.dispose();
            }
        }

        @Override public void dispose() {
            scene.dispose();
            backdrop.dispose();
        }
    }

    private void drawLanding(SpriteBatch batch, boolean first, Texture glow, float viewWidth) {
        Landing landing = first ? entrance : upstairs;
        float phase = lampTime % 8.7f;
        boolean dip = (phase > 1.1f && phase < 1.21f) || (phase > 1.32f && phase < 1.39f)
            || (phase > 6.2f && phase < 6.34f);
        float light = dip ? .25f : .95f + .05f * MathUtils.sin(lampTime * 9);
        float fill = .21f + .08f * light;
        batch.setColor(fill, fill, fill * 1.08f, 1);
        batch.draw(landing.backdrop, entry.x - viewWidth / 2 - 2, hall.y - 100, viewWidth + 4, hall.height + 200,
            .08f, .8f, .92f, .04f);
        batch.setColor(.87f + .13f * light, .9f + .1f * light, .96f, 1);
        batch.draw(landing.scene, hall.x, hall.y, hall.width, hall.height);
        float bulbY = hall.y + hall.height * .802f;
        batch.setColor(1, .94f, .8f, .24f);
        batch.draw(glow, hall.x + hall.width * .85f - 85, bulbY - 105, 170, 210);
        batch.setColor(1, .92f, .75f, .55f * light);
        batch.draw(glow, hall.x + hall.width * .15f - 110, bulbY - 128, 220, 256);
        batch.setColor(Color.WHITE);
    }

    void draw(SpriteBatch batch, BitmapFont font, Place place, boolean onStairs, Texture glow, float viewWidth,
              HallQuest.Stage quest) {
        batch.setColor(Color.WHITE);
        font.getData().setScale(.8f);
        if (place == Place.FLAT) {
            drawFlat(batch);
            label(batch, font, Door.RETURN, "В подъезд");
        } else {
            boolean first = place == Place.FIRST;
            drawLanding(batch, first, glow, viewWidth);
            label(batch, font, Door.LEFT, first ? "№1" : switch (quest) {
                case AVAILABLE -> "№3 !";
                case FOUND -> "№3 ?";
                default -> "№3";
            });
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

    void drawCatHint(SpriteBatch batch, BitmapFont font) {
        float x = cat.x(), y = cat.y() + cat.bounds.height + 23;
        batch.setColor(.18f, .11f, .07f, .92f);
        batch.draw(pixel, x - 58, y - 14, 116, 28);
        batch.setColor(Color.WHITE);
        font.getData().setScale(.8f);
        font.setColor(1f, .91f, .72f, 1f);
        font.draw(batch, "Погладить", x - 58, y + font.getCapHeight() / 2, 116, Align.center, false);
        font.getData().setScale(1);
        font.setColor(Color.WHITE);
    }

    private void label(SpriteBatch batch, BitmapFont font, Door door, String text) {
        Rectangle r = doors.get(door);
        float x = r.x + r.width / 2, y = r.y + r.height / 2;
        boolean number = door == Door.LEFT || door == Door.RIGHT;
        if (number) y += 52;
        if (door == Door.STAIRS || door == Door.DOWN) y = r.y + 40;
        float half = number ? (text.length() > 2 ? 31 : 22) : Math.min(r.width / 2, 65);
        batch.setColor(.71f, .53f, .28f, 1);
        batch.draw(pixel, x - half, y - 16, half * 2, 32);
        batch.setColor(.18f, .11f, .07f, 1);
        batch.draw(pixel, x - half + 2, y - 14, half * 2 - 4, 28);
        batch.setColor(Color.WHITE);
        font.setColor(1f, .91f, .72f, 1f);
        font.draw(batch, text, x - 62, y + font.getCapHeight() / 2, 124, Align.center, false);
    }

    @Override public void dispose() {
        cat.dispose();
        for (Sound sound : doorSounds.values()) sound.dispose();
        tv.dispose();
        if (roomSong != null) roomSong.dispose();
        if (hallSong != null) hallSong.dispose();
        creak.dispose();
        pixel.dispose();
        wood.dispose();
        stove.dispose();
        entrance.dispose();
        upstairs.dispose();
    }
}
