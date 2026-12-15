package alkosmen.gdx;

import alkosmen.gdx.render.IllustrationTexture;
import alkosmen.gdx.ui.ObjectiveHud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

/** Первая половина вступления — воспоминание, вторая — сегодняшний двор. */
final class ZuevkaIntro implements Disposable {
    private static final String[] CAPTIONS = {
        "Я родился в Зуевке. Вон в том доме, под номером тринадцать.",
        "В тот день я впервые поехал на велике без рук.",
        "До сих пор помню, какой доской в заборе я затормозил.",
        "А что вчера было — хоть убей, не помню."
    };
    private static final float LINE_TIME = 3.6f;
    private static final float CUT = 2 * LINE_TIME;
    private static final float END = CAPTIONS.length * LINE_TIME;
    private final Texture photo = IllustrationTexture.load("alkosmen/ui/menu/zuevka_childhood.png");
    private final BitmapFont font = ObjectiveHud.createRussianFont(39);
    private final Rectangle skip = new Rectangle(1430, 857, 210, 56);
    private final Vector2 pointer = new Vector2();
    private final Music music;
    private final float menuVolume;
    private float time;
    private boolean loaded;
    private boolean skipping;

    ZuevkaIntro(Music music) {
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        this.music = music;
        menuVolume = music == null ? 0 : music.getVolume();
        if (music != null) {
            music.stop();
            music.setVolume(.45f);
            music.play();
        }
    }

    boolean loaded() {
        return loaded;
    }

    boolean render(ZuevkaSectorGame game, Viewport viewport, SpriteBatch batch, ShapeRenderer shapes) {
        viewport.unproject(pointer.set(Gdx.input.getX(), Gdx.input.getY()));
        boolean hover = skip.contains(pointer);
        skipping |= Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)
            || (hover && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT));
        float delta = Math.min(.1f, Gdx.graphics.getDeltaTime());
        if (!loaded && time > 0) {
            long deadline = System.nanoTime() + 6_000_000L;
            do {
                loaded = game.loadStep();
            } while (!loaded && System.nanoTime() < deadline);
            if (loaded) game.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        }
        time += delta;
        if (!loaded) time = Math.min(time, CUT - 1f);
        if (loaded && (skipping || time >= END)) return true;
        // Уводим инструментальное вступление в тишину до удара барабанов на 9,6 с.
        if (music != null) {
            float elapsed = Math.max(time, music.getPosition());
            music.setVolume(.45f * MathUtils.clamp((9.5f - elapsed) / 2.3f, 0, 1));
        }

        boolean memory = time < CUT;
        if (memory) {
            Gdx.gl.glClearColor(0, 0, 0, 1);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        } else {
            game.drawIntro(Interpolation.smooth.apply((time - CUT) / (END - CUT)), delta);
        }
        viewport.apply();
        var projection = viewport.getCamera().combined;
        batch.setProjectionMatrix(projection);
        shapes.setProjectionMatrix(projection);
        float w = viewport.getWorldWidth(), h = viewport.getWorldHeight();
        if (memory) {
            float zoom = .028f * time / CUT;
            batch.begin();
            batch.setColor(Color.WHITE);
            batch.draw(photo, -w * zoom / 2, -h * zoom / 2, w * (1 + zoom), h * (1 + zoom));
            batch.end();
        }

        float fade = MathUtils.clamp((END - time) / .55f, 0, 1);
        float darkness = 1 - Math.min(1, Math.min(time, Math.abs(time - CUT)) / .65f);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0, 0, 0, darkness);
        shapes.rect(0, 0, w, h);
        shapes.setColor(.04f, .025f, .02f, .88f * fade);
        shapes.rect(0, 0, w, 105);
        shapes.setColor(.04f, .025f, .02f, (hover ? .95f : .63f) * fade);
        shapes.rect(skip.x, skip.y, skip.width, skip.height);
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
        int line = (int) (time / LINE_TIME);
        float within = time % LINE_TIME;
        float alpha = Math.min(1, Math.min(within, LINE_TIME - within) / .35f);
        batch.begin();
        font.setColor(1f, .92f, .78f, alpha);
        font.draw(batch, CAPTIONS[line], 0, 68, w, Align.center, false);
        font.getData().setScale(.7f);
        font.setColor(1f, hover ? .82f : .93f, hover ? .46f : .81f, fade);
        font.draw(batch, skipping ? "Загрузка..." : "Пропустить", skip.x, skip.y + 39, skip.width, Align.center, false);
        font.getData().setScale(1);
        batch.end();
        return false;
    }

    @Override public void dispose() {
        if (music != null) {
            music.stop();
            music.setVolume(menuVolume);
        }
        photo.dispose();
        font.dispose();
    }
}
