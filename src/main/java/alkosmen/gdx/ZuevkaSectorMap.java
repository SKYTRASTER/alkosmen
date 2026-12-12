package alkosmen.gdx;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Polygon;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import alkosmen.gdx.items.StorageKey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Geometry in source-image pixels, with Y converted to the libGDX world axis. */
final class ZuevkaSectorMap {
    static final String BASE = "alkosmen/maps/zuevka/sector_01/";
    final float width;
    final float height;
    final float spawnX;
    final float spawnY;
    final ZuevkaLayout layout;
    final Rectangle door = new Rectangle();
    final Interaction entrance;
    private final List<Polygon> colliders = new ArrayList<>();
    private final List<Rectangle> colliderBounds = new ArrayList<>();
    private final List<String> colliderNames = new ArrayList<>();
    private final List<Interaction> interactions = new ArrayList<>();
    private final List<Occluder> occluders = new ArrayList<>();
    private final List<Flower> yardFlowers = new ArrayList<>();
    private final List<Rectangle> cleanedRegions = new ArrayList<>();
    private final List<Rectangle> yardClearRegions = new ArrayList<>();
    private final List<SceneBottle> sprites = new ArrayList<>();
    private final List<Scenery> scenery = new ArrayList<>();
    private final Polygon footprint = new Polygon(new float[8]);

    ZuevkaSectorMap(FileHandle file) {
        this(new JsonReader().parse(file), new ZuevkaLayout(file.sibling("editor.tmx")));
    }

    ZuevkaSectorMap(JsonValue data) {
        this(data, null);
    }

