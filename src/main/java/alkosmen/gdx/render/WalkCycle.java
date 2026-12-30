package alkosmen.gdx.render;

/** Distance-driven gait: blocked movement stops the feet, faster movement speeds them up. */
public final class WalkCycle {
    private static final float IDLE_FRAME_SECONDS = 0.2f;
    private final int frameCount;
    private final int idleFrameCount;
    private double phase;
    private float idleTime;
    private boolean moving;
    private boolean footfall;
    private boolean rested = true;

    public WalkCycle(int frameCount) {
        this(frameCount, frameCount);
    }

    public WalkCycle(int frameCount, int idleFrameCount) {
        if (frameCount < 1 || idleFrameCount < 1) {
            throw new IllegalArgumentException("Frame count must be positive");
        }
        this.frameCount = frameCount;
        this.idleFrameCount = idleFrameCount;
    }

    public void advance(float distance, float cycleDistance) {
        if (!Float.isFinite(distance) || distance < 0f
            || !Float.isFinite(cycleDistance) || cycleDistance <= 0f) {
            throw new IllegalArgumentException("Invalid walk distance");
        }
        if (distance <= 0.0001f) {
            return;
        }
        phase = (phase + (double) distance / cycleDistance) % 1.0;
    }

    /** Advance one visible frame on a fresh directional key press. */
    public void step() {
        phase = (frameIndex() + 1) % frameCount / (double) frameCount;
    }

    public int frameIndex() {
        // Floating-point error can leave the last step just below a whole cycle.
        return (int) (phase * frameCount + 1e-7) % frameCount;
    }

    public void update(float delta, float distance, float cycleDistance) {
        footfall = false;
        if (distance > 0.0001f) {
            if (rested) {
                phase = 0;
                step();
                rested = false;
            }
            // The feet pass each other at phase zero. Heel strikes are at 1/4 and 3/4.
            int previous = supportFoot();
            advance(distance, cycleDistance);
            footfall = previous != supportFoot() || distance >= cycleDistance * .5f;
            idleTime = 0f;
            moving = true;
        } else if (moving) {
            // The first stopped frame always uses the neutral directional pose.
            moving = false;
        } else {
            idleTime += Math.max(0f, delta);
            if (idleTime >= IDLE_FRAME_SECONDS) rested = true;
            idleTime %= idleFrameCount * IDLE_FRAME_SECONDS;
        }
    }

    /** One tread per heel strike, regardless of how far apart the treads look in perspective. */
    public void stairStep(float previous, float current) {
        // При развороте ноги по-прежнему идут вперёд, а номера ступеней убывают.
        boolean reverse = current < previous;
        phase = (.25 + .5 * (reverse ? 2 - current % 2 : current)) % 1;
        footfall = reverse ? Math.ceil(current) < Math.ceil(previous) : (int) current > (int) previous;
        idleTime = 0;
        rested = false;
        moving = true;
    }

    private int supportFoot() { return (int) (phase * 2 + .5 + 1e-7) % 2; }

    public boolean footfall() { return footfall; }

    public boolean moving() {
        return moving;
    }

    public int idleFrameIndex() {
        return Math.min(idleFrameCount - 1, (int) (idleTime / IDLE_FRAME_SECONDS));
    }

    public void reset() {
        rested = true;
        footfall = false;
        phase = 0f;
        idleTime = 0f;
        moving = false;
    }
}
