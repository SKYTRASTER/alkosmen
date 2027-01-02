package alkosmen.gdx;

import alkosmen.gdx.render.IllustrationTexture;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import alkosmen.gdx.ZuevkaCursors.Kind;
import alkosmen.gdx.House13.Place;
import alkosmen.gdx.House13.Door;
import alkosmen.gdx.House13.DoorSound;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Polygon;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.badlogic.gdx.utils.Align;
import java.io.IOException;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.List;
import alkosmen.gdx.ui.ObjectiveHud;

/** Первый сектор Зуевки. Может запускаться из меню или отдельно для проверки карты. */
public final class ZuevkaSectorGame extends ApplicationAdapter {
    private static final float VIEW_WIDTH = 1000f;
    private static final float VIEW_HEIGHT = 562.5f;
    private float gnomeX, gnomeY;
    private Rectangle gnomeBounds;
    private static final float GNOME_VOICE_RADIUS = 95f;
    private static final float STASH_RADIUS = 65f;
    private static final float MAIL_RADIUS = 67f;
    private static final String GNOME_FLAG = ZuevkaSectorMap.BASE + "gnome_flag.png";
    private static final String LAUNDRY = ZuevkaSectorMap.BASE + "laundry.png";
    private final GnomeShorts shorts = new GnomeShorts();
    private static final float MESSAGE_CLOSE_DISTANCE = 45f;
    private record SceneLayer(String id, String file, float x, float imageY, float width, float height) { }
    private static final List<SceneLayer> DEFAULT_YARD_LAYERS = List.of(
        new SceneLayer("rear_fence", "fence_rear.png", 465f, 235f, 940f, 330f),
        new SceneLayer("house", "house.png", 475f, 65f, 680f, 454f),
        new SceneLayer("front_fence", "fence_front.png", 815f, 410f, 605f, 302f),
        new SceneLayer("laundry", "laundry.png", 1205f, 315f, 125f, 100f));
    private final List<SceneLayer> yardLayers = new ArrayList<>();
    // Пиксели спрайта zuevka_lamp.png, отсчёт от левого верхнего угла.
    private static final float LAMP_BASE_X = 592f, LAMP_BASE_Y = 1517f;
    private static final float LAMP_BULB_X = 154f, LAMP_BULB_Y = 253f;
    private record RoadLamp(float x, float imageY, boolean facesRight, float roadOffsetY,
                            float width, float height) {
        float bulbOffsetX(float scale) {
            return (facesRight ? 1f : -1f) * (LAMP_BASE_X - LAMP_BULB_X) * scale;
        }
    }
    private List<RoadLamp> roadLamps = List.of();
    private OrthographicCamera camera;
    private Viewport viewport;
    private SpriteBatch batch;
    private ShapeRenderer shapes;
    private BitmapFont debugFont;
    private BitmapFont hudFont;
    private Sound bottleSound;
    private Sound gnomeVoice;
    private Sound stashVoice;
    private BinSounds binSounds;
    private boolean nearGnome;
    private boolean gnomeRevealed;
    private float gnomeOpacity;
    private FirstDrinkScene firstDrink;
    private House13 house;
    private final HallQuest hallQuest = new HallQuest();
    private boolean musicEnabled = true;

    void setMusicEnabled(boolean enabled) {
        musicEnabled = enabled;
    }
    private boolean apartmentPreview;
    private Place place = Place.YARD;
    private final Vector2 porch = new Vector2();
    private StairWalk stairs;
    private boolean waitForUpRelease;
    private boolean gnomeSelected;
    private record Approach(float x, float y, float radius, Runnable action) {
        boolean reached(AlkosmenPlayer hero) {
            return Vector2.dst2(hero.x(), hero.y(), x, y) <= radius * radius;
        }
    }
    private Approach pending;
    private static final float BIN_RADIUS = 76f;
    private boolean messageAtGnome;
    private boolean messageAtManhole;
    private boolean messageAtCat;
    private ManholeScene manhole;
    private boolean questOfferVisible;
    private final GlyphLayout messageLayout = new GlyphLayout();
    private final GlyphLayout speakerLayout = new GlyphLayout();
    private final GlyphLayout objectiveLayout = new GlyphLayout();
    private enum Reply {
        FIND_CAT("E — Поищу"), CAT_LATER("В другой раз"),
        ACCEPT("Ладно, берусь"), ASK("А сам-то?"), REPEAT("Что делать?"), LATER("Давай позже"),
        DISMISS("Иди нахуй"), OK("Понял"), SORRY("Извините, ошибся номером"), RETORT("Сам иди нахуй!");

        final String text;
        Reply(String text) { this.text = text; }
    }
    private record Choice(Reply reply, Rectangle bounds, GlyphLayout label) {}
    private final List<Choice> choices = new ArrayList<>();
    private final GlyphLayout offerTitleLayout = new GlyphLayout();
    private final GlyphLayout offerObjectiveLayout = new GlyphLayout();
    private final Rectangle dialogueClose = new Rectangle();
    private final Rectangle dialogueBounds = new Rectangle();
    private final GlyphLayout heroNameLayout = new GlyphLayout();
    private final GlyphLayout gnomeNameLayout = new GlyphLayout();
    private ZuevkaBackpack bag;
    private static final float PANEL_WIDTH = 690f, PANEL_HEIGHT = PANEL_WIDTH * 2f / 3f;
    private BackpackView.Item hoveredItem, inspectedItem;
    private GnomeQuest gnomeQuest;
    private GnomeLandmarks landmarks;
    private String displayedObjective = "";
    private float rewardTime;
    private String rewardText;
    private final Rectangle bagButton = new Rectangle();
    private final Rectangle mapButton = new Rectangle();
    private final Rectangle menuButton = new Rectangle();
    private final ZuevkaSave saves;
    private float saveTimer, saveNoticeTime;
    private boolean saveFailed;
    private final Runnable onMenu;
    private float questMessageTime;
    private float messageX;
    private float messageY;
    private TextureRegion stashBottle;
    private final Rectangle stashHitbox = new Rectangle();
    private final List<Pixmap> yardPixels = new ArrayList<>();
    private float smokeTime;
    private final java.util.Map<String, Texture> tmxTextures = new java.util.HashMap<>();
    private final List<Pixmap> sceneryPixels = new ArrayList<>();
    private Texture gnomePortrait;
    private Texture streetLamp;
    private Texture lampGlow;
    private Texture asphaltLight;
    private Texture bottleAtlas;
    private ShaderProgram detailShader;
    private final List<TextureRegion> spriteRegions = new ArrayList<>();
    private AlkosmenPlayer hero;
    private final Sound[] footsteps = new Sound[6];
    private int lastStep;
    private float stepCooldown;
    private PassingTrain train;
    private float cameraOffsetX;
    private float cameraOffsetY;
    private ZuevkaSectorMap map;
    private boolean showDebug;
    private ZuevkaCursors cursors;
    private boolean hoveringStash;
    private boolean hoveringCat;
    private Texture letterClosed;
    private Texture letterOpen;
    private Texture mapEnvelope;
    private Texture postcardFront;
    private Texture postcardBack;
    private Texture worldSectorOne;
    private int letterStage;
    private float letterAnimation;
    private boolean mapUnlocked;
    private final Rectangle pageLeft = new Rectangle();
    private final Rectangle pageRight = new Rectangle();
    private final Rectangle letterClose = new Rectangle();
    private List<Vector2> route = List.of();
    private int routeIndex;
    private final ArrayDeque<Runnable> loading = new ArrayDeque<>();

    public ZuevkaSectorGame() {
        this(null, null);
    }

    static ZuevkaSectorGame apartmentPreview() {
        // Отдельный герой и рюкзак, без доступа к слоту основного прохождения.
        var scene = new ZuevkaSectorGame();
        scene.apartmentPreview = true;
        return scene;
    }

    ZuevkaSectorGame(Runnable onMenu, ZuevkaSave saves) {
        this.onMenu = onMenu;
        this.saves = saves;
        loading.add(this::prepareSector);
    }

    void restore(ZuevkaSave.State state) {
        // Ритм к этому моменту уже построен по всем бакам, включая обысканные.
        bag.restore(state);
        gnomeQuest.restore(state);
        hallQuest.restore(state);
        mapUnlocked = state.mapUnlocked;
        gnomeRevealed = state.gnomeRevealed;
        gnomeOpacity = gnomeRevealed ? 1f : 0f;
        if (!map.blocks(AlkosmenPlayer.footprint(state.x, state.y))) hero.reset(state.x, state.y);
        if (state.place != Place.YARD) {
            enterHouse();
            if (state.place != Place.FLAT || bag.hasHouseKey()) {
                changePlace(state.place, state.place == Place.FLAT ? house.approach(Door.RETURN) : house.entry);
                if (!blocks(AlkosmenPlayer.footprint(state.indoorX, state.indoorY))) {
                    hero.reset(state.indoorX, state.indoorY);
                }
            }
        }
        follow();
    }

    boolean save(boolean manual) {
        if (saves == null) return true;
        saveTimer = 0f;
        var state = new ZuevkaSave.State();
        state.place = place;
        state.x = place == Place.YARD ? hero.x() : porch.x;
        state.y = place == Place.YARD ? hero.y() : porch.y;
        if (place != Place.YARD) {
            Vector2 start = stairs != null ? house.stairsStart(place) : null;
            state.indoorX = start == null ? hero.x() : start.x;
            state.indoorY = start == null ? hero.y() : start.y;
        }
        state.gnomeRevealed = gnomeRevealed;
        state.mapUnlocked = mapUnlocked;
        bag.snapshot(state);
        gnomeQuest.snapshot(state);
        hallQuest.snapshot(state);
        try {
            saves.write(state, manual);
            if (saveFailed) saveNoticeTime = 2f;
            saveFailed = false;
        } catch (IOException | RuntimeException e) {
            Gdx.app.error("Zuevka", "Не удалось записать сохранение", e);
            saveFailed = true;
            saveNoticeTime = 5f;
        }
        return !saveFailed;
    }

    @Override public void create() {
        while (!loading.isEmpty()) loading.removeFirst().run();
    }

    // Загрузка на потоке OpenGL между кадрами вступления.
    boolean loadStep() {
        if (!loading.isEmpty()) loading.removeFirst().run();
        return loading.isEmpty();
    }