    private ZuevkaSectorMap(JsonValue data, ZuevkaLayout layout) {
        this.layout = layout;
        width = data.getFloat("width");
        height = data.getFloat("height");
        spawnX = data.get("spawn").getFloat(0);
        spawnY = height - data.get("spawn").getFloat(1);
        boolean tiledCollisions = layout != null && !layout.collisionShapes().isEmpty();
        for (JsonValue object : data.get("colliders")) {
            if (!object.getBoolean("enabled", true)) continue;
            String id = object.getString("id");
            // В Tiled нарисованы ограды двора. Препятствия на самом фоне остаются в JSON.
            if (tiledCollisions && !switch (id) {
                case "northwest_trees", "southwest_trees", "pond_and_rocks", "blue_house" -> true;
                default -> false;
            }) continue;
            if (layout != null
                    && (id.equals("lamp_west") || id.equals("lamp_east"))) continue;
            if (usesBarracks() && (id.equals("house") || id.equals("house_roof_projection")
                    || id.equals("porch_roof_projection") || id.equals("porch_railing")
                    || id.equals("east_woodpile"))) continue;
            float[] vertices = worldVertices(object.get("points"));
            if (layout != null && (id.equals("front_fence") || id.equals("front_left_fence") || id.equals("front_right_fence") || id.equals("rear_fence") || id.equals("left_fence")) && !layout.has((id.equals("front_right_fence") || id.equals("front_left_fence")) ? "front_fence" : id.equals("left_fence") ? "rear_fence" : id)) continue;
            if (layout != null) adjustCollider(id, vertices);
            colliders.add(new Polygon(vertices));
            colliderNames.add(id);
        }
        if (data.has("scenery")) {
            for (JsonValue object : data.get("scenery")) {
                JsonValue base = object.get("base");
                float x = base.getFloat(0), y = height - base.getFloat(1);
                JsonValue size = object.get("size");
                String id = object.getString("id");
                if (layout != null && !layout.has(id)) continue;
                float width = size.getFloat(0), spriteHeight = size.getFloat(1);
                float scaleX = 1f, scaleY = 1f;
                if (layout != null) {
                    Rectangle bounds = layout.get(id);
                    x = bounds.x + bounds.width / 2f;
                    y = height - bounds.y - bounds.height;
                    scaleX = bounds.width / width;
                    scaleY = bounds.height / spriteHeight;
                    width = bounds.width;
                    spriteHeight = bounds.height;
                }
                JsonValue footprint = object.get("footprint");
                float[] vertices = new float[footprint.size * 2];
                int i = 0;
                for (JsonValue offset : footprint) {
                    vertices[i++] = x + offset.getFloat(0) * scaleX;
                    vertices[i++] = y - offset.getFloat(1) * scaleY;
                }
                Polygon basePolygon = new Polygon(vertices);
                colliders.add(basePolygon);
                scenery.add(new Scenery(id, object.getString("image"), x, y, width, spriteHeight, basePolygon));
                colliderNames.add(id);
            }
        }
        if (layout != null) {
            int segmentNumber = 1;
            for (Rectangle bounds : layout.fenceSegments()) {
                float x = bounds.x + bounds.width / 2f;
                float y = height - bounds.y - bounds.height;
                float[] base = {
                    x - bounds.width * .38f, y + bounds.height * .25f,
                    x + bounds.width * .38f, y + bounds.height * .02f,
                    x + bounds.width * .38f, y - bounds.height * .03f,
                    x - bounds.width * .38f, y + bounds.height * .20f
                };
                Polygon polygon = new Polygon(base);
                String id = "fence_segment_" + segmentNumber++;
                if (!tiledCollisions) {
                    colliders.add(polygon);
                    colliderNames.add(id);
                }
                scenery.add(new Scenery(id, "fence_segment.png", x, y, bounds.width, bounds.height, polygon));
            }
        }
        if (layout != null && !tiledCollisions) {
            int number = 1;
            for (ZuevkaLayout.PlacedTile tile : layout.placedTiles()) {
                if (!tile.layer().startsWith("Забор")) continue;
                if (tile.image().equals("fence_broken_grey.png")) {
                    addFenceCollider(tile, 0.04f, 0.29f, number++);
                    addFenceCollider(tile, 0.49f, 0.97f, number++);
                } else {
                    addFenceCollider(tile, 0.04f, 0.96f, number++);
                }
            }
        }
        if (usesBarracks()) {
            Rectangle house = layout.get("house");
            // Основание здания в пикселях wooden_barracks.png, без крыши и стен по высоте.
            float[] base = {200, 820, 480, 970, 1340, 800, 1060, 650};
            for (int i = 0; i < base.length; i += 2) {
                base[i] = house.x + base[i] * house.width / 1536f;
                base[i + 1] = height - house.y - base[i + 1] * house.height / 1024f;
            }
            colliders.add(new Polygon(base));
            colliderNames.add("barracks_base");
        }
        if (layout != null) {
            int index = 1;
            for (ZuevkaLayout.Lamp lamp : layout.lamps()) {
                float x = lamp.baseX(), y = height - lamp.baseImageY();
                float halfWidth = 28f * lamp.bounds().width / 1024f;
                float halfHeight = 15f * lamp.bounds().height / 1536f;
                colliders.add(new Polygon(new float[] {
                    x - halfWidth, y - halfHeight, x + halfWidth, y - halfHeight,
                    x + halfWidth, y + halfHeight, x - halfWidth, y + halfHeight
                }));
                colliderNames.add("tiled_lamp_" + index++);
            }
        }
        scenery.sort(java.util.Comparator.comparingDouble(Scenery::y).reversed());
        if (tiledCollisions) {
            com.badlogic.gdx.math.EarClippingTriangulator triangulator = new com.badlogic.gdx.math.EarClippingTriangulator();
            int index = 1;
            for (float[] source : layout.collisionShapes()) {
                float[] vertices = source.clone();
                for (int i = 1; i < vertices.length; i += 2) vertices[i] = height - vertices[i];
                short[] triangles = triangulator.computeTriangles(vertices).toArray();
                for (int i = 0; i < triangles.length; i += 3) {
                    float[] triangle = new float[6];
                    for (int j = 0; j < 3; j++) {
                        int vertex = triangles[i + j] * 2;
                        triangle[j * 2] = vertices[vertex];
                        triangle[j * 2 + 1] = vertices[vertex + 1];
                    }
                    colliders.add(new Polygon(triangle));
                    colliderNames.add("tmx_collision_" + index);
                }
                index++;
            }
        }
        for (Polygon collider : colliders) colliderBounds.add(collider.getBoundingRectangle());
        // Координаты двери на спрайте барака, включая ступеньки.
        if (usesBarracks()) {
            Rectangle house = layout.get("house");
            door.set(house.x + house.width * .59f, height - house.y - house.height * .92f,
                house.width * .085f, house.height * .23f);
        }
        Interaction home = null;
        for (JsonValue object : data.get("interactions")) {
            JsonValue point = object.get("point");
            Interaction action = new Interaction(object.getString("id"), object.getString("type"),
                point.getFloat(0), height - point.getFloat(1), object.getFloat("radius"));
            if (action.id().equals("home_door") && door.width > 0f) {
                home = new Interaction(action.id(), action.type(), door.x + door.width / 2f, door.y - 25f, 65f);
                action = home;
            }
            interactions.add(action);
        }
        entrance = home;
        for (JsonValue object : data.get("occluders")) {
            if (layout != null) break;
            if (!object.getBoolean("enabled", true)) continue;
            float[] vertices = worldVertices(object.get("points"));
            List<float[]> pieces = new ArrayList<>();
            if (object.has("pieces")) {
                for (JsonValue piece : object.get("pieces")) pieces.add(worldVertices(piece));
            } else {
                pieces.add(vertices);
            }
            JsonValue anchor = object.get("anchor");
            JsonValue end = object.has("depth_end") ? object.get("depth_end") : anchor;
            occluders.add(new Occluder(object.getString("id"), anchor.getFloat(0),
                height - anchor.getFloat(1), end.getFloat(0), height - end.getFloat(1), vertices, pieces));
        }
        for (JsonValue object : data.get("yard_flowers")) {
            if (layout != null) break;
            JsonValue bounds = object.get("bounds");
            JsonValue anchor = object.get("anchor");
            float boxHeight = bounds.getFloat(3);
            yardFlowers.add(new Flower(object.getString("id"),
                new Rectangle(bounds.getFloat(0), height - bounds.getFloat(1) - boxHeight,
                    bounds.getFloat(2), boxHeight),
                anchor.getFloat(0), height - anchor.getFloat(1)));
        }
        for (JsonValue object : data.get("cleaned_regions")) {
            JsonValue bounds = object.get("bounds");
            cleanedRegions.add(new Rectangle(bounds.getFloat(0), bounds.getFloat(1),
                bounds.getFloat(2), bounds.getFloat(3)));
        }
        for (JsonValue object : data.get("sprites")) {
            if (!object.getBoolean("enabled", true)) continue;
            if (!"bottle".equals(object.getString("type"))) {
                throw new IllegalArgumentException("Unsupported sector sprite type");
            }
            JsonValue rect = object.get("image_rect");
            JsonValue position = object.get("position");
            JsonValue size = object.get("size");
            float x = position.getFloat(0);
            float y = height - position.getFloat(1) - size.getFloat(1);
            sprites.add(new SceneBottle(object.getString("id"),
                rect.getInt(0), rect.getInt(1), rect.getInt(2), rect.getInt(3),
                x, y, size.getFloat(0), size.getFloat(1),
                new StorageKey(x + size.getFloat(0) / 2f, y, object.getFloat("pickup_radius"))));
        }
        for (JsonValue object : data.get("yard_clear_regions")) {
            JsonValue bounds = object.get("bounds");
            yardClearRegions.add(new Rectangle(bounds.getFloat(0), bounds.getFloat(1),
                bounds.getFloat(2), bounds.getFloat(3)));
        }
    }

