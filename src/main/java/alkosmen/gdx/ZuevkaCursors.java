package alkosmen.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Cursor;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.Disposable;
import java.util.EnumMap;

final class ZuevkaCursors implements Disposable {
    enum Kind { NORMAL, INTERACT, QUEST_NEW, QUEST_TURNIN, DOOR }
    private final EnumMap<Kind, Cursor> cursors = new EnumMap<>(Kind.class);
    private Kind current;

    ZuevkaCursors() {
        for (Kind kind : Kind.values()) {
            String icon = kind == Kind.DOOR ? "normal" : kind.name().toLowerCase(java.util.Locale.ROOT);
            try {
                Pixmap pixels = new Pixmap(Gdx.files.internal("alkosmen/ui/cursors/cursor_" + icon + ".png"));
                try {
                    if (kind == Kind.DOOR) drawDoor(pixels);
                    cursors.put(kind, Gdx.graphics.newCursor(pixels, 3, 3));
                } finally {
                    pixels.dispose();
                }
            } catch (RuntimeException error) {
                Gdx.app.error("Zuevka", "Ошибка загрузки курсора " + kind, error);
            }
        }
        show(Kind.NORMAL);
    }

    // Тот же кончик стрелки, справа — голубая дверь с латунной ручкой.
    private static void drawDoor(Pixmap p) {
        p.setColor(0x170f0aff);
        p.fillRectangle(16, 1, 16, 22);
        p.setColor(0xffce79ff);
        p.fillRectangle(17, 2, 14, 19);
        p.setColor(0x261b17ff);
        p.fillRectangle(19, 4, 10, 17);
        p.setColor(0x65bcd0ff);
        p.fillRectangle(20, 5, 8, 15);
        p.setColor(0x26546bff);
        p.fillRectangle(21, 6, 6, 6);
        p.fillRectangle(21, 14, 6, 5);
        p.setColor(0xffdf69ff);
        p.fillRectangle(25, 12, 3, 3);
        p.fillRectangle(17, 21, 14, 1);
    }

    void show(Kind kind) {
        if (current == kind) return;
        current = kind;
        Cursor cursor = cursors.getOrDefault(kind, cursors.get(Kind.NORMAL));
        if (cursor != null) Gdx.graphics.setCursor(cursor);
        else Gdx.graphics.setSystemCursor(Cursor.SystemCursor.Arrow);
    }

    void reset() {
        current = null;
        Gdx.graphics.setSystemCursor(Cursor.SystemCursor.Arrow);
    }

    @Override public void dispose() {
        reset();
        for (Cursor cursor : cursors.values()) cursor.dispose();
    }
}
