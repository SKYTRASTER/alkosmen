package alkosmen.gdx;

import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonWriter;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;

/** Один слот Зуевки, независимый от каталога сборки и старой игры на Swing. */
final class ZuevkaSave {
    private static final int VERSION = 1;
    private final Path file;
    private final Json json = new Json(JsonWriter.OutputType.json);
    private String lastWritten;

    static final class State {
        int version;
        float x, y;
        House13.Place place = House13.Place.YARD;
        float indoorX, indoorY;
        boolean gnomeRevealed, mapUnlocked;
        int rubles, bottles, empties;
        boolean houseKey;
        HallQuest.Stage hallQuest = HallQuest.Stage.AVAILABLE;
        HashMap<String, ZuevkaBackpack.Find> bins;
        int completed, knocks, beats;
        boolean active, flagRaised;
        GnomeQuest.Spot[] visited;
    }

    static Path defaultFile() {
        String appData = System.getenv("APPDATA");
        Path dir = appData == null || appData.isBlank()
            ? Path.of(System.getProperty("user.home"), ".alkosmen") : Path.of(appData, "Alkosmen");
        return dir.resolve("zuevka.json");
    }

    ZuevkaSave(Path file) {
        this.file = file.toAbsolutePath();
        json.setTypeName(null);
        json.setUsePrototypes(false);
    }

    boolean exists() {
        return Files.isRegularFile(file);
    }

    State read() throws IOException {
        State state = json.fromJson(State.class, Files.readString(file));
        if (state == null || state.version != VERSION || state.bins == null || state.visited == null
                || !Float.isFinite(state.x) || !Float.isFinite(state.y)
                || state.place == null || state.hallQuest == null
                || !Float.isFinite(state.indoorX) || !Float.isFinite(state.indoorY)) {
            throw new IOException("Повреждённое или несовместимое сохранение Зуевки");
        }
        return state;
    }

    void write(State state, boolean force) throws IOException {
        state.version = VERSION;
        String text = json.toJson(state);
        if (!force && text.equals(lastWritten) && exists()) return;
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "zuevka-", ".tmp");
        try {
            Files.writeString(temp, text);
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            lastWritten = text;
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
