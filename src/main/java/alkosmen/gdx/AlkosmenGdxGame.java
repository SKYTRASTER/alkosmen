package alkosmen.gdx;

import alkosmen.gdx.render.MenuShuffle;
import alkosmen.gdx.render.IllustrationTexture;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import java.io.IOException;
import java.nio.file.Path;

public final class AlkosmenGdxGame extends ApplicationAdapter {
    private static final float WORLD_WIDTH = 1672f;
    private static final float WORLD_HEIGHT = 941f;

    private static final String BACKGROUND = "alkosmen/ui/menu/town_square_dance_bg_v2.png";
    private static final Color MENU_SHADE = new Color(.018f, .022f, .09f, .86f);
    private static final String LOGO = "alkosmen/ui/menu/zuevka_title.png";
    private static final String MUSIC = "alkosmen/sounds/menu/zuevka_rain.ogg";

    private enum Mode {
        MAIN_MENU,
        INTRO,
        PLAYING,
        SCENE_TEST_MENU,
        ACTIVE_SCENE_TEST
    }

    private OrthographicCamera camera;
    private Viewport viewport;
    private SpriteBatch batch;
    private ShapeRenderer shapes;
    private GdxMainMenu mainMenu;
    private SceneTestMenu sceneTestMenu;
    private ApplicationAdapter activeSceneTest;
    private Mode mode = Mode.MAIN_MENU;
    private ZuevkaSectorGame game;
    private ZuevkaIntro intro;
    private final ZuevkaSave saves;
    private Runnable pendingStart;

    public AlkosmenGdxGame() {
        this(ZuevkaSave.defaultFile());
    }

    AlkosmenGdxGame(Path saveFile) {
        saves = new ZuevkaSave(saveFile);
    }

    private Texture background;
    private Texture logo;
    private MenuShuffle shuffle;
    private final Texture[] mozol = new Texture[6];
    private final Texture[] ebobo = new Texture[6];
    private Texture eboboFront;
    private float idleTime;
    private Music music;
    private boolean musicEnabled = true;

    private static final float BACK_X = 32f;
    private static final float BACK_Y = 32f;
    private static final float BACK_W = 285f;
    private static final float BACK_H = 60f;
    private final Vector2 backPointer = new Vector2();
    private BitmapFont backFont;
    private String backText;

    @Override
    public void create() {
        camera = new OrthographicCamera();
        viewport = new FitViewport(WORLD_WIDTH, WORLD_HEIGHT, camera);
        batch = new SpriteBatch();
        shapes = new ShapeRenderer();
        initBackButton();

        background = IllustrationTexture.load(BACKGROUND);
        logo = IllustrationTexture.load(LOGO);
        for (int i = 0; i < mozol.length; i++) {
            mozol[i] = IllustrationTexture.load("alkosmen/ui/mozol/idle/0" + i + ".png");
        }
        for (int i = 0; i < ebobo.length; i++) {
            ebobo[i] = IllustrationTexture.load("alkosmen/ui/ebobo/walk_right/0" + i + ".png");
        }
        eboboFront = IllustrationTexture.load("alkosmen/ui/ebobo/walk_front/00.png");

        shuffle = new MenuShuffle();
        loadMusic();

        mainMenu = new GdxMainMenu(
            viewport,
            () -> pendingStart = this::newGame,
            () -> pendingStart = this::continueGame,
            this::showSceneTests,
            this::toggleMusic,
            () -> game != null && game.save(true),
            Gdx.app::exit
        );

        sceneTestMenu = new SceneTestMenu(
            viewport,
            () -> pendingStart = () -> launchSceneTest(ZuevkaSectorGame.apartmentPreview()),
            () -> launchSceneTest(new NewParkGame()),
            () -> launchSceneTest(new NewParkTileGame()),
            () -> launchSceneTest(new AlkosmenWalkTest()),
            () -> launchSceneTest(new EboboWalkTest()),
            () -> launchSceneTest(new LenyaKultyshevWalkTest()),
            () -> launchSceneTest(new MozolWalkTest()),
            () -> launchSceneTest(new PoliceMaleWalkTest()),
            () -> launchSceneTest(new PoliceFemaleWalkTest()),
            this::showMainMenu
        );

        if (saves.exists()) mainMenu.enableContinue();
        mainMenu.activate();
    }

