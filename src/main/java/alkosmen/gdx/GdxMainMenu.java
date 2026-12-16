package alkosmen.gdx;

import alkosmen.gdx.render.IllustrationTexture;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.viewport.Viewport;

import java.util.function.BooleanSupplier;

public final class GdxMainMenu implements Disposable {
    private final Stage stage;
    private final BitmapFont font = createFont();
    private final Texture plate = IllustrationTexture.load("alkosmen/ui/menu/zuevka_button.png");
    private final Group home = new Group();
    private final Group settings = new Group();
    private final Group confirm = new Group();
    private final TextButton start;
    private final TextButton newGame;
    private final TextButton save;
    private final Group options = new Group();
    private float savedTime;
    private final Label error;
    private int windowWidth, windowHeight;

    public GdxMainMenu(Viewport viewport, Runnable onNew, Runnable onContinue, Runnable onSceneTests,
                       BooleanSupplier toggleMusic, BooleanSupplier onSave, Runnable onExit) {
        stage = new Stage(viewport);
        stage.addActor(home);
        stage.addActor(settings);
        stage.addActor(confirm);
        settings.setVisible(false);
        confirm.setVisible(false);

        var primary = style(true);
        var secondary = style(false);
        start = button(home, "ПРОДОЛЖИТЬ", 0, primary, onContinue);
        newGame = button(home, "НОВАЯ ИГРА", 1, secondary, () -> {
            if (start.isVisible()) showGroup(confirm);
            else onNew.run();
        });
        save = button(home, "СОХРАНИТЬ", 2, secondary, null);
        save.setVisible(false);
        home.addActor(options);
        button(options, "НАСТРОЙКИ", 2, secondary, () -> showGroup(settings));
        button(options, "ВЫХОД", 3, secondary, onExit);
        start.setVisible(false);
        newGame.setStyle(primary);
        home.setY(104f);

        var warning = new Label("ТЕКУЩИЙ ПРОГРЕСС\nБУДЕТ ПОТЕРЯН", new Label.LabelStyle(font, Color.valueOf("ffdb9c")));
        warning.setFontScale(.74f);
        warning.setAlignment(Align.center);
        warning.setBounds(148, 477, 430, 90);
        confirm.addActor(warning);
        // Повторный клик на месте «Новой игры» не должен стереть прохождение.
        button(confirm, "ОТМЕНА", 1, primary, () -> showGroup(home));
        button(confirm, "НАЧАТЬ ЗАНОВО", 2, secondary, () -> {
            showGroup(home);
            onNew.run();
        });
        error = new Label("", new Label.LabelStyle(font, Color.valueOf("ffb29c")));
        error.setFontScale(.62f);
        error.setAlignment(Align.center);
        error.setBounds(70, 96, 586, 66);
        home.addActor(error);
        onClick(save, () -> {
            boolean ok = onSave.getAsBoolean();
            save.setText(ok ? "СОХРАНЕНО" : "СОХРАНИТЬ");
            savedTime = 2f;
            showError(ok ? "" : "НЕ УДАЛОСЬ СОХРАНИТЬ ИГРУ");
        });

        TextButton music = button(settings, "МУЗЫКА   ВКЛ", 0, secondary, null);
        onClick(music, () -> music.setText(toggleMusic.getAsBoolean() ? "МУЗЫКА   ВКЛ" : "МУЗЫКА   ВЫКЛ"));
        TextButton screen = button(settings, "НА ВЕСЬ ЭКРАН", 1, secondary, null);
        onClick(screen, () -> {
            if (Gdx.graphics.isFullscreen()) {
                Gdx.graphics.setWindowedMode(windowWidth, windowHeight);
            } else {
                windowWidth = Gdx.graphics.getWidth();
                windowHeight = Gdx.graphics.getHeight();
                Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
            }
            screen.setText(Gdx.graphics.isFullscreen() ? "В ОКНЕ" : "НА ВЕСЬ ЭКРАН");
        });
        button(settings, "ТЕСТЫ СЦЕН", 2, secondary, () -> {
            closeSubmenu();
            onSceneTests.run();
        });
        button(settings, "НАЗАД", 3, secondary, this::closeSubmenu);
    }

    private void showGroup(Group group) {
        home.setVisible(group == home);
        settings.setVisible(group == settings);
        confirm.setVisible(group == confirm);
    }

    boolean closeSubmenu() {
        if (home.isVisible()) return false;
        showGroup(home);
        return true;
    }

    void enableContinue() {
        start.setVisible(true);
        home.setY(0);
        newGame.setStyle(style(false));
    }

    void showError(String message) {
        error.setText(message);
    }

    void showPause(boolean saved) {
        save.setVisible(true);
        save.setText("СОХРАНИТЬ");
        options.setY(-104f);
        error.setY(0);
        showError(saved ? "" : "НЕ УДАЛОСЬ СОХРАНИТЬ ИГРУ");
    }

    private TextButton button(Group group, String text, int row, TextButton.TextButtonStyle style, Runnable action) {
        TextButton button = new TextButton(text, style);
        button.setBounds(148f, 477f - row * 104f, 430f, 90f);
        if (action != null) onClick(button, action);
        group.addActor(button);
        return button;
    }

    private static void onClick(TextButton button, Runnable action) {
        button.addListener(new ClickListener() {
            @Override public void clicked(InputEvent event, float x, float y) {
                action.run();
            }
        });
    }

    private TextButton.TextButtonStyle style(boolean primary) {
        var style = new TextButton.TextButtonStyle();
        style.font = font;
        style.fontColor = Color.valueOf(primary ? "ffd694" : "edd9ba");
        style.overFontColor = Color.valueOf("fff4ce");
        // Верхняя и нижняя пятые части PNG — прозрачные поля.
        int margin = plate.getHeight() / 5 - 4;
        var face = new TextureRegionDrawable(new TextureRegion(plate, 0, margin,
            plate.getWidth(), plate.getHeight() - 2 * margin));
        style.up = face.tint(Color.valueOf(primary ? "fff6da" : "c4c6c4"));
        style.over = face;
        style.down = face.tint(Color.valueOf("d4b28b"));
        style.pressedOffsetY = -2f;
        return style;
    }
    public void activate() { Gdx.input.setInputProcessor(stage); }

    public void deactivate() {
        if (Gdx.input.getInputProcessor() == stage) Gdx.input.setInputProcessor(null);
    }

    public void render(float delta) {
        if (savedTime > 0) {
            savedTime -= delta;
            if (savedTime <= 0) save.setText("СОХРАНИТЬ");
        }
        stage.act(delta);
        stage.draw();
    }

    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    private static BitmapFont createFont() {
        for (String path : new String[] {"C:/Windows/Fonts/arialbd.ttf", "C:/Windows/Fonts/segoeuib.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
                "/System/Library/Fonts/Supplemental/Arial Bold.ttf"}) {
            if (!Gdx.files.absolute(path).exists()) continue;
            var generator = new FreeTypeFontGenerator(Gdx.files.absolute(path));
            try {
                var parameter = new FreeTypeFontGenerator.FreeTypeFontParameter();
                parameter.size = 35;
                parameter.characters = " АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ";
                parameter.minFilter = parameter.magFilter = Texture.TextureFilter.Linear;
                return generator.generateFont(parameter);
            } finally {
                generator.dispose();
            }
        }
        return alkosmen.gdx.ui.ObjectiveHud.createRussianFont();
    }

    @Override public void dispose() {
        deactivate();
        stage.dispose();
        font.dispose();
        plate.dispose();
    }
}
