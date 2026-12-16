package alkosmen.gdx;

import alkosmen.gdx.render.IllustrationTexture;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;

/** Нижний ряд атласа — две позы поглаживания вместе с героем. */
final class HallCat implements Disposable {
    private static final float REACH = .24f, STROKE = 3.2f;
    private final Texture sheet = IllustrationTexture.load("alkosmen/ui/npc/hall_cat.png");
    private final TextureRegion[][] poses = TextureRegion.split(sheet, 627, 627);
    private final Sound purr = Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/zuevka/cat_purr.ogg"));
    private final Sound[] meows = new Sound[3];
    private int nextMeow;
    private float meowCooldown;
    final Rectangle bounds = new Rectangle();
    private final Rectangle paws = new Rectangle();
    private float time = -1;

    HallCat() {
        for (int i = 0; i < meows.length; i++) {
            meows[i] = Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/zuevka/cat_meow_" + i + ".ogg"));
        }
    }

    void place(Rectangle area) {
        bounds.set(area);
        paws.set(bounds.x + 8, y() - 6, bounds.width - 16, 14);
    }

    float x() { return bounds.x + bounds.width / 2; }
    float y() { return bounds.y; }
    float approachX() { return x() - 60; }
    boolean petting() { return time >= 0; }

    boolean blocks(Rectangle feet) {
        return feet.overlaps(paws);
    }

    void call() {
        if (meowCooldown > 0 || petting()) return;
        meows[nextMeow].play(.43f);
        nextMeow = (nextMeow + 1) % meows.length;
        meowCooldown = 1.2f;
    }

    void pet() {
        if (!petting()) time = 0;
    }

    void update(float delta) {
        meowCooldown = Math.max(0, meowCooldown - delta);
        if (!petting()) return;
        float previous = time;
        time += delta;
        if (previous < REACH && time >= REACH) purr.play(.72f);
        if (time >= REACH * 2 + STROKE) time = -1;
    }

    void stop() {
        if (petting()) purr.stop();
        if (meowCooldown > 0) for (Sound meow : meows) meow.stop();
        meowCooldown = 0;
        time = -1;
    }

    void draw(SpriteBatch batch) {
        // Позиции белых лап в каждой ячейке. При смене позы кот остаётся на той же половице.
        if (!petting()) {
            drawPose(batch, poses[0][0], 280, 597, 66);
        } else if (time < REACH || time >= REACH + STROKE) {
            drawPose(batch, poses[0][1], 453, 599, 121);
        } else {
            int pose = (int) ((time - REACH) / .4f) % 2;
            drawPose(batch, poses[1][pose], pose == 0 ? 470 : 463, 605, 114);
        }
    }

    private void drawPose(SpriteBatch batch, TextureRegion pose, float pawX, float pawY, float size) {
        float scale = size / pose.getRegionWidth();
        batch.draw(pose, x() - pawX * scale, y() - (pose.getRegionHeight() - pawY) * scale, size, size);
    }

    @Override public void dispose() {
        for (Sound meow : meows) meow.dispose();
        purr.dispose();
        sheet.dispose();
    }
}
