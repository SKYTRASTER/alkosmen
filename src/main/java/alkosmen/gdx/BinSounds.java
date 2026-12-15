package alkosmen.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import java.util.Map;

/** У каждого бака свой голос в «Трёх тенорах». */
final class BinSounds implements Disposable {
    private final Map<String, Sound> hits = Map.of(
        "bin_west", load("bin_west"),
        "bin_east", load("bin_east"),
        "bin_middle", load("bin_middle")
    );
    private final Sound lid = load("bin_search");
    private final Sound dogBark = load("dog_bark");

    private static Sound load(String name) {
        return Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/zuevka/" + name + ".ogg"));
    }

    void search() {
        lid.stop();
        lid.play(.4f);
    }

    void hit(String id, boolean completed) {
        Sound hit = hits.getOrDefault(id, lid);
        hit.stop();
        hit.play(.8f);
        if (completed) dogBark.play(.55f);
    }

    void stop() {
        hits.values().forEach(Sound::stop);
        lid.stop();
        dogBark.stop();
    }

    @Override public void dispose() {
        hits.values().forEach(Sound::dispose);
        lid.dispose();
        dogBark.dispose();
    }
}
