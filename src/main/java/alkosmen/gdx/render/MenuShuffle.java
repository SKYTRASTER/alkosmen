package alkosmen.gdx.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

import static com.badlogic.gdx.math.MathUtils.*;

/** Шаффл в меню. Координаты суставов указаны относительно пола между ногами. */
public final class MenuShuffle implements Disposable {
    private final Texture sheet = IllustrationTexture.load("alkosmen/ui/menu/alkosmen_shuffle.png");
    private final Texture light = softLight();
    private final Matrix4 placement = new Matrix4();
    private final Matrix4 original = new Matrix4();

    // Точки крепления заданы в пикселях исходного атласа от верхнего левого угла.
    private final Part head = part(8, 0, 535, 485, 284, 423);
    private final Part shirt = part(550, 0, 475, 490, 775, 417);
    private final Part sleeve = part(1125, 0, 285, 488, 1271, 120);
    private final Part fist = part(145, 495, 235, 529, 275, 570);
    private final Part shorts = part(585, 504, 330, 520, 757, 587);
    private final Part shin = part(1110, 495, 242, 260, 1241, 572);
    private final Part boot = part(1100, 731, 375, 293, 1220, 753);

    private record Part(TextureRegion region, float ox, float oy) {
        void draw(SpriteBatch batch, float x, float y, float sx, float sy, float angle) {
            batch.draw(region, x - ox, y - oy, ox, oy, region.getRegionWidth(), region.getRegionHeight(), sx, sy, angle);
        }
    }

    private Part part(int x, int y, int w, int h, int px, int py) {
        return new Part(new TextureRegion(sheet, x, y, w, h), px - x, y + h - py);
    }

    // Два шага со скольжением, скрестный шаг, повторный выпад и акцент с махом.
    // Доля, таз X/Y, наклон, колено X/Y и высота подошвы у поднятой ноги,
    // смещение опорной ноги, высота прыжка, углы плеча и предплечья с обеих сторон.
    private static final float[][] KEYS = {
        {0,    0,     184,  3,  56, 103,   0, -82,  0,  36,  78,   28,   5},
        {.16f, -9,    172,  0,  60,  98,   4, -61,  0,  28,  39,   31,  -8},
        {.43f,-20,    191, -5,  54, 167,  69, -26,  0,  18,   3,   49,  86},
        {.64f,-12,    211, -8,  63, 188,  82, -18, 15,  30, -14,   58, 151},
        {.80f, -4,    213, -6,  64, 154,  42, -41, 22,  35, -11,   48, 132},
        {1,     0,    184, -3,  56, 103,   0, -82,  0,  28,   5,   36,  78}
    };

    private final float[] pose = new float[KEYS[0].length];
    // «Последняя электричка» — четыре такта вступления и 18 тактов с барабанами.
    private static final float STEP = 60f / 100;
    private static final float DROP = 16 * STEP;
    private static final float OUTRO = DROP + 72 * STEP;
    private static final float[] IDLE = {0, 0, 191, 0, 44, 104, 0, -49, 0, 17, -4, 17, -4};

    private void sample(float phase) {
        int i = 0;
        while (phase > KEYS[i + 1][0]) i++;
        float[] a = KEYS[i], b = KEYS[i + 1];
        float t = (phase - a[0]) / (b[0] - a[0]);
        float blend = t * t * (3 - 2 * t);
        for (int j = 1; j < pose.length; j++) pose[j] = lerp(a[j], b[j], blend);
    }