    private void prepareSector() {
        map = new ZuevkaSectorMap(Gdx.files.internal(ZuevkaSectorMap.BASE + "objects.json"));
        bag = new ZuevkaBackpack(map.scenery());
        gnomeQuest = new GnomeQuest(bag);
        landmarks = new GnomeLandmarks(map);
        manhole = new ManholeScene();
        if (map.layout.gnome() != null) {
            gnomeBounds = map.layout.gnome().bounds();
            gnomeX = gnomeBounds.x + gnomeBounds.width / 2f;
            gnomeY = map.height - gnomeBounds.y - gnomeBounds.height + 40f;
        }
        if (!map.layout.lamps().isEmpty()) {
            roadLamps = map.layout.lamps().stream().map(lamp -> new RoadLamp(
                lamp.baseX(), lamp.baseImageY(), lamp.flipped(), 0f,
                lamp.bounds().width, lamp.bounds().height)).toList();
        }
        for (SceneLayer layer : DEFAULT_YARD_LAYERS) {
            Rectangle bounds = map.layout.has(layer.id()) ? map.layout.get(layer.id()) : new Rectangle(0, 0, 0, 0);
            String image = layer.id().equals("house") ? map.layout.houseImage() : layer.file();
            yardLayers.add(new SceneLayer(layer.id(), image, bounds.x, bounds.y, bounds.width, bounds.height));
        }
        for (SceneLayer layer : yardLayers) {
            loading.add(() -> yardPixels.add(new Pixmap(Gdx.files.internal(ZuevkaSectorMap.BASE + layer.file()))));
        }
        for (var tile : map.layout.groundTiles()) {
            queueTile(tile.image());
        }
        if (map.layout.gnome() != null) {
            queueTile(map.layout.gnome().image());
        }
        for (var tile : map.layout.sceneTiles()) {
            queueTile(tile.image());
        }
        queueTile(GNOME_FLAG);
        for (int i = 0; i < 8; i++) {
            String path = ZuevkaSectorMap.BASE + "smoke_frame_" + i + ".png";
            if (Gdx.files.internal(path).exists()) queueTile(path);
        }
        for (var prop : map.scenery()) {
            loading.add(() -> sceneryPixels.add(new Pixmap(Gdx.files.internal(ZuevkaSectorMap.BASE + prop.image()))));
        }
        loading.add(this::loadInterface);
        loading.add(() -> firstDrink = new FirstDrinkScene());
        loading.add(this::loadPlayer);
        if (apartmentPreview) loading.add(this::startApartmentPreview);
    }

    private void startApartmentPreview() {
        bag.takeHouseKey();
        gnomeRevealed = true;
        gnomeOpacity = 1f;
        if (map.entrance != null && !map.blocks(AlkosmenPlayer.footprint(map.entrance.x(), map.entrance.y()))) {
            hero.reset(map.entrance.x(), map.entrance.y());
        }
        enterHouse();
        changePlace(Place.FLAT, house.approach(Door.RETURN));
    }

    private void queueTile(String path) {
        // В Tiled бельё показано целиком. В игре семейники рисуются отдельно за прищепками.
        String source = path.equals(LAUNDRY) ? ZuevkaSectorMap.BASE + "laundry_empty.png" : path;
        loading.add(() -> tmxTextures.computeIfAbsent(path, key -> IllustrationTexture.load(source)));
    }

    private void loadInterface() {
        gnomePortrait = IllustrationTexture.load("alkosmen/ui/portraits/gnome.png");
        letterClosed = IllustrationTexture.load("alkosmen/ui/letters/soviet_envelope.png");
        worldSectorOne = IllustrationTexture.load("alkosmen/ui/levels/zuevka_world_sector_current.png");
        postcardFront = IllustrationTexture.load("alkosmen/ui/letters/mozol_postcard_front.png");
        postcardBack = IllustrationTexture.load("alkosmen/ui/letters/mozol_postcard_back.png");
        mapEnvelope = IllustrationTexture.load("alkosmen/ui/letters/map_envelope.png");
        letterOpen = IllustrationTexture.load("alkosmen/ui/letters/open_envelope.png");
        streetLamp = IllustrationTexture.load("alkosmen/ui/objects/zuevka_lamp.png");
        lampGlow = createLampGlow(false);
        asphaltLight = createLampGlow(true);
        bottleAtlas = IllustrationTexture.load("alkosmen/images/objects/bottle/bottle_tich_table.png");
        stashBottle = new TextureRegion(bottleAtlas, 244, 80, 536, 1310);
        for (ZuevkaSectorMap.SceneBottle sprite : map.sprites()) {
            spriteRegions.add(new TextureRegion(bottleAtlas, sprite.sourceX(), sprite.sourceY(),
                sprite.sourceWidth(), sprite.sourceHeight()));
        }
        detailShader = createDetailShader();
        batch = new SpriteBatch();
        shapes = new ShapeRenderer();
        debugFont = new BitmapFont();
        hudFont = ObjectiveHud.createRussianFont();
        for (TextureRegion page : hudFont.getRegions()) {
            page.getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        }
        hudFont.getData().setScale(.65f);
        heroNameLayout.setText(hudFont, "Алкосмен");
        gnomeNameLayout.setText(hudFont, "Гном-пиздабол");
        hudFont.getData().setScale(1f);
        bottleSound = Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/scratch_bottle.wav"));
        gnomeVoice = Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/zuevka/gnome_phrase.ogg"));
        stashVoice = Gdx.audio.newSound(Gdx.files.internal("alkosmen/sounds/zuevka/gnome_stash.ogg"));
        train = new PassingTrain();
        binSounds = new BinSounds();
        camera = new OrthographicCamera();
        viewport = new FitViewport(VIEW_WIDTH, VIEW_HEIGHT, camera);
    }

    private void loadPlayer() {
        cursors = new ZuevkaCursors();
        hero = new AlkosmenPlayer(map.spawnX, map.spawnY);
        hero.setVisibleHeight(90f);
        for (int i = 0; i < footsteps.length; i++) {
            String surface = i < 3 ? "yard" : "wood";
            footsteps[i] = Gdx.audio.newSound(Gdx.files.internal(
                "alkosmen/sounds/zuevka/step_" + surface + "_" + i % 3 + ".wav"));
        }
        if (map.blocks(hero.collisionBody())) throw new IllegalStateException("Sector spawn is blocked");
        follow();
    }

    private boolean inHall() {
        return place == Place.FIRST || place == Place.SECOND;
    }

    @Override public void pause() {
        if (firstDrink != null) firstDrink.stopTrain();
        if (stashVoice != null) stashVoice.stop();
        for (Sound step : footsteps) if (step != null) step.stop();
        if (house != null) house.silence();
        if (train != null) train.stop();
    }

    private void footstep() {
        if (stepCooldown > 0) return;
        stepCooldown = stairs == null ? .27f : .18f;
        lastStep = (lastStep + MathUtils.random(1, 2)) % 3;
        Sound step = footsteps[(place == Place.YARD ? 0 : 3) + lastStep];
        step.play(MathUtils.random(.25f, .33f), MathUtils.random(.94f, 1.05f), 0f);
        if (inHall()) house.footstep();
    }

