package alkosmen.gdx.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;

/** Иллюстрации и отдельные кадры спрайтов, которые рисуем в разном масштабе. */
public final class IllustrationTexture {
    private IllustrationTexture() {}

    public static Texture load(String path) {
        return filtered(new Texture(Gdx.files.internal(path), true));
    }

    public static Texture load(Pixmap pixels) {
        return filtered(new Texture(pixels, true));
    }

    private static Texture filtered(Texture texture) {
        texture.setFilter(TextureFilter.MipMapLinearLinear, TextureFilter.Linear);
        return texture;
    }
}