    public void draw(SpriteBatch batch, float cx, float floor, float scale, float songTime, float idleTime) {
        original.set(batch.getTransformMatrix());
        batch.setTransformMatrix(placement.setToTranslation(cx, floor, 0).scale(scale, scale, 1));
        boolean dancing = songTime >= DROP && songTime < OUTRO;
        float beat = dancing ? (songTime - DROP) / STEP % 8 : 0;
        int step = (int) beat;
        float phase = beat - step;
        if (dancing) {
            sample(phase);
        } else {
            System.arraycopy(IDLE, 0, pose, 0, pose.length);
            pose[2] += 2 * sin(idleTime * 2.4f);
            pose[3] = 1.5f * sin(idleTime * 1.7f);
        }
        int side = step % 2 == 0 ? 1 : -1;
        float lift = pose[6] / 82f;
        float accent = step == 3 || step == 7 ? lift : 0f;
        float cross = step == 2 || step == 6 ? lift : 0f;
        float lean = pose[3] * side + side * accent * 16;
        float x = 102 * sinDeg(beat * 45);
        float hip = x + side * pose[1];
        float y = pose[2];
        float planted = x + side * pose[7];
        float kicking = dancing ? x + side * (82 - 65 * lift + 128 * accent - 27 * cross) : 49;
        float splash = dancing ? Math.max(0, 1 - phase * 3.5f) : 0;
        batch.begin();
        batch.setColor(.025f, .01f, .04f, .85f);
        batch.draw(light, hip - 160, -26, 320, 52);
        batch.setColor(.88f, .85f, .85f, 1f);
        leg(batch, -side, hip, y, dancing ? x - side * (56 - 34 * lift) : -44, 103 + pose[8],
            planted, pose[8], -side * 8 * lift);
        leg(batch, side, hip, y, x + side * (pose[4] + 23 * accent - 26 * cross), pose[5],
            kicking, pose[6] + 54 * accent, side * (39 * accent - lift * 9));
        if (splash > 0) {
            splash(batch, planted, -side, splash);
            splash(batch, kicking, side, splash);
            batch.setColor(.88f, .85f, .85f, 1f);
        }

        float shoulderX = hip - 117 * sinDeg(lean);
        float shoulderY = y + 117 * cosDeg(lean);
        arm(batch, side, shoulderX, shoulderY, lean, pose[9] + 30 * accent, pose[10] + 60 * cross, false);
        arm(batch, -side, shoulderX, shoulderY, lean, pose[11] + 25 * accent, pose[12] + 38 * accent, false);
        shirt.draw(batch, hip, y, .38f, .37f, lean);
        head.draw(batch, hip - 130 * sinDeg(lean), y + 130 * cosDeg(lean) - 5 * cosDeg(beat * 360),
            .305f, .305f, lean * .7f + 6 * sinDeg(beat * 180 + 55));
        arm(batch, side, shoulderX, shoulderY, lean, pose[9] + 30 * accent, pose[10] + 60 * cross, true);
        arm(batch, -side, shoulderX, shoulderY, lean, pose[11] + 25 * accent, pose[12] + 38 * accent, true);
        batch.setColor(Color.WHITE);
        batch.end();
        batch.setTransformMatrix(original);
    }

    private void arm(SpriteBatch batch, int side, float x, float y, float lean,
                     float upper, float lower, boolean front) {
        float a = lean + side * upper;
        float sx = x + 53 * side * cosDeg(lean), sy = y + 53 * side * sinDeg(lean);
        float ex = sx + 78 * sinDeg(a), ey = sy - 78 * cosDeg(a);
        if (!front) sleeve.draw(batch, sx, sy, side * .31f, .272f, a + side * 2);
        else fist.draw(batch, ex, ey, side * .28f, .213f, lean + side * (lower + 2));
    }

    private void leg(SpriteBatch batch, int side, float hip, float y, float kx, float ky,
                     float ax, float ground, float tilt) {
        float hx = hip + 31 * side;
        float ay = ground + 62;
        float shinAngle = atan2Deg(ax - kx, ky - ay);
        shin.draw(batch, kx, ky, side * .34f, distance(kx, ky, ax, ay) / 181, shinAngle + side * 6);
        float angle = atan2Deg(kx - hx, y - ky);
        shorts.draw(batch, hx, y, side * .283f, distance(hx, y, kx, ky) / 338, angle + side * 6);
        boot.draw(batch, ax, ay, side * .277f, .245f, tilt);
    }

    private void splash(SpriteBatch batch, float x, int side, float strength) {
        batch.setColor(.83f, .87f, .9f, .8f * strength);
        for (int i = 0; i < 7; i++) {
            float dx = 40 + (1 - strength) * (18 + 7 * i);
            float dy = strength * (1 - strength) * (38 + (i * 43) % 70);
            batch.draw(light, x + side * dx, dy, 7, 10);
        }
    }

    private static float distance(float x, float y, float x2, float y2) {
        return (float)Math.hypot(x - x2, y - y2);
    }

    private static Texture softLight() {
        Pixmap p = new Pixmap(128, 128, Pixmap.Format.RGBA8888);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
            float t = Math.max(0, 1 - distance(x, y, 64, 64) / 64);
            p.drawPixel(x, y, Color.rgba8888(1, 1, 1, t * t * (3 - 2 * t)));
        }
        Texture texture = IllustrationTexture.load(p);
        p.dispose();
        return texture;
    }

    @Override public void dispose() {
        light.dispose();
        sheet.dispose();
    }
}
