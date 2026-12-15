package alkosmen.gdx;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Одна сетка ткани для бельевой верёвки и флага на указателе. */
final class GnomeShorts {
    private static final int N = 12, ROW = N + 1;
    private static final float STEP = 1f / 60f;
    private final Vector3[] points = new Vector3[ROW * ROW];
    private final Vector3[] previous = new Vector3[points.length];
    private final float[] vertices = new float[N * N * 4 * 5];
    private double clock;
    private boolean raised;

    GnomeShorts() {
        for (int i = 0; i < points.length; i++) {
            points[i] = new Vector3();
            previous[i] = new Vector3();
        }
        reset(false, 0);
    }

    private void reset(boolean onSign, float time) {
        raised = onSign;
        clock = time;
        for (int i = 0; i < points.length; i++) {
            points[i].set((i % ROW) / (float) N, (i / ROW) / (float) N, 0);
            previous[i].set(points[i]);
        }
    }

    private boolean pinned(int i) {
        // Левый угол пояса. На верёвке вторая прищепка держит правый угол чуть выше.
        return i == 3 * ROW + 3 || (!raised && i == 2 * ROW + 9);
    }

    private void step() {
        clock += STEP;
        float time = (float) clock;
        float gust = .65f + .23f * MathUtils.sin(time * 2.3f) + .12f * MathUtils.sin(time * 4.7f);
        for (int i = 0; i < points.length; i++) {
            if (pinned(i)) continue;
            float u = (i % ROW) / (float) N, v = (i / ROW) / (float) N;
            float free = raised ? u + v * .55f : Math.max(0, v - .2f);
            float wave = MathUtils.sin(time * 8 - u * 5 - v * 4);
            float wind = free * gust;
            Vector3 p = points[i], old = previous[i];
            // Шаг Верле с затуханием. Ось Z направлена к камере.
            float ax = (u - p.x) * 55 + wind * (6 + 4 * wave);
            float ay = (v - p.y) * 55 + 1.5f - wind * (3 + 4 * wave);
            float az = -p.z * 48 + wind * (4 + 8 * wave);
            old.set(p.x + .91f * (p.x - old.x) + ax * STEP * STEP,
                p.y + .91f * (p.y - old.y) + ay * STEP * STEP,
                p.z + .91f * (p.z - old.z) + az * STEP * STEP);
            points[i] = old;
            previous[i] = p;
        }
        // Ограничиваем растяжение швов. Ниже развилки штанины свободны друг от друга.
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < points.length; i++) {
                if (i >= ROW) connect(i - ROW, i);
                if (i % ROW != 0 && !(i % ROW == 6 && i / ROW > 7)) connect(i - 1, i);
            }
        }
    }

    private void connect(int a, int b) {
        Vector3 p = points[a], q = points[b];
        float length = p.dst(q);
        if (length < .0001f) return;
        float correction = (1 - 1f / (N * length)) * (pinned(a) || pinned(b) ? 1f : .5f);
        float x = (q.x - p.x) * correction, y = (q.y - p.y) * correction, z = (q.z - p.z) * correction;
        if (!pinned(a)) p.add(x, y, z);
        if (!pinned(b)) q.sub(x, y, z);
    }

    void draw(SpriteBatch batch, Texture fabric, ZuevkaLayout.SceneTile tile, float mapHeight,
              float time, boolean onSign) {
        if (raised != onSign || time - clock > .25f) reset(onSign, time);
        while (clock + STEP <= time) step();

        var b = tile.bounds();
        float cos = MathUtils.cosDeg(tile.rotation()), sin = MathUtils.sinDeg(tile.rotation());
        float angle = raised ? 18 + 7 * MathUtils.sin(time * 2.3f) + 3 * MathUtils.sin(time * 4.7f) : 0;
        float c = MathUtils.cosDeg(angle), s = MathUtils.sinDeg(angle);
        float width = b.width * (raised ? .27f : .42f);
        float height = raised ? width : b.height * .47f;
        for (int i = 0; i < points.length; i++) {
            Vector3 p = points[i];
            float dx = (p.x - .25f) * width, dy = (.25f - p.y + p.z * .32f) * height;
            float x = b.width * (raised ? .52f : .393f) + dx * c - dy * s;
            float y = b.height * (raised ? .41f : .665f) + dx * s + dy * c;
            if (tile.flipX()) x = b.width - x;
            if (tile.flipY()) y = b.height - y;
            float light = MathUtils.clamp(.97f + (points[Math.max(0, i - ROW)].z - p.z) * 2, .79f, 1f);
            float color = Color.toFloatBits(light, light, light, tile.opacity());
            float wx = b.x + x * cos + y * sin, wy = mapHeight - b.y - b.height + y * cos - x * sin;
            int col = i % ROW, row = i / ROW;
            // Общая вершина соседних четырёхугольников SpriteBatch (4 × x, y, цвет, u, v).
            int offset = (row * N + col) * 20;
            if (col < N && row < N) vertex(offset + 5, wx, wy, color, col, row);
            if (col > 0 && row < N) vertex(offset - 10, wx, wy, color, col, row);
            if (col < N && row > 0) vertex(offset - N * 20, wx, wy, color, col, row);
            if (col > 0 && row > 0) vertex(offset - N * 20 - 5, wx, wy, color, col, row);
        }
        batch.draw(fabric, vertices, 0, vertices.length);
    }

    private void vertex(int offset, float x, float y, float color, int col, int row) {
        vertices[offset] = x;
        vertices[offset + 1] = y;
        vertices[offset + 2] = color;
        vertices[offset + 3] = col / (float) N;
        vertices[offset + 4] = row / (float) N;
    }
}