    private void loadMusic() {
        if (!Gdx.files.internal(MUSIC).exists()) {
            return;
        }

        music = Gdx.audio.newMusic(Gdx.files.internal(MUSIC));
        music.setVolume(0.65f);
        music.setLooping(true);
        music.play();
    }

    @Override
    public void render() {
        if (mode == Mode.INTRO) {
            if (intro.render(game, viewport, batch, shapes)) {
                intro.dispose();
                intro = null;
                mainMenu.enableContinue();
                enterGame();
                game.save(false);
            }
            return;
        }
        if (mode == Mode.PLAYING) {
            game.render();
            return;
        }
        if (mode == Mode.ACTIVE_SCENE_TEST) {
            renderActiveSceneTest();
            return;
        }

        renderMenuBackdrop();

        if (mode == Mode.MAIN_MENU) mainMenu.render(Gdx.graphics.getDeltaTime());
        else sceneTestMenu.render(Gdx.graphics.getDeltaTime());
        // Клик по кнопке запуска не должен задавать герою маршрут.
        if (pendingStart != null) {
            Runnable action = pendingStart;
            pendingStart = null;
            action.run();
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (mode == Mode.SCENE_TEST_MENU) showMainMenu();
            else if (!mainMenu.closeSubmenu()) {
                if (game != null) continueGame();
                else Gdx.app.exit();
            }
        }
    }

    private void renderActiveSceneTest() {
        if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            backPointer.set(Gdx.input.getX(), Gdx.input.getY());
            viewport.unproject(backPointer);
            if (backPointer.x >= BACK_X && backPointer.x <= BACK_X + BACK_W
                && backPointer.y >= BACK_Y && backPointer.y <= BACK_Y + BACK_H) {
                closeSceneTest();
                showMainMenu();
                return;
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            closeSceneTest();
            return;
        }

        if (activeSceneTest != null) {
            activeSceneTest.render();
            renderBackButton();
        }
    }

    private void initBackButton() {
        backText = "Главное меню";
        for (String fontPath : new String[] {"C:/Windows/Fonts/arial.ttf", "C:/Windows/Fonts/segoeui.ttf"}) {
            if (!Gdx.files.absolute(fontPath).exists()) continue;
            FreeTypeFontGenerator generator = new FreeTypeFontGenerator(Gdx.files.absolute(fontPath));
            try {
                FreeTypeFontGenerator.FreeTypeFontParameter settings =
                    new FreeTypeFontGenerator.FreeTypeFontParameter();
                settings.size = 30;
                settings.characters = "Главное меню";
                backFont = generator.generateFont(settings);
            } finally {
                generator.dispose();
            }
            return;
        }
        backFont = new BitmapFont();
        backFont.getData().setScale(2f);
        backText = "Main menu";
    }

