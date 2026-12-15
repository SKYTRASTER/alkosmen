package alkosmen.gdx;

import alkosmen.gdx.render.IllustrationTexture;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

/** Мимика и выдох привязаны к записи first_drink.ogg. */
final class BurpEffect implements Disposable {
    static final float START = 2.99f;
    private final Texture sheet = IllustrationTexture.load("alkosmen/ui/alkosmen/burp.png");
    private final Texture puff = createPuff();

    // Координаты в кадре 443 × 887 от верхнего левого угла.
    private static final int ANCHOR_X = 229, SOLE_Y = 853;
    private record Pose(int left, int lipX, int lipY, float strength) {}
    private static final Pose[] POSES = {
        new Pose(0, 359, 230, .35f), new Pose(443, 357, 210, .52f),
        new Pose(887, 340, 210, .76f), new Pose(1330, 320, 198, 1f)
    };

    private static Pose poseAt(float time) {
        if (time < 3.045f || time >= 3.94f) return POSES[0];
        if (time < 3.12f || time >= 3.88f || (time >= 3.20f && time < 3.26f)) return POSES[1];
        return time >= 3.54f && time < 3.80f ? POSES[3] : POSES[2];
    }

    void draw(SpriteBatch batch, AlkosmenPlayer hero, float time) {
        float scale = hero.visibleHeight() / 838f;
        if (time < 4.01f) {
            Pose pose = poseAt(time);
            batch.draw(sheet, hero.x() - ANCHOR_X * scale, hero.y() - (887 - SOLE_Y) * scale,
                443 * scale, 887 * scale, pose.left, 0, 443, 887, false, false);
        } else {
            hero.render(batch);
        }
        // У каждой порции облака своя точка вылета, чтобы движение головы не тянуло дым за собой.
        if (time < 3.05f || time > 4.5f) return;
        for (int i = 0; i < 15; i++) {
            float start = 3.05f + i * .06f;
            float age = (time - start) / .61f;
            if (age <= 0 || age >= 1) continue;
            Pose pose = poseAt(start);
            float size = pose.strength;
            float spread = age * (2 - age);
            float x = hero.x() + scale * (pose.lipX - ANCHOR_X + (320 + 155 * size) * spread);
            float y = hero.y() + scale * (SOLE_Y - pose.lipY + 240 * age * age + 62 * spread * MathUtils.sin(i * 2.4f));
            float r = scale * size * (28 + 153 * spread);
            float alpha = .68f * (1 - Interpolation.smooth.apply(age));
            batch.setColor(.19f, .43f, .06f, alpha);
            batch.draw(puff, x - r, y - r, 2 * r, 2 * r);
            batch.setColor(.73f, .96f, .22f, alpha);
            batch.draw(puff, x - .8f * r, y - .48f * r, 1.53f * r, 1.43f * r);
        }
        batch.setColor(Color.WHITE);
    }

    private static Texture createPuff() {
        Pixmap pixels = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
        pixels.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                float radius = (float) Math.hypot(x - 31.5f, y - 31.5f) / 32;
                float alpha = 1 - Interpolation.smooth.apply(Math.min(1, radius));
                pixels.drawPixel(x, y, Color.rgba8888(1, 1, 1, alpha));
            }
        }
        Texture texture = IllustrationTexture.load(pixels);
        pixels.dispose();
        return texture;
    }

    @Override public void dispose() {
        sheet.dispose();
        puff.dispose();
    }
}
