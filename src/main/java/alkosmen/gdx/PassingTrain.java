package alkosmen.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

/** Звук колёс и дрожь подъезда используют одни часы воспроизведения. */
final class PassingTrain implements Disposable {
    // Громкость низких частот до 290 Гц в freight_train.ogg, по четверти секунды, в процентах от пика.
    private static final int[] LEVEL = {
        0, 1, 4, 5, 8, 11, 13, 16, 14, 15, 20, 20, 21, 22, 26, 27, 38, 42, 66, 69,
        84, 92, 95, 96, 95, 90, 95, 100, 90, 81, 72, 64, 66, 60, 54, 52, 43, 40, 40, 34,
        33, 31, 35, 38, 29, 45, 44, 57, 46, 46, 39, 44, 49, 37, 33, 27, 25, 21, 18, 17,
        13, 15, 12, 13, 15, 10, 9, 7, 6, 4, 2, 1, 1, 0, 0, 0, 0
    };
    private final Music wheels = Gdx.audio.newMusic(Gdx.files.internal("alkosmen/sounds/zuevka/freight_train.ogg"));
    private final Matrix4 projection = new Matrix4();

    void pass() {
        if (!wheels.isPlaying()) wheels.play();
    }

    static float strength(float seconds) {
        float sample = seconds * 4;
        int i = (int) sample;
        if (sample < 0 || i >= LEVEL.length - 1) return 0;
        return MathUtils.lerp(LEVEL[i], LEVEL[i + 1], sample - i) / 100f;
    }

    Matrix4 worldProjection(Matrix4 camera, boolean hall, boolean quiet) {
        if (!wheels.isPlaying()) return camera;
        float t = wheels.getPosition();
        // Движение слева направо уже есть в стереозаписи.
        wheels.setVolume(quiet ? .12f : .31f);
        if (!hall) return camera;
        float amount = strength(t);
        float x = .58f * MathUtils.sin(37f * t) + .24f * MathUtils.sin(69f * t);
        float y = .95f * MathUtils.sin(54f * t) + .45f * MathUtils.sin(83f * t);
        return projection.set(camera).translate(amount * x, amount * y, 0);
    }

    void stop() { wheels.stop(); }
    @Override public void dispose() { wheels.dispose(); }
}
