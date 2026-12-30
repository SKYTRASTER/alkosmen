package alkosmen.gdx.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;

import java.util.ArrayList;
import java.util.List;

/** Shared Alkosmen animation for Zuevka, New Park and the walk preview. */
public final class AlkosmenWalkAnimation implements Disposable {
    static final int COLUMNS = 8, WALK_FRAMES = 24, IDLE_FRAMES = 6;
    static final int WIDTH = 256, HEIGHT = 384;
    static final float STRIDE = .64f;
    static final String BASE_PATH = "alkosmen/ui/alkosmen";
    // All poses share one pelvis axis and ground plane. Swinging limbs must not recenter the body.
    private static final CharacterRenderMetrics.FrameMetrics WALK_ANCHOR =
        new CharacterRenderMetrics.FrameMetrics(WIDTH, HEIGHT, 0, 20, WIDTH, 340, 360);

    private final List<Texture> textures = new ArrayList<>();
    private final TextureRegion[][] walk = new TextureRegion[Facing.values().length][WALK_FRAMES];
    private final TextureRegion[][] idle = new TextureRegion[Facing.values().length][IDLE_FRAMES];
    private final CharacterRenderMetrics.FrameMetrics[][] idleMetrics =
        new CharacterRenderMetrics.FrameMetrics[Facing.values().length][IDLE_FRAMES];
    private final WalkCycle cycle = new WalkCycle(WALK_FRAMES, IDLE_FRAMES);

    public AlkosmenWalkAnimation() {
        try {
            for (Facing facing : Facing.values()) {
                int row = facing.ordinal();
                String path = facing.walkPath();
                Texture sheet = IllustrationTexture.load(path);
                textures.add(sheet);
                if (sheet.getWidth() != WIDTH * COLUMNS || sheet.getHeight() != HEIGHT * (WALK_FRAMES / COLUMNS)) {
                    throw new IllegalStateException("Unexpected walk sheet size: " + path);
                }
                for (int i = 0; i < WALK_FRAMES; i++) {
                    walk[row][i] = new TextureRegion(sheet, i % COLUMNS * WIDTH, i / COLUMNS * HEIGHT, WIDTH, HEIGHT);
                }
                for (int i = 0; i < IDLE_FRAMES; i++) {
                    String file = BASE_PATH + "/idle_" + facing.view + "/0" + i + ".png";
                    Pixmap pixels = new Pixmap(Gdx.files.internal(file));
                    try {
                        idleMetrics[row][i] = CharacterRenderMetrics.scan(
                            pixels, 0, 0, pixels.getWidth(), pixels.getHeight());
                        Texture texture = IllustrationTexture.load(pixels);
                        textures.add(texture);
                        idle[row][i] = new TextureRegion(texture);
                    } finally {
                        pixels.dispose();
                    }
                }
            }
        } catch (RuntimeException exception) {
            dispose();
            throw exception;
        }
    }

    public void update(float delta, float actualDistance, float visibleHeight) {
        cycle.update(delta, actualDistance, visibleHeight * STRIDE);
    }

    public void stairStep(float previous, float current) { cycle.stairStep(previous, current); }
    public boolean moving() { return cycle.moving(); }
    public boolean footfall() { return cycle.footfall(); }
    public void reset() { cycle.reset(); }

    public CharacterRenderMetrics.Placement draw(
        SpriteBatch batch, Facing facing, boolean moving,
        float footX, float footY, float visibleHeight
    ) {
        int row = facing.ordinal();
        if (moving) {
            return CharacterRenderMetrics.draw(batch, walk[row][cycle.frameIndex()], WALK_ANCHOR,
                footX, footY, visibleHeight, false);
        }
        int i = cycle.idleFrameIndex();
        return CharacterRenderMetrics.draw(batch, idle[row][i], idleMetrics[row][i],
            footX, footY, visibleHeight, false);
    }

    @Override
    public void dispose() {
        for (Texture texture : textures) texture.dispose();
        textures.clear();
    }

    public enum Facing {
        LEFT("left"), RIGHT("right"), UP("back"), DOWN("front");

        private final String view;
        Facing(String view) { this.view = view; }
        String walkPath() { return BASE_PATH + "/walk_cycle/" + view + ".png"; }
    }
}