    @Override public void render() {
        float delta = Math.min(Gdx.graphics.getDeltaTime(), .05f);
        firstDrink.updateTrain(questMessageTime > 0);
        stepCooldown = Math.max(0, stepCooldown - delta);
        if (place != Place.YARD) house.update(place, hero.x(), hero.y(), delta, musicEnabled);
        if (letterStage == 2) letterAnimation = Math.min(1f, letterAnimation + delta * 1.5f);
        smokeTime += delta;
        if (stairs != null) {
            updateStairs(delta);
            return;
        }
        if (firstDrink.active()) {
            firstDrink.update(Gdx.graphics.getDeltaTime(), Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE));
            if (!firstDrink.active()) {
                gnomeRevealed = true;
                gnomeOpacity = 1f;
                save(false);
                follow();
                drawWorld();
            } else {
                drawFirstDrink();
            }
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.F3)) showDebug = !showDebug;
        Vector2 mouse = viewport.unproject(new Vector2(Gdx.input.getX(), Gdx.input.getY()));
        GnomeQuest.Bottle targetBottle = gnomeQuest.target();
        Rectangle stash = targetBottle == null ? null : map.layout.get(
            targetBottle == GnomeQuest.Bottle.PORCH ? "bottle_porch" : "bottle_bins");
        float stashX = stash == null ? 0f : stash.x;
        float stashY = stash == null ? 0f : map.height - stash.y;
        if (targetBottle == GnomeQuest.Bottle.BINS) {
            stashHitbox.set(stashX - 11f, stashY - 11f, 37f, 22f);
        } else {
            stashHitbox.set(stashX - 15f, stashY, 30f, 50f);
        }
        boolean overDialogue = letterStage == 0 && dialogueVisible() && dialogueBounds.contains(mouse);
        boolean overClose = overDialogue && dialogueClose.contains(mouse);
        Reply hoveredReply = overDialogue ? replyAt(mouse) : null;
        boolean buttonsVisible = !apartmentPreview && letterStage == 0 && questMessageTime <= 0f;
        boolean overBag = buttonsVisible && bagButton.contains(mouse);
        hoveredItem = letterStage == 4 ? BackpackView.itemAt(mouse.x - camera.position.x + PANEL_WIDTH / 2,
            camera.position.y + PANEL_HEIGHT / 2 - mouse.y, PANEL_WIDTH) : null;
        boolean overMap = buttonsVisible && mapButton.contains(mouse);
        boolean overMenu = onMenu != null && buttonsVisible && menuButton.contains(mouse);
        boolean free = letterStage == 0 && !overDialogue && !overBag && !overMap && !overMenu;
        boolean world = place == Place.YARD && free;
        hoveringCat = free && place == Place.FIRST && house.cat.bounds.contains(mouse);
        Door indoorDoor = place != Place.YARD && free ? house.at(place, mouse) : null;
        boolean overStash = world && targetBottle != null && stashHitbox.contains(mouse);
        Rectangle mailbox = map.layout.has("mailbox") ? map.layout.get("mailbox") : null;
        float mailX = mailbox == null ? 0f : mailbox.x + mailbox.width / 2f;
        float mailY = mailbox == null ? 0f : map.height - mailbox.y - mailbox.height;
        float lockY = mailbox == null ? 0f : map.height - mailbox.y + 19f;
        boolean overMailbox = world && mailbox != null && (mailbox.contains(mouse.x, map.height - mouse.y)
            || (Math.abs(mouse.x - mailX) <= 14f && Math.abs(mouse.y - lockY) <= 13f));
        boolean overDoor = world && map.entrance != null && map.door.contains(mouse);
        boolean overGnome = world && gnomeRevealed && gnomeBounds.contains(mouse.x, map.height - mouse.y);
        overGnome |= world && gnomeRevealed && !gnomeQuest.finished()
            && Math.abs(mouse.x - gnomeX) <= 18f && Math.abs(mouse.y - (gnomeY + 115f)) <= 25f;
        var landmark = world ? landmarks.at(mouse, gnomeQuest) : null;
        var bin = world && !overStash ? sceneryAt(mouse) : null;
        if (bin != null && !bin.isBin()) bin = null;
        hoveringStash = overStash;
        Kind cursor = Kind.NORMAL;
        if (hoveringCat || hoveredItem != null || (letterStage > 0 && letterClose.contains(mouse))) cursor = Kind.INTERACT;
        else if (place == Place.SECOND && indoorDoor == Door.LEFT) cursor = switch (hallQuest.stage()) {
            case AVAILABLE -> Kind.QUEST_NEW;
            case FOUND -> Kind.QUEST_TURNIN;
            default -> Kind.DOOR;
        };
        else if (overDoor || indoorDoor != null) cursor = Kind.DOOR;
        else if (overGnome && gnomeQuest.offersQuest()) cursor = Kind.QUEST_NEW;
        else if (overGnome && gnomeQuest.readyToReturn()) cursor = Kind.QUEST_TURNIN;
        else if (overGnome || overMailbox || overStash || bin != null || landmark != null || overBag || overMap || overMenu || overClose
            || hoveredReply != null) {
            cursor = Kind.INTERACT;
        }
        cursors.show(cursor);
        boolean click = Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        if (letterStage == 0 && Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) && questMessageTime > 0f) {
            closeDialogue();
        } else if (onMenu != null && buttonsVisible && (click && overMenu || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE))) {
            openMenu();
            return;
        }
        if (letterStage == 0) rewardTime = Math.max(0f, rewardTime - delta);
        float panSpeed = 450f * delta;
        if (letterStage == 0 && Gdx.input.isKeyPressed(Input.Keys.A)) cameraOffsetX -= panSpeed;
        if (letterStage == 0 && Gdx.input.isKeyPressed(Input.Keys.D)) cameraOffsetX += panSpeed;
        if (letterStage == 0 && Gdx.input.isKeyPressed(Input.Keys.W)) cameraOffsetY += panSpeed;
        if (letterStage == 0 && Gdx.input.isKeyPressed(Input.Keys.S)) cameraOffsetY -= panSpeed;
        boolean up = Gdx.input.isKeyPressed(Input.Keys.UP);
        if (!up) waitForUpRelease = false;
        boolean keyboard = (up && !waitForUpRelease) || Gdx.input.isKeyPressed(Input.Keys.DOWN)
            || Gdx.input.isKeyPressed(Input.Keys.LEFT) || Gdx.input.isKeyPressed(Input.Keys.RIGHT);
        boolean toggleBag = !apartmentPreview && (Gdx.input.isKeyJustPressed(Input.Keys.I) || (click && overBag));
        boolean toggleMap = !apartmentPreview && (Gdx.input.isKeyJustPressed(Input.Keys.M) || (click && overMap));
        boolean use = Gdx.input.isKeyJustPressed(Input.Keys.E);
        Door interact = use ? nearbyDoor() : null;
        if (toggleBag || toggleMap) {
            if (questOfferVisible) closeDialogue();
            stopWalking();
            keyboard = false;
            if (toggleBag) {
                inspectedItem = null;
                letterStage = letterStage == 4 ? 0 : 4;
            }
            else if (mapUnlocked) letterStage = letterStage == 5 ? 0 : 5;
            else showMessage("Алкосмен: Карты пока нет. Надо найти ключ от почтового ящика.", 4f, false);
        } else if (letterStage > 0) {
            keyboard = false;
            stopWalking();
            if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) letterStage = 0;
            else if (click && letterClose.contains(mouse)) letterStage = 0;
            else if (click && hoveredItem != null) inspectedItem = inspectedItem == hoveredItem ? null : hoveredItem;
            else if ((letterStage == 1 || letterStage == 3) && (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)
                    || (click && pageRight.contains(mouse)))) {
                letterStage = letterStage == 1 ? 3 : 6;
            } else if ((letterStage == 2 || letterStage == 3 || letterStage == 6 || letterStage == 7)
                    && (Gdx.input.isKeyJustPressed(Input.Keys.LEFT)
                    || (click && pageLeft.contains(mouse)))) {
                if (letterStage == 7) letterStage = 6;
                else if (letterStage == 6) letterStage = 3;
                else letterStage = 1;
            } else if (click && letterStage == 1) {
                letterStage = 2; letterAnimation = 0f;
            } else if (click && letterStage == 3) {
                letterStage = 5; mapUnlocked = true;
                save(false);
            } else if (click && letterStage == 6) {
                letterStage = 7;
            }
        } else if (use && questOfferVisible && !messageAtGnome) {
            answer(Reply.FIND_CAT);
        } else if (use && nearCat()) {
            keyboard = false;
            approachCat();
        } else if (interact != null) {
            keyboard = false;
            requestDoor(interact);
        } else if (keyboard) {
            gnomeSelected = false;
            if (place == Place.FIRST) house.cat.stop();
            stopWalking();
        } else if (click && overDialogue) {
            if (hoveredReply != null) {
                answer(hoveredReply);
            } else if (overClose || !questOfferVisible) {
                closeDialogue();
            }
        } else if (click && place != Place.YARD && free) {
            if (hoveringCat) {
                approachCat();
            } else if (indoorDoor != null) {
                requestDoor(indoorDoor);
            } else if (mouse.x >= 0 && mouse.x < house.width && mouse.y >= 0 && mouse.y < house.height) {
                walkTo(mouse.x, mouse.y, null);
            }
        } else if (click && world
                && mouse.x >= 0f && mouse.x <= map.width && mouse.y >= 0f && mouse.y <= map.height) {
            gnomeSelected = overGnome;
            if (overMailbox) {
                walkTo(mailX, mailY, new Approach(mailX, mailY, MAIL_RADIUS, this::openMailbox));
            } else if (overGnome) {
                walkTo(gnomeX - 20f, gnomeY - 20f,
                    new Approach(gnomeX, gnomeY, GNOME_VOICE_RADIUS, this::talkToGnome));
            } else if (overStash) {
                boolean lying = targetBottle == GnomeQuest.Bottle.BINS;
                walkTo(stashX - (lying ? 24f : 0f), stashY - (lying ? 12f : 0f),
                    new Approach(stashX, stashY, STASH_RADIUS, () -> collectStash(targetBottle)));
            } else if (overDoor) {
                requestDoor(Door.ENTER);
            } else if (landmark != null) {
                walkTo(landmark.x(), landmark.y(), new Approach(landmark.x(), landmark.y(), landmark.radius(),
                    () -> inspectLandmark(landmark.spot())));
            } else if (bin != null) {
                var selected = bin;
                walkTo(bin.x(), bin.y() - AlkosmenPlayer.BODY_HEIGHT / 2f - 10f,
                    new Approach(bin.x(), bin.y(), BIN_RADIUS, () -> searchBin(selected)));
            } else {
                walkTo(mouse.x, mouse.y, null);
            }
        }
        float previousX = hero.x(), previousY = hero.y();
        if (!keyboard && routeIndex < route.size()) {
            Vector2 target = route.get(routeIndex);
            hero.moveToward(delta, this::blocks, target.x, target.y);
            if (Vector2.dst2(hero.x(), hero.y(), target.x, target.y) < .01f) routeIndex++;
            else if (hero.x() == previousX && hero.y() == previousY && delta > 0f) route = List.of();
        } else if (letterStage == 0 && interact == null) {
            hero.updateArrows(delta, this::blocks, !waitForUpRelease);
            if (inHall() && keyboard && up && !waitForUpRelease
                    && !Gdx.input.isKeyPressed(Input.Keys.DOWN)
                    && hero.direction() == AlkosmenPlayer.Direction.UP
                    && house.atStairs(place, hero.x(), hero.y())) {
                useDoor(place == Place.FIRST ? Door.STAIRS : Door.DOWN);
            }
        }
        if (!questOfferVisible) questMessageTime = Math.max(0f, questMessageTime - delta);
        if (questMessageTime > 0f && Vector2.dst2(hero.x(), hero.y(), messageX, messageY)
                > MESSAGE_CLOSE_DISTANCE * MESSAGE_CLOSE_DISTANCE) {
            closeDialogue();
        }
        if (place == Place.YARD && !gnomeRevealed && gnomeBounds != null && map.entrance != null && letterStage == 0
                && map.entrance.inRange(hero.x(), hero.y())) {
            // Сохраняем действие у двери до конца сценки. Случайные клики во время неё игнорируем.
            if (pending == null || pending.reached(hero)) {
                route = List.of();
                routeIndex = 0;
            }
            hero.faceRight();
            cursors.show(Kind.NORMAL);
            questMessageTime = 0f;
            firstDrink.start();
            drawFirstDrink();
            return;
        }
        float gnomeDx = hero.x() - gnomeX;
        float gnomeDy = hero.y() - gnomeY;
        float distanceSquared = gnomeDx * gnomeDx + gnomeDy * gnomeDy;
        boolean isNearGnome = place == Place.YARD && gnomeRevealed && distanceSquared <= GNOME_VOICE_RADIUS * GNOME_VOICE_RADIUS;
        if (isNearGnome && !nearGnome) gnomeVoice.play();
        nearGnome = isNearGnome;
        if (pending != null && pending.reached(hero)) {
            Runnable action = pending.action();
            stopWalking();
            action.run();
            save(false);
        } else if (routeIndex >= route.size()) {
            pending = null;
        }
        if (hero.footfall() && (hero.x() != previousX || hero.y() != previousY)) {
            footstep();
        }
        manhole.update(delta, messageAtManhole && questMessageTime > 0f && gnomeQuest.readyToReturn());
        follow();
        drawWorld();
        if (place == Place.YARD) {
            drawYardMarkers(mouse, mailbox, mailX, lockY, stashX, stashY, targetBottle);
        }
        drawQuestHud();
        saveTimer += delta;
        saveNoticeTime = Math.max(0f, saveNoticeTime - delta);
        if (saves != null && saveTimer >= 5f) save(false);
        if (!apartmentPreview && letterStage == 0 && questMessageTime <= 0f) drawControls(overBag, overMap, overMenu);
        drawQuestMessage(overClose, hoveredReply);
        if (letterStage > 0) drawLetter();
    }

    private void drawYardMarkers(Vector2 mouse, Rectangle mailbox, float mailX, float lockY,
                                 float stashX, float stashY, GnomeQuest.Bottle targetBottle) {
        if (gnomeQuest.target() == GnomeQuest.Bottle.BINS && targetBottle == gnomeQuest.target()) {
            drawGlint(stashX, stashY);
        }
        if (hoveringStash && targetBottle != null && targetBottle == gnomeQuest.target()) {
            shapes.setProjectionMatrix(camera.combined);
            shapes.begin(ShapeRenderer.ShapeType.Line);
            shapes.setColor(Color.YELLOW);
            shapes.rect(stashHitbox.x, stashHitbox.y, stashHitbox.width, stashHitbox.height);
            shapes.end();
        }
        drawLandmarks();
        drawGnomeSelection();
        drawCharacterNames();
        drawGnomeMarker();
        if (mailbox != null) drawMailLock(mailX, lockY);
        if (showDebug) drawDebug(mouse);
    }

    private void drawFirstDrink() {
        follow();
        float closeUp = firstDrink.closeUp();
        gnomeOpacity = firstDrink.reveal();
        float focusX = MathUtils.lerp(hero.x() + 16, (hero.x() + gnomeX) * .5f, gnomeOpacity);
        float focusY = MathUtils.lerp(hero.y(), (hero.y() + gnomeY) * .5f, gnomeOpacity) + 46f;
        camera.zoom = MathUtils.lerp(1f, .43f, closeUp);
        camera.position.set(MathUtils.lerp(camera.position.x, focusX, closeUp),
            MathUtils.lerp(camera.position.y, focusY, closeUp), 0);
        drawWorld();
        camera.zoom = 1f;
    }

    void drawIntro(float progress, float delta) {
        smokeTime += delta;
        follow();
        // На реплике про забор показываем тот самый велосипед, затем отъезжаем к герою.
        boolean bikeVisible = map.layout.has("childhood_bicycle");
        Rectangle focus = map.layout.get(bikeVisible ? "childhood_bicycle" : "house");
        float cx = focus.x + focus.width / 2;
        float cy = map.height - focus.y - focus.height * .68f;
        camera.zoom = MathUtils.lerp(bikeVisible ? .42f : .74f, 1, progress);
        camera.position.set(MathUtils.lerp(cx, camera.position.x, progress),
            MathUtils.lerp(cy, camera.position.y, progress), 0);
        drawWorld();
        camera.zoom = 1;
    }

    private void drawWorld() {
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        camera.update();
        boolean quiet = place == Place.FLAT || questMessageTime > 0 || (place == Place.FIRST && house.cat.petting());
        batch.setProjectionMatrix(train.worldProjection(camera.combined, inHall(), quiet));
        batch.setShader(detailShader);
        batch.begin();
        if (place != Place.YARD) {
            house.draw(batch, hudFont, place, stairs != null, lampGlow, VIEW_WIDTH, hallQuest.stage());
            float scale = stairs == null ? 1f : hero.visibleHeight() / StairWalk.HALL_HEIGHT;
            drawShadow(hero.x(), hero.y(), 54 * scale, 14 * scale, 0, 1f);
            if (place == Place.FIRST) {
                HallCat cat = house.cat;
                drawShadow(cat.x() + 5, cat.y(), 48, 12, 0, 1f);
                if (!cat.petting() && hero.y() > cat.y()) hero.render(batch);
                cat.draw(batch);
                if (!cat.petting() && hero.y() <= cat.y()) hero.render(batch);
                if (hoveringCat && !cat.petting() && stairs == null) house.drawCatHint(batch, hudFont);
            } else hero.render(batch);
            batch.end();
            batch.setProjectionMatrix(camera.combined);
            batch.setShader(null);
            return;
        }
        for (var tile : map.layout.groundTiles()) drawTile(tile);
        drawRoadLighting();
        if (gnomeQuest.target() == GnomeQuest.Bottle.BINS) {
            Rectangle bottle = map.layout.get("bottle_bins");
            batch.draw(stashBottle, bottle.x - 7f, map.height - bottle.y - 38f,
                7f, 38f, 14f, 38f, 1f, 1f, 78f);
        }
        drawTmxObjects();
        batch.end();
        batch.setShader(null);
    }

    private void drawLetter() {
        float width = PANEL_WIDTH;
        float height = PANEL_HEIGHT;
        float x = camera.position.x - width / 2f;
        float y = camera.position.y - height / 2f;
        pageLeft.set(x - 52f, camera.position.y - 28f, 44f, 56f);
        pageRight.set(x + width + 8f, camera.position.y - 28f, 44f, 56f);
        letterClose.set(x + width - 40f, y + height - 40f, 36f, 36f);
        shapes.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0f, 0f, 0f, .72f);
        shapes.rect(camera.position.x - viewport.getWorldWidth() / 2f,
            camera.position.y - viewport.getWorldHeight() / 2f,
            viewport.getWorldWidth(), viewport.getWorldHeight());
        shapes.setColor(.22f, .12f, .07f, 1f);
        if (letterStage == 4) {
            shapes.end();
            BackpackView.draw(shapes, batch, hudFont, stashBottle, gnomeRevealed ? gnomePortrait : null,
                bag, gnomeQuest, x, y, width, height, hoveredItem, inspectedItem);
            return;
        }
        float aspect = (float) worldSectorOne.getWidth() / worldSectorOne.getHeight();
        float gridWidth = Math.min(width - 18f, (height - 18f) * aspect);
        float gridHeight = gridWidth / aspect;
        float gridX = camera.position.x - gridWidth / 2f;
        float gridY = camera.position.y - gridHeight / 2f;
        float cellWidth = gridWidth / 3f;
        float cellHeight = gridHeight / 3f;
        if (letterStage == 5) {
            shapes.setColor(Color.WHITE);
            shapes.rect(gridX, gridY, gridWidth, gridHeight);
        }
        shapes.end();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        batch.setColor(Color.WHITE);
        if (letterStage <= 2) batch.draw(letterClosed, x, y, width, height);
        if (letterStage == 3) batch.draw(mapEnvelope, x, y, width, height);
        if (letterStage == 6) batch.draw(postcardFront, x, camera.position.y - width / 4f, width, width / 2f);
        if (letterStage == 7) batch.draw(postcardBack, x, camera.position.y - width / 4f, width, width / 2f);
        if (letterStage == 5) batch.draw(worldSectorOne, gridX, gridY + cellHeight * 2f, cellWidth, cellHeight);
        if (letterStage == 2) {
            batch.setColor(1f, 1f, 1f, letterAnimation);
            batch.draw(letterOpen, x, y + (1f - letterAnimation) * 20f, width, height);
            batch.setColor(Color.WHITE);
        }
        hudFont.setColor(Color.WHITE);
        if (letterStage == 7) {
            hudFont.setColor(.18f, .20f, .30f, 1f);
            hudFont.draw(batch, "От кого: Мозоль", x + width * .06f, camera.position.y + width * .16f);
            hudFont.draw(batch, "Кому: Алкосмену", x + width * .68f, camera.position.y - width * .02f);
            hudFont.setColor(Color.WHITE);
        }
        batch.end();
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        if (letterStage == 5) {
            float playerX = gridX + MathUtils.clamp(hero.x() / map.width, 0f, 1f) * cellWidth;
            float playerY = gridY + cellHeight * 2f + MathUtils.clamp(hero.y() / map.height, 0f, 1f) * cellHeight;
            shapes.setColor(.05f, .05f, .05f, 1f);
            shapes.circle(playerX, playerY, 6f, 20);
            shapes.setColor(1f, .85f, .1f, 1f);
            shapes.circle(playerX, playerY, 4f, 20);
        }
        shapes.setColor(.16f, .09f, .05f, .95f);
        shapes.rect(letterClose.x, letterClose.y, letterClose.width, letterClose.height);
        if (letterStage == 2 || letterStage == 3 || letterStage == 6 || letterStage == 7) shapes.rect(pageLeft.x, pageLeft.y, pageLeft.width, pageLeft.height);
        if (letterStage == 1 || letterStage == 3) shapes.rect(pageRight.x, pageRight.y, pageRight.width, pageRight.height);
        shapes.end();
        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(1f, .92f, .72f, 1f);
        if (letterStage == 5) {
            shapes.setColor(.32f, .28f, .22f, 1f);
            shapes.rect(gridX, gridY, gridWidth, gridHeight);
            shapes.line(gridX + cellWidth, gridY, gridX + cellWidth, gridY + gridHeight);
            shapes.line(gridX + cellWidth * 2f, gridY, gridX + cellWidth * 2f, gridY + gridHeight);
            shapes.line(gridX, gridY + cellHeight, gridX + gridWidth, gridY + cellHeight);
            shapes.line(gridX, gridY + cellHeight * 2f, gridX + gridWidth, gridY + cellHeight * 2f);
            shapes.setColor(1f, .92f, .72f, 1f);
        }
        shapes.line(letterClose.x + 10f, letterClose.y + 10f, letterClose.x + 26f, letterClose.y + 26f);
        shapes.line(letterClose.x + 10f, letterClose.y + 26f, letterClose.x + 26f, letterClose.y + 10f);
        if (letterStage == 2 || letterStage == 3 || letterStage == 6 || letterStage == 7) {
            shapes.line(pageLeft.x + 29f, pageLeft.y + 41f, pageLeft.x + 14f, pageLeft.y + 28f);
            shapes.line(pageLeft.x + 14f, pageLeft.y + 28f, pageLeft.x + 29f, pageLeft.y + 15f);
        }
        if (letterStage == 1 || letterStage == 3) {
            shapes.line(pageRight.x + 15f, pageRight.y + 41f, pageRight.x + 30f, pageRight.y + 28f);
            shapes.line(pageRight.x + 30f, pageRight.y + 28f, pageRight.x + 15f, pageRight.y + 15f);
        }
        shapes.end();
    }

    private void drawMailLock(float x, float y) {
        shapes.setProjectionMatrix(camera.combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(.20f, .12f, .06f, 1f);
        shapes.circle(x, y + 4, 8, 16);
        shapes.rect(x - 10, y - 10, 20, 15);
        shapes.setColor(1f, .91f, .55f, 1f);
        shapes.circle(x, y + 4, 6, 16);
        shapes.rect(x - 8, y - 8, 16, 11);
        shapes.setColor(.20f, .12f, .06f, 1f);
        shapes.circle(x, y + 5, 3, 12);
        shapes.circle(x, y - 1, 2, 10);
        shapes.rect(x - 1, y - 6, 2, 5);
        shapes.end();
    }

    private void openMailbox() {
        // После добавления интерьера дома №13 там можно будет случайно найти почтовый ключ.
        // В запертом ящике игрока ждёт приглашение на следующий уровень.
        showMessage(bag.hasHouseKey() ? "Алкосмен: Ключ от квартиры сюда не подходит. Нужен почтовый."
            : "Алкосмен: Ящик заперт. Нужен ключ от почтового ящика.", 5f, false);
    }

    private void drawLandmarks() {
        for (var target : landmarks.all()) {
            float x = target.centerX(), y = target.centerY();
            if (gnomeQuest.available(target.spot())) {
                if (target.spot() == GnomeQuest.Spot.HOUSE_KEY) {
                    shapes.setProjectionMatrix(camera.combined);
                    shapes.begin(ShapeRenderer.ShapeType.Filled);
                    shapes.setColor(.15f, .08f, .03f, 1f);
                    shapes.circle(x - 8, y, 8, 16);
                    shapes.rect(x - 6, y - 4, 21, 7);
                    shapes.setColor(Color.GOLD);
                    shapes.circle(x - 8, y, 6, 16);
                    shapes.rect(x - 5, y - 2, 19, 4);
                    shapes.rect(x + 10, y - 7, 4, 6);
                    shapes.rect(x + 4, y - 5, 3, 4);
                    shapes.setColor(.15f, .08f, .03f, 1f);
                    shapes.circle(x - 8, y, 3, 12);
                    shapes.end();
                }
                drawGlint(x, y + 7f);
            }
        }
    }

    private void inspectLandmark(GnomeQuest.Spot spot) {
        String message = gnomeQuest.inspect(spot);
        if (message == null) return;
        showMessage(message.contains(":") ? message : "Алкосмен: " + message, 5f, false);
        if (spot == GnomeQuest.Spot.MANHOLE) {
            messageAtManhole = true;
            if (gnomeQuest.readyToReturn()) {
                setChoices(Reply.SORRY, Reply.RETORT);
                questMessageTime = 9f;
            }
            hero.faceRight();
            manhole.knock();
        }
    }

    private void drawTmxObjects() {
        List<ZuevkaLayout.SceneTile> tiles = map.layout.sceneTiles();
        int heroIndex = tiles.size();
        for (int i = 0; i < tiles.size(); i++) {
            var tile = tiles.get(i);
            Rectangle b = tile.bounds();
            if (hero.x() < b.x || hero.x() > b.x + b.width) continue;
            String image = tile.image();
            if (image.contains("smoke_frame_")) continue;
            boolean inFront;
            if (image.endsWith("wooden_barracks.png") || image.endsWith("house.png")) {
                inFront = map.houseInFront(hero.x(), hero.y());
            } else if (tile.isFence()) {
                inFront = fenceInFront(tile);
            } else {
                inFront = hero.y() > map.height - b.y - b.height * .95f;
            }
            if (inFront) { heroIndex = i; break; }
        }
        for (int i = 0; i <= tiles.size(); i++) {
            if (i == heroIndex) {
                drawSceneObjects(false);
                drawShadow(hero.x(), hero.y(), 54, 14, 0, 1f);
                if (firstDrink.active()) firstDrink.drawHero(batch, hero);
                else hero.render(batch);
                drawSceneObjects(true);
            }
            if (i < tiles.size()) drawTile(tiles.get(i));
        }
    }

    private void drawShadow(float x, float y, float width, float height, float angle, float opacity) {
        // У светового пятна уже есть мягкий спад альфы от центра к краям.
        batch.setColor(.08f, .05f, .04f, opacity);
        batch.draw(asphaltLight, x - width / 2, y - height / 2, width / 2, height / 2,
            width, height, 1f, 1f, angle, 0, 0, asphaltLight.getWidth(), asphaltLight.getHeight(), false, false);
        batch.setColor(Color.WHITE);
    }

    private void tileShadow(ZuevkaLayout.SceneTile tile, float u, float v, float w, float h, float angle) {
        Rectangle b = tile.bounds();
        float dx = b.width * (tile.flipX() ? 1f - u : u);
        float dy = b.height * (tile.flipY() ? 1f - v : v);
        float cos = MathUtils.cosDeg(tile.rotation()), sin = MathUtils.sinDeg(tile.rotation());
        float x = b.x + dx * cos + dy * sin;
        float y = map.height - b.y - b.height + dy * cos - dx * sin;
        if (tile.flipX() != tile.flipY()) angle = -angle;
        drawShadow(x, y, b.width * w, b.height * h, angle - tile.rotation(), tile.opacity());
    }

    private void drawTile(ZuevkaLayout.SceneTile tile) {
        Rectangle b = tile.bounds();
        String path = tile.image();
        if (path.endsWith("smoke_frame_0.png")) {
            path = ZuevkaSectorMap.BASE + "smoke_frame_" + ((int)(smokeTime * 6f) % 8) + ".png";
        }
        Texture texture = tmxTextures.get(path);
        if (texture == null) return;
        if (manhole.visible() && path.endsWith("/manhole.png")) {
            tileShadow(tile, .5f, .09f, 1.15f, .21f, 0);
            manhole.draw(batch, texture, b.x, map.height - b.y - b.height, b.width, b.height);
            return;
        }
        if (tile.isFence()) {
            float slope = tile.brokenFence() ? .61f : .44f;
            float angle = MathUtils.atan2Deg(slope * b.height, b.width);
            float base = tile.brokenFence() ? .30f : .18f;
            float span = tile.brokenFence() ? .95f : .67f;
            for (int i = -1; i <= 1; i++) {
                float dx = i * span / 3f;
                tileShadow(tile, .5f + dx, base + slope * dx, span * .64f, .14f, angle);
            }
        } else if (path.endsWith("/pier.png")) {
            // Настил и три видимые опоры. Координаты отсчитываются от левого нижнего угла.
            tileShadow(tile, .59f, .28f, 1f, .65f, 11);
            tileShadow(tile, .38f, .03f, .18f, .10f, 0);
            tileShadow(tile, .64f, .18f, .18f, .10f, 0);
            tileShadow(tile, .94f, .32f, .18f, .10f, 0);
        } else if (path.contains("/bin_") || path.endsWith("/manhole.png")) {
            tileShadow(tile, .5f, .09f, 1.15f, .21f, 0);
        }
        TextureRegion region = new TextureRegion(texture);
        region.flip(tile.flipX(), tile.flipY());
        batch.setColor(1f, 1f, 1f, tile.opacity() * (tile == map.layout.gnome() ? gnomeOpacity : 1f));
        if (path.equals(LAUNDRY) && !gnomeQuest.laundryTaken()) {
            shorts.draw(batch, tmxTextures.get(GNOME_FLAG), tile, map.height, smokeTime, false);
        }
        batch.draw(region, b.x, map.height - b.y - b.height, 0, 0,
            b.width, b.height, 1f, 1f, -tile.rotation());
        if (path.endsWith("/street_sign_tile.png") && gnomeQuest.flagRaised()) {
            shorts.draw(batch, tmxTextures.get(GNOME_FLAG), tile, map.height, smokeTime, true);
        }
        batch.setColor(Color.WHITE);
    }

    private boolean fenceInFront(ZuevkaLayout.SceneTile tile) {
        Rectangle b = tile.bounds();
        float leftY = map.height - (b.y + b.height * .96f);
        float rightY = map.height - (b.y + b.height * .66f);
        if (tile.flipX()) { float swap = leftY; leftY = rightY; rightY = swap; }
        float t = MathUtils.clamp((hero.x() - b.x) / Math.max(1f, b.width), 0f, 1f);
        return hero.y() > MathUtils.lerp(leftY, rightY, t);
    }

    private ZuevkaSectorMap.Scenery sceneryAt(Vector2 point) {
        for (int i = sceneryPixels.size() - 1; i >= 0; i--) {
            var prop = map.scenery().get(i);
            float u = (point.x - prop.x()) / prop.width() + .5f;
            float v = 1f - (point.y - prop.y()) / prop.height();
            if (u < 0f || u >= 1f || v < 0f || v >= 1f) continue;
            Pixmap pixels = sceneryPixels.get(i);
            if ((pixels.getPixel((int)(u * pixels.getWidth()), (int)(v * pixels.getHeight())) & 255) >= 128) return prop;
        }
        return null;
    }

    private void drawSceneObjects(boolean foreground) {
        if (gnomeOpacity > 0 && (hero.y() > gnomeY - 30f) == foreground) {
            drawTile(map.layout.gnome());
        }
        GnomeQuest.Bottle bottle = gnomeQuest.target();
        Rectangle porchBottle = map.layout.get("bottle_porch");
        if (bottle == GnomeQuest.Bottle.PORCH && (hero.y() > map.height - porchBottle.y) == foreground) {
            batch.draw(stashBottle, porchBottle.x - 10f, map.height - porchBottle.y, 20f, 47f);
        }
    }

    private void drawRoadLighting() {
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (RoadLamp lamp : roadLamps) {
            float scale = lamp.width() / streetLamp.getWidth();
            float centerX = lamp.x() + lamp.bulbOffsetX(scale);
            float centerY = map.height - lamp.imageY() - lamp.roadOffsetY();
            batch.draw(asphaltLight, centerX - 100f, centerY - 38f, 200f, 76f);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    private void drawLamp(RoadLamp lamp, boolean foreground) {
        float y = map.height - lamp.imageY();
        if ((hero.y() > y) != foreground) return;
        float scale = lamp.width() / streetLamp.getWidth();
        float scaleY = lamp.height() / streetLamp.getHeight();
        float anchor = lamp.facesRight() ? streetLamp.getWidth() - LAMP_BASE_X : LAMP_BASE_X;
        float left = lamp.x() - anchor * scale;
        float top = y + LAMP_BASE_Y * scaleY;
        batch.draw(streetLamp, left, top - lamp.height(), lamp.width(), lamp.height(),
            0, 0, streetLamp.getWidth(), streetLamp.getHeight(), lamp.facesRight(), false);

        float bulbX = lamp.x() + lamp.bulbOffsetX(scale);
        float bulbY = top - LAMP_BULB_Y * scaleY;
        float glowWidth = 340f * scale;
        float glowHeight = 250f * scale;
        batch.draw(lampGlow, bulbX - glowWidth / 2f, bulbY - glowHeight / 2f, glowWidth, glowHeight);
    }

    private static Texture createLampGlow(boolean ground) {
        int size = 96;
        Pixmap pixels = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        try {
            pixels.setBlending(Pixmap.Blending.None);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    float dx = (2f * x + 1f) / size - 1f;
                    float dy = (2f * y + 1f) / size - 1f;
                    float falloff = Math.max(0f, 1f - (float) Math.sqrt(dx * dx + dy * dy));
                    float halo = falloff * falloff;
                    if (ground) {
                        float intensity = falloff * falloff * (3f - 2f * falloff);
                        pixels.drawPixel(x, y, Color.rgba8888(1f, .72f, .32f, .42f * intensity));
                        continue;
                    }
                    float core = (float) Math.pow(falloff, 12);
                    pixels.drawPixel(x, y, Color.rgba8888(1f, .68f + .3f * core,
                        .24f + .65f * core, .48f * halo + .52f * core));
                }
            }
            Texture glow = new Texture(pixels);
            glow.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            return glow;
        } finally {
            pixels.dispose();
        }
    }

    private boolean blocks(Rectangle feet) {
        return place == Place.YARD ? map.blocks(feet) : house.blocks(place, feet);
    }

    private void walkTo(float x, float y, Approach action) {
        if (place == Place.FIRST && house.cat.petting()) house.cat.stop();
        pending = action;
        routeIndex = 0;
        route = action != null && action.reached(hero) ? List.of()
            : place == Place.YARD ? ZuevkaPathfinder.find(map, hero.x(), hero.y(), x, y)
            : ZuevkaPathfinder.find(house.width, house.height, this::blocks, hero.x(), hero.y(), x, y);
    }

    private void stopWalking() {
        pending = null;
        routeIndex = 0;
        route = List.of();
    }

    private void openMenu() {
        cursors.reset();
        gnomeVoice.stop();
        binSounds.stop();
        pause();
        onMenu.run();
    }

    private boolean nearCat() {
        return place == Place.FIRST && stairs == null && letterStage == 0 && questMessageTime <= 0
            && !house.cat.petting() && hero.y() < house.cat.y() + 40
            && Vector2.dst2(hero.x(), hero.y(), house.cat.x(), house.cat.y()) <= 66 * 66;
    }

    private void approachCat() {
        HallCat cat = house.cat;
        if (cat.petting()) return;
        cat.call();
        walkTo(cat.approachX(), cat.y(), new Approach(cat.approachX(), cat.y(), 1f, () -> {
            hero.faceRight();
            closeDialogue();
            cat.pet();
            if (hallQuest.checkTag()) {
                showMessage("Алкосмен: Ага, на жетоне тройка. Барсик, тебя весь дом ищет, а ты тут на полставки сторожем.", 5f, false);
                messageAtCat = true;
            }
        }));
    }

    private Door nearbyDoor() {
        if (letterStage != 0 || questMessageTime > 0 || stairs != null) return null;
        if (place == Place.YARD) {
            return gnomeRevealed && map.entrance != null && map.entrance.inRange(hero.x(), hero.y())
                ? Door.ENTER : null;
        }
        return house.nearby(place, hero.x(), hero.y());
    }

    private void requestDoor(Door door) {
        if (nearbyDoor() == door) {
            // Уже в зоне действия: отменяем старый маршрут и используем дверь на этом кадре.
            walkTo(hero.x(), hero.y(), new Approach(hero.x(), hero.y(), 1, () -> useDoor(door)));
            return;
        }
        if (door == Door.ENTER) {
            var entrance = map.entrance;
            walkTo(entrance.x(), entrance.y(),
                new Approach(entrance.x(), entrance.y(), entrance.radius(), () -> useDoor(door)));
            return;
        }
        Vector2 target = house.approach(door);
        if (door == Door.STAIRS || door == Door.DOWN) {
            // С края площадки не отступаем назад к стандартной точке подхода.
            target.y = Math.max(target.y, hero.y());
        }
        walkTo(target.x, target.y, new Approach(target.x, target.y, 8, () -> useDoor(door)));
    }

    private void enterHouse() {
        firstDrink.stopTrain();
        if (house == null) house = new House13();
        porch.set(hero.x(), hero.y());
        changePlace(Place.FIRST, house.entry);
    }

    private void changePlace(Place destination, Vector2 spawn) {
        stopWalking();
        place = destination;
        hoveringCat = false;
        if (place == Place.YARD) house.silence();
        else if (place != Place.FIRST) house.cat.stop();
        closeDialogue();
        gnomeSelected = nearGnome = false;
        rewardTime = cameraOffsetX = cameraOffsetY = 0;
        gnomeVoice.stop();
        binSounds.stop();
        hero.reset(spawn.x, spawn.y);
        hero.setVisibleHeight(inHall() ? StairWalk.HALL_HEIGHT : 90f);
        cursors.show(Kind.NORMAL);
        follow();
    }

    private void useDoor(Door door) {
        switch (door) {
            case ENTER -> {
                enterHouse();
                house.playDoor(DoorSound.HALL_OPEN);
                train.pass();
            }
            case YARD -> {
                changePlace(Place.YARD, porch);
                house.playDoor(DoorSound.HALL_CLOSE);
            }
            case RETURN -> {
                changePlace(Place.FIRST, house.approach(Door.LEFT));
                house.playDoor(DoorSound.FLAT_CLOSE);
            }
            case STAIRS, DOWN -> {
                closeDialogue();
                house.cat.stop();
                hoveringCat = false;
                stairs = house.climb(place, hero.x(), hero.y());
                cursors.show(Kind.NORMAL);
            }
            case LEFT, RIGHT -> {
                if (place != Place.FIRST || door != Door.LEFT) {
                    knockOnDoor(place == Place.FIRST ? 2 : door == Door.LEFT ? 3 : 4);
                } else if (!bag.hasHouseKey()) {
                    house.playDoor(DoorSound.DOOR_LOCKED);
                    showMessage("Алкосмен: Закрыто. Нужен ключ от квартиры.", 4f, false);
                } else {
                    changePlace(Place.FLAT, house.approach(Door.RETURN));
                    house.playDoor(DoorSound.FLAT_OPEN);
                }
            }
        }
    }

    private void knockOnDoor(int flat) {
        house.playDoor(DoorSound.DOOR_KNOCK);
        HallQuest.Stage before = hallQuest.stage();
        showMessage(hallQuest.neighbor(flat, bag), 6f, false);
        if (flat == 3 && before == HallQuest.Stage.AVAILABLE) {
            questOfferVisible = true;
            Color ink = new Color(.35f, .20f, .06f, 1f);
            offerTitleLayout.setText(hudFont, "Усы, лапы, прописка", ink, 0, Align.left, false);
            offerObjectiveLayout.setText(hudFont, "Найди Барсика. Награда — " + HallQuest.REWARD + " руб.", ink, 0, Align.left, false);
            setChoices(Reply.FIND_CAT, Reply.CAT_LATER);
        } else if (before == HallQuest.Stage.FOUND && hallQuest.stage() == HallQuest.Stage.DONE) {
            rewardText = "Усы, лапы, прописка — выполнено!  +" + HallQuest.REWARD + " руб.";
            rewardTime = 4f;
        }
    }

    private void updateStairs(float delta) {
        if (onMenu != null && Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            openMenu();
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN)) stairs.headToLanding(true);
        else if (Gdx.input.isKeyJustPressed(Input.Keys.UP)) stairs.headToLanding(false);
        hero.walkStairs(stairs, delta);
        place = stairs.floor();
        if (hero.footfall()) footstep();
        float opacity = stairs.fade();
        if (stairs.finished()) {
            stairs = null;
            waitForUpRelease = Gdx.input.isKeyPressed(Input.Keys.UP);
            save(false);
        }
        follow();
        drawWorld();
        if (opacity > 0) {
            shapes.setProjectionMatrix(camera.combined);
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            shapes.begin(ShapeRenderer.ShapeType.Filled);
            shapes.setColor(0, 0, 0, opacity);
            shapes.rect(camera.position.x - VIEW_WIDTH / 2, camera.position.y - VIEW_HEIGHT / 2, VIEW_WIDTH, VIEW_HEIGHT);
            shapes.end();
            Gdx.gl.glDisable(GL20.GL_BLEND);
        }
        drawQuestHud();
    }

    private void searchBin(ZuevkaSectorMap.Scenery bin) {
        boolean playingRhythm = gnomeQuest.playingRhythm();
        showMessage("Алкосмен: " + gnomeQuest.useBin(bin.id()), 4f, false);
        if (playingRhythm) binSounds.hit(bin.id(), gnomeQuest.readyToReturn());
        else binSounds.search();
    }

    private void collectStash(GnomeQuest.Bottle bottle) {
        if (!gnomeQuest.collect(bottle)) return;
        bottleSound.play();
        showMessage(bottle == GnomeQuest.Bottle.PORCH
            ? "Алкосмен: Одна есть. Теперь к бакам."
            : "Алкосмен: Вот и последняя. Пора к гному.", 4f, false);
    }

    private void talkToGnome() {
        boolean offer = gnomeQuest.offersQuest();
        boolean handingIn = gnomeQuest.readyToReturn();
        int before = bag.rubles();
        showMessage(gnomeQuest.talk(), 7f, true);
        questOfferVisible = offer;
        if (!handingIn && !gnomeQuest.finished()) gnomeChoices(false);
        if (offer) {
            if (gnomeQuest.job() == GnomeQuest.Job.STASH) {
                gnomeVoice.stop();
                stashVoice.play(.85f);
            }
            Color ink = new Color(.35f, .20f, .06f, 1f);
            offerTitleLayout.setText(hudFont, gnomeQuest.offerTitle(), ink, 0, Align.left, false);
            offerObjectiveLayout.setText(hudFont, gnomeQuest.offerObjective(), ink, 0, Align.left, false);
        }
        if (handingIn) {
            rewardText = "Задание выполнено!  +" + (bag.rubles() - before) + " руб.    Гном — " + gnomeQuest.reputation();
            rewardTime = 4f;
        } else {
            rewardTime = 0f;
        }
    }

    private void setChoices(Reply... replies) {
        choices.clear();
        for (Reply reply : replies) {
            choices.add(new Choice(reply, new Rectangle(), new GlyphLayout(hudFont, reply.text)));
        }
    }

    private void gnomeChoices(boolean asked) {
        Reply question = asked ? Reply.REPEAT : Reply.ASK;
        if (questOfferVisible) setChoices(Reply.ACCEPT, question, Reply.LATER, Reply.DISMISS);
        else setChoices(Reply.OK, question, Reply.DISMISS);
    }

    private Reply replyAt(Vector2 mouse) {
        for (Choice choice : choices) if (choice.bounds.contains(mouse)) return choice.reply;
        return null;
    }

    private void answer(Reply reply) {
        switch (reply) {
            case FIND_CAT -> {
                hallQuest.accept();
                showMessage(hallQuest.neighbor(3, bag), 5f, false);
                save(false);
            }
            case CAT_LATER -> closeDialogue();
            case ACCEPT -> {
                gnomeQuest.accept();
                talkToGnome();
                save(false);
            }
            case ASK -> {
                stashVoice.stop();
                setDialogueText(gnomeQuest.excuse());
                gnomeChoices(true);
                questMessageTime = 7f;
            }
            case REPEAT -> talkToGnome();
            case OK -> questMessageTime = 0f;
            case LATER -> showMessage("Гном-пиздабол: Да куда я денусь. Я ж у тебя в голове.", 5f, true);
            case DISMISS -> showMessage("Гном-пиздабол: " + gnomeQuest.comeback(), 5f, true);
            case SORRY, RETORT -> {
                String line = reply == Reply.SORRY ? "Да ничего. В следующий раз в соседний люк звоните."
                    : "Да я уже тут! Ты крышку-то за собой закрой!";
                showMessage("Мужик из люка: " + line, 5f, false);
                messageAtManhole = true;
            }
        }
    }

    private void setDialogueText(String text) {
        messageLayout.setText(hudFont, text, new Color(.35f, .20f, .06f, 1f),
            viewport.getWorldWidth() - 250f, Align.left, true);
    }

    private void closeDialogue() {
        if (questOfferVisible && messageAtGnome) stashVoice.stop();
        choices.clear();
        questOfferVisible = false;
        questMessageTime = 0f;
    }

    private void showMessage(String text, float duration, boolean atGnome) {
        closeDialogue();
        int separator = text.indexOf(':');
        String speaker = separator < 0 ? "" : text.substring(0, separator);
        String dialogue = separator < 0 ? text : text.substring(separator + 1).trim();
        speakerLayout.setText(hudFont, speaker, Color.WHITE, 0, Align.left, false);
        setDialogueText(dialogue);
        questMessageTime = duration;
        messageX = hero.x();
        messageY = hero.y();
        messageAtGnome = atGnome;
        messageAtManhole = false;
        messageAtCat = false;
    }

    private void drawGnomeSelection() {
        if (!gnomeSelected) return;
        shapes.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(1f, .85f, .2f, .95f);
        shapes.ellipse(gnomeX - 31f, gnomeY - 35f, 62f, 18f, 32);
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private boolean dialogueVisible() {
        return questMessageTime > 0f && !(messageAtManhole && manhole.opening());
    }

    private void drawQuestMessage(boolean overClose, Reply hoveredReply) {
        if (!dialogueVisible()) return;
        float width = viewport.getWorldWidth() - 120f;
        float height = questMessageHeight();
        float left = camera.position.x - viewport.getWorldWidth() / 2f;
        float bottom = camera.position.y - viewport.getWorldHeight() / 2f;
        float x = left + 60f;
        // Люк у нижнего края карты. Оставляем его открытым для повторных кликов.
        float y = bottom + (messageAtCat ? 315f : messageAtManhole ? 230f : 25f);
        dialogueBounds.set(x, y, width, height + 26f);
        dialogueClose.set(x + width - 68f, y + height - 46f, 36f, 36f);
        shapes.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(.20f, .12f, .06f, .85f);
        shapes.rect(x + 12f, y - 5f, width - 24f, height + 8f);
        shapes.setColor(1f, .94f, .75f, .98f);
        shapes.rect(x + 24f, y, width - 48f, height);
        shapes.triangle(x + 24f, y, x + 24f, y + height, x, y + height / 2f);
        shapes.triangle(x + width - 24f, y, x + width - 24f, y + height, x + width, y + height / 2f);
        shapes.setColor(.27f, .14f, .10f, 1f);
        shapes.rect(x + width / 2f - 145f, y + height - 12f, 290f, 38f);
        shapes.setColor(.78f, .55f, .22f, 1f);
        shapes.rect(x + width / 2f - 150f, y + height - 12f, 6f, 38f);
        shapes.rect(x + width / 2f + 144f, y + height - 12f, 6f, 38f);
        float buttonX = x + 50f;
        for (Choice choice : choices) {
            float buttonWidth = Math.max(140f, choice.label.width + 32f);
            choice.bounds.set(buttonX, y + 14f, buttonWidth, 38f);
            drawButton(choice.bounds, choice.reply == hoveredReply);
            buttonX += buttonWidth + 12f;
        }
        drawButton(dialogueClose, overClose);
        float cx = dialogueClose.x + dialogueClose.width / 2f;
        float cy = dialogueClose.y + dialogueClose.height / 2f;
        shapes.setColor(overClose ? Color.GOLD : Color.WHITE);
        shapes.rectLine(cx - 8f, cy - 8f, cx + 8f, cy + 8f, 2.5f);
        shapes.rectLine(cx - 8f, cy + 8f, cx + 8f, cy - 8f, 2.5f);
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        if (messageAtGnome) {
            batch.setColor(Color.WHITE);
            batch.draw(gnomePortrait, x + width - 210f, y + height - 8f, 190f, 190f);
        } else if (messageAtManhole && manhole.visible()) {
            manhole.drawPortrait(batch, x + width - 210f, y + height - 13f);
        }
        hudFont.setColor(Color.WHITE);
        if (questOfferVisible) {
            hudFont.draw(batch, offerTitleLayout, x + 50f, y + height - 35f);
            hudFont.draw(batch, messageLayout, x + 50f, y + height - 72f);
            hudFont.draw(batch, offerObjectiveLayout, x + 50f, y + 85f);
        } else {
            hudFont.draw(batch, messageLayout, x + 50f, y + height - 40f);
        }
        hudFont.draw(batch, speakerLayout, x + width / 2f - speakerLayout.width / 2f, y + height + 15f);
        for (Choice choice : choices) {
            Rectangle b = choice.bounds;
            hudFont.draw(batch, choice.label, b.x + (b.width - choice.label.width) / 2f,
                b.y + (b.height + choice.label.height) / 2f);
        }
        batch.end();
    }

    private float questMessageHeight() {
        return Math.max(110f, messageLayout.height + (questOfferVisible ? 175f : choices.isEmpty() ? 50f : 110f));
    }

    private boolean isSign(ZuevkaSectorMap.Occluder object) {
        return object.id().equals("street_sign_board") || object.id().equals("street_sign_post");
    }

    private void drawSprite(int index) {
        ZuevkaSectorMap.SceneBottle sprite = map.sprites().get(index);
        if (!sprite.pickup().collected()) {
            batch.draw(spriteRegions.get(index), sprite.x(), sprite.y(), sprite.width(), sprite.height());
        }
    }

    private void drawGlint(float x, float y) {
        float pulse = Math.max(0f, MathUtils.cos(smokeTime * 3.4f));
        float size = 3f + 6f * pulse * pulse;
        shapes.setProjectionMatrix(camera.combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(1f, .79f, .28f, 1f);
        shapes.rect(x - 1, y - size, 2, size * 2);
        shapes.rect(x - size, y - 1, size * 2, 2);
        shapes.setColor(Color.WHITE);
        shapes.rect(x - 2, y - 2, 4, 4);
        shapes.end();
    }

    private void drawControls(boolean overBag, boolean overMap, boolean overMenu) {
        float x = camera.position.x - VIEW_WIDTH / 2f + 12f;
        float y = camera.position.y - VIEW_HEIGHT / 2f + 12f;
        bagButton.set(x, y, 98f, 35f);
        mapButton.set(x + 105f, y, 87f, 35f);
        menuButton.set(x + VIEW_WIDTH - 111f, y, 87f, 35f);
        shapes.setProjectionMatrix(camera.combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        drawButton(bagButton, overBag);
        drawButton(mapButton, overMap);
        if (onMenu != null) drawButton(menuButton, overMenu);
        if (saveNoticeTime > 0) {
            shapes.setColor(.17f, .10f, .06f, 1f);
            shapes.rect(x + 345f, y, 285f, 35f);
        }
        shapes.end();
        batch.begin();
        hudFont.getData().setScale(.82f);
        hudFont.setColor(1f, .91f, .72f, 1f);
        hudFont.draw(batch, "Рюкзак", bagButton.x + 15f, y + 25f);
        hudFont.draw(batch, "Карта", mapButton.x + 15f, y + 25f);
        if (onMenu != null) hudFont.draw(batch, "Меню", menuButton.x + 15f, y + 25f);
        if (saveNoticeTime > 0) {
            if (saveFailed) hudFont.setColor(Color.SALMON);
            hudFont.draw(batch, saveFailed ? "Не удалось сохранить игру" : "Игра сохранена",
                x + 345f, y + 25f, 285f, Align.center, false);
        }
        hudFont.setColor(Color.WHITE);
        hudFont.getData().setScale(1f);
        batch.end();
    }

    private void drawButton(Rectangle bounds, boolean hovered) {
        shapes.setColor(hovered ? Color.GOLD : Color.TAN);
        shapes.rect(bounds.x, bounds.y, bounds.width, bounds.height);
        if (hovered) shapes.setColor(.40f, .24f, .10f, 1f);
        else shapes.setColor(.17f, .10f, .06f, 1f);
        shapes.rect(bounds.x + 1, bounds.y + 1, bounds.width - 2, bounds.height - 2);
    }

    private void drawQuestHud() {
        String objective = rewardTime > 0f ? rewardText
            : place != Place.YARD ? house.location(place, hero.x(), hero.y())
            : !gnomeRevealed ? "Подойди к дому №13" : gnomeQuest.objective();
        if (inHall() && !hallQuest.objective().isEmpty()) objective += "\n" + hallQuest.objective();
        Door door = nearbyDoor();
        if (nearCat()) objective += "\nE  Погладить кота";
        else if (door != null) objective = objective.isEmpty() ? door.hint(place) : objective + "\n" + door.hint(place);
        if (objective.isEmpty()) return;
        if (!displayedObjective.equals(objective)) {
            displayedObjective = objective;
            objectiveLayout.setText(hudFont, objective, rewardTime > 0f ? Color.GOLD : Color.WHITE, 0, Align.left, false);
        }
        float left = camera.position.x - viewport.getWorldWidth() / 2f + 18f;
        float top = camera.position.y + viewport.getWorldHeight() / 2f - 18f;
        shapes.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(.04f, .04f, .04f, .8f);
        shapes.rect(left - 10f, top - objectiveLayout.height - 10f, objectiveLayout.width + 20f, objectiveLayout.height + 20f);
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        hudFont.setColor(Color.WHITE);
        hudFont.draw(batch, objectiveLayout, left, top);
        batch.end();
    }

    private void drawCharacterNames() {
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        hudFont.getData().setScale(.65f);
        drawName(heroNameLayout, hero.x(), hero.y() + hero.visibleHeight() + 16f);
        if (gnomeRevealed) drawName(gnomeNameLayout, gnomeX, map.height - gnomeBounds.y);
        hudFont.getData().setScale(1f);
        hudFont.setColor(Color.WHITE);
        batch.end();
    }

    private void drawName(GlyphLayout name, float x, float y) {
        hudFont.setColor(0f, 0f, 0f, .9f);
        hudFont.draw(batch, name, x - name.width / 2f + 1f, y - 1f);
        hudFont.setColor(Color.WHITE);
        hudFont.draw(batch, name, x - name.width / 2f, y);
    }

    private void drawGnomeMarker() {
        if (!gnomeRevealed || gnomeQuest.finished()) return;
        float x = gnomeX;
        float y = gnomeY + 96f;
        shapes.setProjectionMatrix(camera.combined);
        shapes.identity();
        shapes.translate(x, y, 0f);
        float markerScale = gnomeQuest.offersQuest() ? .7f : .49f;
        shapes.scale(markerScale, markerScale, 1f);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        if (gnomeQuest.offersQuest() || gnomeQuest.readyToReturn()) shapes.setColor(Color.YELLOW);
        else shapes.setColor(.76f, .79f, .84f, 1f);
        shapes.circle(0f, 5f, 5f, 24);
        if (gnomeQuest.offersQuest()) {
            shapes.ellipse(-5f, 18f, 10f, 12f, 24);
            shapes.triangle(-5f, 24f, 5f, 24f, 9f, 53f);
            shapes.triangle(-5f, 24f, 9f, 53f, -9f, 53f);
            shapes.ellipse(-9f, 45f, 18f, 18f, 24);
        } else {
            drawQuestionHook(0f, 0f);
        }
        shapes.end();
        shapes.identity();
    }

    private void drawQuestionHook(float x, float y) {
        float cx = x, cy = y + 41f;
        float prevX = cx - 13f, prevY = cy;
        shapes.circle(prevX, prevY, 4f, 12);
        for (int angle = 165; angle >= -60; angle -= 15) {
            float nextX = cx + 13f * MathUtils.cosDeg(angle);
            float nextY = cy + 14f * MathUtils.sinDeg(angle);
            shapes.rectLine(prevX, prevY, nextX, nextY, 8f);
            shapes.circle(nextX, nextY, 4f, 12);
            prevX = nextX;
            prevY = nextY;
        }
        shapes.rectLine(prevX, prevY, x, y + 24f, 8f);
        shapes.circle(x, y + 24f, 4f, 12);
        shapes.rectLine(x, y + 24f, x, y + 18f, 8f);
        shapes.circle(x, y + 18f, 4f, 12);
    }

    private static ShaderProgram createDetailShader() {
        String vertex = """
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec4 v_color;
            varying vec2 v_texCoords;
            void main() {
                v_color = a_color;
                v_color.a = v_color.a * (255.0 / 254.0);
                v_texCoords = a_texCoord0;
                gl_Position = u_projTrans * a_position;
            }
            """;
        String fragment = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec4 v_color;
            varying vec2 v_texCoords;
            uniform sampler2D u_texture;
            void main() {
                vec4 base = texture2D(u_texture, v_texCoords);
                vec4 soft = texture2D(u_texture, v_texCoords, 1.65);
                // Усиливаем мелкий рельеф, но не контуры прозрачных спрайтов.
                float opaque = smoothstep(0.85, 1.0, min(base.a, soft.a));
                vec3 detail = clamp((base.rgb - soft.rgb) * 0.34, -0.055, 0.055);
                gl_FragColor = v_color * vec4(base.rgb + opaque * detail, base.a);
            }
            """;
        ShaderProgram shader = new ShaderProgram(vertex, fragment);
        if (!shader.isCompiled()) {
            String error = shader.getLog();
            shader.dispose();
            Gdx.app.error("Zuevka", "Detail shader unavailable: " + error);
            return null;
        }
        return shader;
    }

    private void drawDebug(Vector2 mouse) {
        shapes.setProjectionMatrix(camera.combined);
        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(Color.RED);
        for (Polygon collider : map.colliders()) shapes.polygon(collider.getTransformedVertices());
        shapes.setColor(Color.GREEN);
        for (ZuevkaSectorMap.Occluder object : map.occluders()) {
            for (float[] part : object.pieces()) shapes.polygon(part);
            shapes.line(object.x(), object.y(), object.endX(), object.endY());
            shapes.line(object.x() - 6, object.y(), object.x() + 6, object.y());
            shapes.line(object.x(), object.y() - 6, object.x(), object.y() + 6);
        }
        shapes.setColor(Color.MAGENTA);
        for (ZuevkaSectorMap.Flower flower : map.yardFlowers()) {
            shapes.rect(flower.bounds().x, flower.bounds().y, flower.bounds().width, flower.bounds().height);
            shapes.line(flower.x() - 6, flower.y(), flower.x() + 6, flower.y());
            shapes.line(flower.x(), flower.y() - 6, flower.x(), flower.y() + 6);
        }
        shapes.setColor(Color.ORANGE);
        ZuevkaSectorMap.Scenery selectedProp = sceneryAt(mouse);
        int selectedLayer = selectedProp == null ? yardLayerAt(mouse) : -1;
        if (selectedProp != null) {
            shapes.setColor(Color.CYAN);
            shapes.rect(selectedProp.x() - selectedProp.width() / 2f, selectedProp.y(),
                selectedProp.width(), selectedProp.height());
        }
        if (selectedLayer >= 0) {
            SceneLayer layer = yardLayers.get(selectedLayer);
            shapes.setColor(Color.CYAN);
            shapes.rect(layer.x(), map.height - layer.imageY() - layer.height(), layer.width(), layer.height());
        }
        shapes.setColor(Color.ORANGE);
        for (ZuevkaSectorMap.SceneBottle sprite : map.sprites()) {
            if (!sprite.pickup().collected()) shapes.rect(sprite.x(), sprite.y(), sprite.width(), sprite.height());
        }
        hero.drawDebug(shapes);
        shapes.end();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        if (selectedProp != null) {
            debugFont.setColor(Color.CYAN);
            debugFont.draw(batch, selectedProp.image(), selectedProp.x() - selectedProp.width() / 2f,
                selectedProp.y() + selectedProp.height() + 14f);
        }
        if (selectedLayer >= 0) {
            SceneLayer layer = yardLayers.get(selectedLayer);
            debugFont.setColor(Color.CYAN);
            debugFont.draw(batch, layer.id(), layer.x(), map.height - layer.imageY() + 14f);
        }
        debugFont.setColor(Color.RED);
        for (int i = 0; i < map.colliders().size(); i++) {
            Polygon collider = map.colliders().get(i);
            float[] vertices = collider.getTransformedVertices();
            debugFont.draw(batch, map.colliderName(i), vertices[0], vertices[1]);
        }
        debugFont.setColor(Color.GREEN);
        for (ZuevkaSectorMap.Occluder object : map.occluders()) {
            debugFont.draw(batch, object.id(), object.x() + 8, object.y() + 12);
        }
        debugFont.setColor(Color.MAGENTA);
        for (ZuevkaSectorMap.Flower flower : map.yardFlowers()) {
            debugFont.draw(batch, flower.id(), flower.bounds().x, flower.bounds().y + flower.bounds().height);
        }
        debugFont.setColor(Color.ORANGE);
        for (ZuevkaSectorMap.SceneBottle sprite : map.sprites()) {
            if (!sprite.pickup().collected()) {
                debugFont.draw(batch, sprite.id(), sprite.x(), sprite.y() + sprite.height());
            }
        }
        batch.end();
    }

    private int yardLayerAt(Vector2 point) {
        for (int i = yardLayers.size() - 1; i >= 0; i--) {
            SceneLayer layer = yardLayers.get(i);
            float u = (point.x - layer.x()) / layer.width();
            float v = (map.height - point.y - layer.imageY()) / layer.height();
            if (u < 0f || u >= 1f || v < 0f || v >= 1f) continue;
            Pixmap pixels = yardPixels.get(i);
            if ((pixels.getPixel((int) (u * pixels.getWidth()), (int) (v * pixels.getHeight())) & 255) >= 128) return i;
        }
        return -1;
    }

    private void follow() {
        float halfWidth = viewport.getWorldWidth() / 2f;
        float halfHeight = viewport.getWorldHeight() / 2f;
        if (place != Place.YARD) {
            boolean flat = place == Place.FLAT;
            float y = MathUtils.clamp(hero.y() + (flat ? 44 : 104), flat ? 300 : 395, flat ? 755 : 675);
            camera.position.set(flat ? 500 : house.entry.x, y, 0);
            return;
        }
        // Отдельно ограничиваем слежение и сдвиг WASD. У края карты сдвиг не накапливается.
        float baseX = MathUtils.clamp(hero.x(), halfWidth, map.width - halfWidth);
        float baseY = MathUtils.clamp(hero.y(), halfHeight, map.height - halfHeight);
        float x = MathUtils.clamp(baseX + cameraOffsetX, halfWidth, map.width - halfWidth);
        float y = MathUtils.clamp(baseY + cameraOffsetY, halfHeight, map.height - halfHeight);
        cameraOffsetX = x - baseX;
        cameraOffsetY = y - baseY;
        camera.position.set(x, y, 0f);
    }

    @Override public void resize(int width, int height) {
        viewport.update(width, height, true);
        if (hero != null) follow();
    }

    @Override public void dispose() {
        if (cursors != null) cursors.dispose();
        if (gnomeVoice != null) gnomeVoice.dispose();
        if (stashVoice != null) stashVoice.dispose();
        if (train != null) train.dispose();
        if (binSounds != null) binSounds.dispose();
        if (manhole != null) manhole.dispose();
        if (firstDrink != null) firstDrink.dispose();
        if (house != null) house.dispose();
        for (Sound step : footsteps) if (step != null) step.dispose();
        if (hero != null) hero.dispose();
        for (Texture texture : tmxTextures.values()) texture.dispose();
        for (Pixmap pixels : yardPixels) pixels.dispose();
        for (Pixmap pixels : sceneryPixels) pixels.dispose();
        if (gnomePortrait != null) gnomePortrait.dispose();
        if (postcardFront != null) postcardFront.dispose();
        if (postcardBack != null) postcardBack.dispose();
        if (mapEnvelope != null) mapEnvelope.dispose();
        if (worldSectorOne != null) worldSectorOne.dispose();
        if (letterClosed != null) letterClosed.dispose();
        if (letterOpen != null) letterOpen.dispose();
        if (streetLamp != null) streetLamp.dispose();
        if (lampGlow != null) lampGlow.dispose();
        if (asphaltLight != null) asphaltLight.dispose();
        if (bottleAtlas != null) bottleAtlas.dispose();
        if (detailShader != null) detailShader.dispose();
        if (batch != null) batch.dispose();
        if (shapes != null) shapes.dispose();
        if (debugFont != null) debugFont.dispose();
        if (hudFont != null) hudFont.dispose();
        if (bottleSound != null) bottleSound.dispose();
    }
}
