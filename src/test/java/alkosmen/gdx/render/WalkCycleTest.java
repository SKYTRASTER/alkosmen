package alkosmen.gdx.render;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import javax.imageio.ImageIO;

/** Standalone regression checks: run with java -ea, no graphics context required. */
public final class WalkCycleTest {
    public static void main(String[] args) throws IOException {
        checkWalkSheets();
        checkFootfalls();
        WalkCycle at30Fps = new WalkCycle(6);
        WalkCycle at120Fps = new WalkCycle(6);
        for (int i = 0; i < 15; i++) at30Fps.advance(135f / 30f, 122.4f);
        for (int i = 0; i < 60; i++) at120Fps.advance(135f / 120f, 122.4f);
        assert at30Fps.frameIndex() == at120Fps.frameIndex() : "Gait depends on FPS";
        assert at30Fps.frameIndex() == 3 : "Incorrect distance-driven frame";
        int frameBeforeStop = at30Fps.frameIndex();
        at30Fps.advance(0f, 122.4f);
        assert at30Fps.frameIndex() == frameBeforeStop : "No movement must preserve the gait phase";
        WalkCycle tapped = new WalkCycle(6);
        tapped.step();
        assert tapped.frameIndex() == 1 : "A quick tap must change the frame";
        tapped.advance(0f, 122.4f);
        assert tapped.frameIndex() == 1 : "Releasing the key must freeze the frame";
        for (int i = 0; i < 5; i++) tapped.step();
        assert tapped.frameIndex() == 0 : "Taps must wrap around the cycle";
        WalkCycle wrapped = new WalkCycle(6);
        wrapped.advance(122.4f * 2.25f, 122.4f);
        assert wrapped.frameIndex() == 1 : "Multi-cycle wrap failed";
        wrapped.reset();
        assert wrapped.frameIndex() == 0;

        WalkCycle playback = new WalkCycle(6);
        playback.update(0.21f, 0f, 122.4f);
        assert !playback.moving() && playback.idleFrameIndex() == 1;
        playback.update(0.01f, 1f, 122.4f);
        assert playback.moving() && playback.frameIndex() == 1;
        playback.update(0.15f, 122.4f / 2f, 122.4f);
        assert playback.moving() && playback.frameIndex() == 4 : "The opposite leg did not advance";
        playback.update(0.25f, 0f, 122.4f);
        assert !playback.moving() && playback.idleFrameIndex() == 0 : "Stop must select neutral idle";
        playback.update(0.21f, 0f, 122.4f);
        assert playback.idleFrameIndex() == 1 && playback.frameIndex() == 4;
        playback.reset();
        assert !playback.moving() && playback.idleFrameIndex() == 0 && playback.frameIndex() == 0;
        try {
            wrapped.advance(1f, 0f);
            throw new AssertionError("Invalid cycle distance accepted");
        } catch (IllegalArgumentException expected) {
            // Expected.
        }
        System.out.println("WalkCycle checks passed");
    }

    private static void checkFootfalls() {
        for (int fps : new int[]{30, 60, 120}) {
            WalkCycle cycle = new WalkCycle(24, 6);
            int strikes = 0;
            for (int i = 0; i < fps; i++) {
                cycle.update(1f / fps, 120f / fps, 60f);
                if (cycle.footfall()) strikes++;
            }
            assert strikes == 4 : "Two strides must produce four steps at " + fps;
            assert cycle.frameIndex() == 1 : "Gait changed with frame rate";
            for (int i = 0; i < fps * 3; i++) {
                cycle.update(1f / fps, 0, 60f);
                assert !cycle.footfall() && !cycle.moving();
                assert cycle.idleFrameIndex() < 6 : "Idle used a walking frame";
            }
        }
        var cycle = new WalkCycle(24, 6);
        for (int i = 0; i < 24; i++) {
            cycle.update(1f / 60, 1, 24);
            assert cycle.frameIndex() == (i + 2) % 24 : "Skipped walking frame " + i;
            assert cycle.footfall() == (cycle.frameIndex() == 6 || cycle.frameIndex() == 18);
        }
    }

    private static void checkWalkSheets() throws IOException {
        int w = AlkosmenWalkAnimation.WIDTH, h = AlkosmenWalkAnimation.HEIGHT;
        int columns = AlkosmenWalkAnimation.COLUMNS;
        for (var facing : AlkosmenWalkAnimation.Facing.values()) {
            var sheet = ImageIO.read(WalkCycleTest.class.getResource("/" + facing.walkPath()));
            assert sheet.getWidth() == w * columns && sheet.getHeight() == h * 3;
            var hashes = new HashSet<Integer>();
            for (int i = 0; i < AlkosmenWalkAnimation.WALK_FRAMES; i++) {
                int[] pixels = sheet.getRGB(i % columns * w, i / columns * h, w, h, null, 0, w);
                assert hashes.add(Arrays.hashCode(pixels)) : facing + " duplicate frame " + i;
                int bottom = -1;
                for (int p = 0; p < pixels.length; p++) {
                    if ((pixels[p] >>> 24) <= 12) continue;
                    bottom = p / w;
                    assert p % w >= 8 && p % w < w - 8 && bottom >= 8 : facing + " cropped frame " + i;
                }
                assert bottom >= 346 && bottom < h - 8 : facing + " feet off baseline " + i;
            }
        }
    }
}