    private boolean usesBarracks() {
        return layout != null && layout.houseImage().equals("wooden_barracks.png");
    }

    boolean houseInFront(float footX, float footY) {
        if (layout == null || !layout.has("house")) return false;
        Rectangle house = layout.get("house");
        if (!usesBarracks()) return footY > height - house.y - house.height * .75f;
        float x = (footX - house.x) * 1536f / house.width;
        float imageY = (height - footY - house.y) * 1024f / house.height;
        float frontY = x < 480f
            ? 820f + (x - 200f) * 150f / 280f
            : 970f - (x - 480f) * 170f / 860f;
        return imageY < frontY;
    }

    private void addFenceCollider(ZuevkaLayout.PlacedTile tile, float start, float end, int number) {
        Rectangle b = tile.bounds();
        float[] vertices = new float[8];
        float[] xs = {start, end, end, start};
        float[] offsets = {-0.025f, -0.025f, 0.025f, 0.025f};
        double angle = Math.toRadians(tile.rotation());
        for (int i = 0; i < 4; i++) {
            float x = xs[i] * b.width;
            float relativeY = (tile.flipped() ? .66f + .30f * xs[i] : .96f - .30f * xs[i]) * b.height;
            float y = relativeY - b.height + offsets[i] * b.height;
            float rotatedX = (float)(x * Math.cos(angle) - y * Math.sin(angle));
            float rotatedY = (float)(x * Math.sin(angle) + y * Math.cos(angle));
            vertices[i * 2] = b.x + rotatedX;
            vertices[i * 2 + 1] = height - (b.y + b.height + rotatedY);
        }
        colliders.add(new Polygon(vertices));
        colliderNames.add("tiled_fence_" + number);
    }

    private void adjustCollider(String id, float[] vertices) {
        String layer = switch (id) {
            case "house", "house_roof_projection", "porch_roof_projection", "porch_railing" -> "house";
            case "front_fence", "front_right_fence" -> "front_fence";
            case "rear_fence", "left_fence" -> "rear_fence";
            default -> null;
        };
        if (layer == null) return;
        Rectangle reference = switch (layer) {
            case "house" -> new Rectangle(475f, 65f, 680f, 454f);
            case "front_fence" -> new Rectangle(815f, 410f, 605f, 302f);
            default -> new Rectangle(465f, 235f, 940f, 330f);
        };
        Rectangle current = layout.get(layer);
        for (int i = 0; i < vertices.length; i += 2) {
            vertices[i] = current.x + (vertices[i] - reference.x) * current.width / reference.width;
            float imageY = height - vertices[i + 1];
            vertices[i + 1] = height - current.y - (imageY - reference.y) * current.height / reference.height;
        }
    }

