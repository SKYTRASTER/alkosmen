package alkosmen.gdx;

import alkosmen.gdx.render.IllustrationTexture;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

/** Первое появление гнома. Все времена отсчитываются от начала звуковой дорожки. */
final class FirstDrinkScene implements Disposable {
    private static final float END = 6.1f;
    private final Texture sheet = IllustrationTexture.load("alkosmen/ui/alkosmen/first_drink.png");
    private final TextureRegion[][] poses = TextureRegion.split(sheet, 384, 512);
    private final BurpEffect burp = new BurpEffect();
    private final Sound sound = Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/zuevka/first_drink.ogg"));
    private float time = -1f;

    void start() {
        time = 0f;
        sound.play();
    }

    boolean active() { return time >= 0f; }

    void update(float delta, boolean skip) {
        time += delta;
        if (skip || time >= END) {
            sound.stop();
            time = -1f;
        }
    }

    float closeUp() {
        return smooth(time / .85f) * smooth((END - time) / .86f);
    }

    float reveal() {
        return smooth((time - 4.07f) / .72f);
    }

    private static float smooth(float t) {
        return Interpolation.smooth.apply(MathUtils.clamp(t, 0f, 1f));
    }

    // Взял бутылку, открыл, сделал два глотка и убрал обратно в рюкзак.
    private static final float[] START = {
        .32f, .49f, .63f, 1.08f, 1.31f, 1.46f, 1.57f, 1.67f, 1.92f, 2.08f,
        2.32f, 2.41f, 2.50f, 2.59f, 2.68f, 2.77f, 2.88f, BurpEffect.START
    };
    private static final int[] POSE = {0, 1, 2, 3, 4, 5, 6, 7, 6, 7, 6, 5, 4, 3, 2, 1, 0, -1};

    void drawHero(SpriteBatch batch, AlkosmenPlayer hero) {
        int pose = -1;
        for (int i = 0; i < START.length && time >= START[i]; i++) pose = POSE[i];
        if (pose < 0) {
            if (time >= BurpEffect.START) burp.draw(batch, hero, time);
            else hero.render(batch);
            return;
        }
        // Общая точка опоры ботинок. Бутылка меняет ширину силуэта, но ноги стоят на месте.
        float scale = hero.visibleHeight() / 490f;
        batch.draw(poses[pose / 4][pose % 4], hero.x() - 188 * scale, hero.y() - 16 * scale,
            384 * scale, 512 * scale);
    }

    @Override public void dispose() {
        sound.dispose();
        burp.dispose();
        sheet.dispose();
    }
}
