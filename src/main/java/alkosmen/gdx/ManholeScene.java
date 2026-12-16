package alkosmen.gdx;

import alkosmen.gdx.render.IllustrationTexture;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

/** После третьего стука крышка отъезжает, затем из люка высовывается сердитый мужик. */
final class ManholeScene implements Disposable {
    private static final float REPLY_AT = .5f;
    private final Texture man = IllustrationTexture.load("alkosmen/ui/npc/manhole_man.png");
    private final Sound knock = Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/zuevka/manhole_knock.wav"));
    private final Sound voice = Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/zuevka/manhole_voice.ogg"));
    private float time;

    void knock() {
        knock.play(.8f, MathUtils.random(.96f, 1.04f), 0f);
    }

    void update(float delta, boolean speaking) {
        float previous = time;
        time = MathUtils.clamp(time + (speaking ? delta : -delta * 1.5f), 0f, .65f);
        if (previous < REPLY_AT && time >= REPLY_AT) voice.play();
        if (!speaking && previous > 0f) voice.stop();
    }

    boolean visible() {
        return time > 0f;
    }

    boolean opening() {
        return visible() && time < REPLY_AT;
    }

    private float rise() {
        return Interpolation.smooth.apply(MathUtils.clamp((time - .3f) / .35f, 0f, 1f));
    }

    void draw(SpriteBatch batch, Texture lid, float x, float y, float width, float height) {
        float slide = Interpolation.smooth.apply(Math.min(1f, time / .32f));
        // Оставляем чугунный обод и затемняем внутреннюю часть проёма.
        batch.draw(lid, x, y, width, height);
        batch.setColor(.06f, .05f, .06f, 1f);
        batch.draw(lid, x + width * .045f, y + height * .11f, width * .91f, height * .84f);
        batch.setColor(Color.WHITE);
        batch.draw(lid, x + width * .86f * slide, y + height * .17f * slide, width, height);

        float fraction = rise();
        if (fraction <= 0f) return;
        // Открываем спрайт от шапки до пальцев, сохраняя пропорции при подъёме.
        float w = width * .69f;
        float h = w * man.getHeight() / man.getWidth();
        float edge = y + height * (.20f - .16f * fraction);
        batch.draw(man, x + (width - w) / 2f, edge, w, h * fraction, 0f, fraction, 1f, 0f);
    }

    void drawPortrait(SpriteBatch batch, float x, float y) {
        float alpha = rise();
        batch.setColor(1f, 1f, 1f, alpha);
        batch.draw(man, x, y - 14f * (1f - alpha), 160f, 160f * man.getHeight() / man.getWidth());
        batch.setColor(Color.WHITE);
    }

    @Override public void dispose() {
        man.dispose();
        knock.dispose();
        voice.dispose();
    }
}