    private void renderBackButton() {
        // A screen-space overlay, independent of the test scene's camera.
        viewport.apply();
        camera.update();
        shapes.setProjectionMatrix(camera.combined);
        batch.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.03f, 0.06f, 0.13f, 0.90f);
        shapes.rect(BACK_X, BACK_Y, BACK_W, BACK_H);
        shapes.end();
        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(0.25f, 0.90f, 1f, 1f);
        shapes.rect(BACK_X, BACK_Y, BACK_W, BACK_H);
        shapes.end();
        batch.begin();
        backFont.setColor(Color.WHITE);
        backFont.draw(batch, backText, BACK_X + 18f, BACK_Y + 40f);
        batch.end();
    }

    private void renderMenuBackdrop() {
        idleTime = (idleTime + Math.min(.05f, Gdx.graphics.getDeltaTime())) % 144f;
        Gdx.gl.glClearColor(0.025f, 0.04f, 0.08f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        viewport.apply();
        camera.update();

        batch.setProjectionMatrix(camera.combined);
        shapes.setProjectionMatrix(camera.combined);

        drawBackground();
        drawLocals();
        float songTime = musicEnabled && music != null ? music.getPosition() : 0f;
        shuffle.draw(batch, WORLD_WIDTH * .66f, WORLD_HEIGHT * .19f, .72f, songTime, idleTime);
        drawDrizzle();
        if (mode == Mode.MAIN_MENU) drawLogo();
    }

    private void drawDrizzle() {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Line);
        for (int i = 0; i < 220; i++) {
            float t = (i * .618f + idleTime * (.75f + i % 7 / 8f)) % 1;
            float x = (i * 193 + 180 - t * 168) % WORLD_WIDTH;
            float y = (1 - t) * WORLD_HEIGHT;
            float len = 6 + i % 12;
            shapes.setColor(.76f, .8f, .85f, .06f + (i % 5) * .022f);
            shapes.line(x, y, x + .18f * len, y + len);
        }
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private void drawBackground() {
        batch.begin();
        batch.setColor(Color.WHITE);
        batch.draw(background, 0f, 0f, WORLD_WIDTH, WORLD_HEIGHT);
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.rect(0, 0, WORLD_WIDTH * .55f, WORLD_HEIGHT, MENU_SHADE, Color.CLEAR, Color.CLEAR, MENU_SHADE);
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private void drawLocals() {
        // За семь секунд Ебобо пересекает площадь, потом на секунду оборачивается.
        float cycle = idleTime % 16;
        float elapsed = cycle % 8;
        boolean right = cycle < 8;
        float progress = Math.min(1, elapsed / 7);
        float x = 706 + 700 * (right ? progress : 1 - progress);
        float feet = 337 - (x - 706) * .045f;
        Texture walker = elapsed >= 7 ? eboboFront : ebobo[(int)(elapsed / .12f) % ebobo.length];
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(.07f, .06f, .05f, .5f);
        shapes.ellipse(1516f, 295f, 86f, 13f);
        shapes.ellipse(x - 26f, feet - 3f, 52f, 8f);
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
        Texture frame = mozol[(int)(idleTime / .15f) % mozol.length];
        float h = 156f;
        float w = h * frame.getWidth() / frame.getHeight();
        batch.begin();
        batch.setColor(.83f, .81f, .83f, 1f);
        batch.draw(frame, 1559f + w / 2f, 298f, -w, h);
        float span = 88 * walker.getWidth() / (float)walker.getHeight();
        if (!right && elapsed < 7) span = -span;
        batch.draw(walker, x - span / 2, feet, span, 88);
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void drawLogo() {
        float width = 596f;
        float height = width * logo.getHeight() / (float) logo.getWidth();

        batch.begin();
        batch.setColor(Color.WHITE);
        batch.draw(logo, 65f, WORLD_HEIGHT - 103f - height, width, height);
        batch.end();
    }

    private void showSceneTests() {
        mainMenu.deactivate();
        mode = Mode.SCENE_TEST_MENU;
        sceneTestMenu.activate();
    }

    private void showMainMenu() {
        sceneTestMenu.deactivate();
        mode = Mode.MAIN_MENU;
        mainMenu.activate();
    }

    private void launchSceneTest(ApplicationAdapter test) {
        sceneTestMenu.deactivate();
        Gdx.input.setInputProcessor(null);

        if (music != null && music.isPlaying()) {
            music.pause();
        }

        activeSceneTest = test;
        if (test instanceof ZuevkaSectorGame sector) sector.setMusicEnabled(musicEnabled);
        mode = Mode.ACTIVE_SCENE_TEST;

        try {
            activeSceneTest.create();
            activeSceneTest.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        } catch (RuntimeException exception) {
            Gdx.app.error("SceneTests", "Не удалось запустить тестовую сцену", exception);
            activeSceneTest.dispose();
            activeSceneTest = null;
            mode = Mode.SCENE_TEST_MENU;
            resumeMenuMusic();
            sceneTestMenu.activate();
        }
    }

    private void closeSceneTest() {
        if (activeSceneTest != null) {
            activeSceneTest.dispose();
            activeSceneTest = null;
        }
        mode = Mode.SCENE_TEST_MENU;
        Gdx.input.setInputProcessor(null);
        resumeMenuMusic();
        sceneTestMenu.activate();
    }

    private void resumeMenuMusic() {
        if (musicEnabled && music != null && !music.isPlaying()) {
            music.play();
        }
    }

    private void returnToMenu() {
        mainMenu.showPause(game.save(false));
        showMainMenu();
        resumeMenuMusic();
    }

    private void newGame() {
        mainMenu.deactivate();
        if (music != null) music.stop();
        if (game != null) game.dispose();
        game = new ZuevkaSectorGame(this::returnToMenu, saves);
        intro = new ZuevkaIntro(musicEnabled);
        mode = Mode.INTRO;
    }

    private void continueGame() {
        if (game == null) {
            var loaded = new ZuevkaSectorGame(this::returnToMenu, saves);
            try {
                var state = saves.read();
                loaded.create();
                loaded.restore(state);
                game = loaded;
            } catch (IOException | RuntimeException e) {
                loaded.dispose();
                Gdx.app.error("Zuevka", "Не удалось открыть сохранение", e);
                mainMenu.showError("НЕ УДАЛОСЬ ЗАГРУЗИТЬ СОХРАНЕНИЕ");
                return;
            }
        }
        mainMenu.deactivate();
        if (music != null) music.pause();
        enterGame();
    }

    private void enterGame() {
        game.setMusicEnabled(musicEnabled);
        game.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        mode = Mode.PLAYING;
    }

    private boolean toggleMusic() {
        musicEnabled = !musicEnabled;
        if (musicEnabled) resumeMenuMusic();
        else if (music != null) music.pause();
        return musicEnabled;
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
        if (mode == Mode.PLAYING || (intro != null && intro.loaded())) game.resize(width, height);

        if (mainMenu != null) {
            mainMenu.resize(width, height);
        }
        if (sceneTestMenu != null) {
            sceneTestMenu.resize(width, height);
        }
        if (mode == Mode.ACTIVE_SCENE_TEST && activeSceneTest != null) {
            activeSceneTest.resize(width, height);
        }
    }

    @Override
    public void pause() {
        if (mode == Mode.PLAYING) {
            game.save(false);
            game.pause();
        }
        if (mode == Mode.ACTIVE_SCENE_TEST && activeSceneTest != null) {
            activeSceneTest.pause();
        }
    }

    @Override
    public void resume() {
        if (mode == Mode.PLAYING) game.resume();
        if (mode == Mode.ACTIVE_SCENE_TEST && activeSceneTest != null) {
            activeSceneTest.resume();
        }
    }

    @Override
    public void dispose() {
        if (mode == Mode.PLAYING) game.save(false);
        if (activeSceneTest != null) {
            activeSceneTest.dispose();
            activeSceneTest = null;
        }

        dispose(background);
        for (Texture frame : mozol) dispose(frame);
        for (Texture frame : ebobo) dispose(frame);
        dispose(eboboFront);
        dispose(logo);
        dispose(intro);
        if (game != null) game.dispose();
        if (shuffle != null) shuffle.dispose();
        dispose(music);
        dispose(backFont);

        if (batch != null) {
            batch.dispose();
        }
        if (shapes != null) {
            shapes.dispose();
        }
        if (mainMenu != null) {
            mainMenu.dispose();
        }
        if (sceneTestMenu != null) {
            sceneTestMenu.dispose();
        }
    }

    private static void dispose(Disposable disposable) {
        if (disposable != null) {
            disposable.dispose();
        }
    }
}
