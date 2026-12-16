package alkosmen.gdx;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Rectangle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/** Finds a collision-safe route, or the nearest reachable point to a blocked click. */
final class ZuevkaPathfinder {
    private static final int STEP = 10;

    static List<Vector2> find(ZuevkaSectorMap map, float startX, float startY, float targetX, float targetY) {
        return find(map.width, map.height, map::blocks, startX, startY, targetX, targetY);
    }

    static List<Vector2> find(float mapWidth, float mapHeight, Predicate<Rectangle> blocked,
                              float startX, float startY, float targetX, float targetY) {
        Rectangle feet = AlkosmenPlayer.footprint(startX, startY);
        if (clear(blocked, feet, startX, startY, targetX, targetY)) {
            return List.of(new Vector2(targetX, targetY));
        }
        int width = (int) (mapWidth / STEP) + 1, height = (int) (mapHeight / STEP) + 1;
        int targetGridX = Math.round(targetX / STEP), targetGridY = Math.round(targetY / STEP);
        int startGridX = Math.round(startX / STEP), startGridY = Math.round(startY / STEP);
        int start = -1;
        float startDistance = Float.POSITIVE_INFINITY;
        for (int y = Math.max(0, startGridY - 2); y <= Math.min(height - 1, startGridY + 2); y++) {
            for (int x = Math.max(0, startGridX - 2); x <= Math.min(width - 1, startGridX + 2); x++) {
                float distance = Vector2.dst2(startX, startY, x * STEP, y * STEP);
                if (distance < startDistance && clear(blocked, feet, startX, startY, x * STEP, y * STEP)) {
                    start = y * width + x;
                    startDistance = distance;
                }
            }
        }
        if (start < 0) return List.of();
        int[] previous = new int[width * height];
        java.util.Arrays.fill(previous, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(start);
        previous[start] = start;
        int best = start;
        float bestDistance = Float.POSITIVE_INFINITY;
        int[] dx = {1, -1, 0, 0}, dy = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            int current = queue.removeFirst(), x = current % width, y = current / width;
            float distance = Vector2.dst2(x * STEP, y * STEP, targetX, targetY);
            if (distance < bestDistance) { bestDistance = distance; best = current; }
            if (x == targetGridX && y == targetGridY) break;
            for (int i = 0; i < 4; i++) {
                int nx = x + dx[i], ny = y + dy[i];
                if (nx < 0 || ny < 0 || nx >= width || ny >= height) continue;
                int next = ny * width + nx;
                if (previous[next] != -1 || !clear(blocked, feet, x * STEP, y * STEP, nx * STEP, ny * STEP)) continue;
                previous[next] = current;
                queue.addLast(next);
            }
        }
        List<Vector2> raw = new ArrayList<>();
        for (int at = best; ; at = previous[at]) {
            raw.add(new Vector2(at % width * STEP, at / width * STEP));
            if (at == start) break;
        }
        Collections.reverse(raw);
        if (clear(blocked, feet, best % width * STEP, best / width * STEP, targetX, targetY)) {
            raw.add(new Vector2(targetX, targetY));
        }
        List<Vector2> route = new ArrayList<>();
        float x = startX, y = startY;
        for (int i = 0; i < raw.size();) {
            int furthest = i;
            for (int j = raw.size() - 1; j > i; j--) {
                if (clear(blocked, feet, x, y, raw.get(j).x, raw.get(j).y)) { furthest = j; break; }
            }
            Vector2 point = raw.get(furthest);
            route.add(point);
            x = point.x; y = point.y;
            i = furthest + 1;
        }
        return route;
    }

    private static boolean clear(Predicate<Rectangle> blocked, Rectangle feet, float x1, float y1, float x2, float y2) {
        // Диагональ при сглаживании пути может зацепить угол калитки между узлами.
        float spacing = x1 == x2 || y1 == y2 ? 4f : 1f;
        int samples = Math.max(1, (int) Math.ceil(Vector2.dst(x1, y1, x2, y2) / spacing));
        for (int i = 0; i <= samples; i++) {
            float t = (float) i / samples;
            feet.setCenter(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t);
            if (blocked.test(feet)) return false;
        }
        return true;
    }
}