    private float[] worldVertices(JsonValue points) {
        float[] vertices = new float[points.size * 2];
        int i = 0;
        for (JsonValue point : points) {
            vertices[i++] = point.getFloat(0);
            vertices[i++] = height - point.getFloat(1);
        }
        return vertices;
    }

    boolean blocks(Rectangle feet) {
        if (feet.x < 0 || feet.y < 0 || feet.x + feet.width > width || feet.y + feet.height > height) {
            return true;
        }
        float x = feet.x, y = feet.y, right = x + feet.width, top = y + feet.height;
        float[] corners = footprint.getVertices();
        corners[0] = corners[6] = x;
        corners[2] = corners[4] = right;
        corners[1] = corners[3] = y;
        corners[5] = corners[7] = top;
        footprint.dirty();
        for (int i = 0; i < colliders.size(); i++) {
            Rectangle bounds = colliderBounds.get(i);
            if (right < bounds.x || x > bounds.x + bounds.width || top < bounds.y || y > bounds.y + bounds.height) continue;
            if (Intersector.overlapConvexPolygons(footprint, colliders.get(i))) return true;
        }
        return false;
    }

    List<Polygon> colliders() {
        return Collections.unmodifiableList(colliders);
    }

    String colliderName(int index) {
        return colliderNames.get(index);
    }

    List<Interaction> interactions() {
        return Collections.unmodifiableList(interactions);
    }

    List<Occluder> occluders() {
        return Collections.unmodifiableList(occluders);
    }

    List<Flower> yardFlowers() {
        return Collections.unmodifiableList(yardFlowers);
    }

    List<Rectangle> cleanedRegions() {
        return Collections.unmodifiableList(cleanedRegions);
    }

    List<Rectangle> yardClearRegions() {
        return Collections.unmodifiableList(yardClearRegions);
    }

    List<SceneBottle> sprites() {
        return Collections.unmodifiableList(sprites);
    }

    SceneBottle collectNearestBottle(float x, float y) {
        SceneBottle nearest = null;
        float bestDistance = Float.POSITIVE_INFINITY;
        for (SceneBottle bottle : sprites) {
            if (bottle.pickup().collected() || !bottle.pickup().isNear(x, y)) continue;
            float dx = bottle.pickup().x() - x;
            float dy = bottle.pickup().y() - y;
            float distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                nearest = bottle;
                bestDistance = distance;
            }
        }
        if (nearest != null) nearest.pickup().collect();
        return nearest;
    }

    int collectedBottleCount() {
        int count = 0;
        for (SceneBottle bottle : sprites) {
            if (bottle.pickup().collected()) count++;
        }
        return count;
    }

    List<Scenery> scenery() {
        return Collections.unmodifiableList(scenery);
    }

    record Scenery(String id, String image, float x, float y, float width, float height, Polygon base) {
        boolean isBin() { return id.startsWith("bin_"); }

        boolean inFrontOf(float footX, float footY) {
            Rectangle bounds = base.getBoundingRectangle();
            float column = Math.max(bounds.x, Math.min(footX, bounds.x + bounds.width));
            float[] vertices = base.getTransformedVertices();
            float front = Float.POSITIVE_INFINITY;
            for (int i = 0, j = vertices.length - 2; i < vertices.length; j = i, i += 2) {
                float a = vertices[j], b = vertices[i];
                if (column < Math.min(a, b) || column > Math.max(a, b)) continue;
                float ay = vertices[j + 1], by = vertices[i + 1];
                float edgeY = a == b ? Math.min(ay, by) : ay + (column - a) / (b - a) * (by - ay);
                front = Math.min(front, edgeY);
            }
            return footY > front;
        }
    }
    record Flower(String id, Rectangle bounds, float x, float y) { }

    record SceneBottle(String id, int sourceX, int sourceY, int sourceWidth, int sourceHeight,
                       float x, float y, float width, float height, StorageKey pickup) {
        boolean inFrontOf(float footY) {
            return footY > y;
        }
    }

    record Occluder(String id, float x, float y, float endX, float endY, float[] vertices, List<float[]> pieces) {
        boolean inFrontOf(float footY) {
            return footY > y;
        }
        boolean inFrontOf(float footX, float footY) {
            if (x == endX) return inFrontOf(footY);
            float t = Math.max(0f, Math.min(1f, (footX - x) / (endX - x)));
            return footY > y + t * (endY - y);
        }
    }

    record Interaction(String id, String type, float x, float y, float radius) {
        boolean inRange(float playerX, float playerY) {
            float dx = playerX - x, dy = playerY - y;
            return dx * dx + dy * dy <= radius * radius;
        }
    }
}
