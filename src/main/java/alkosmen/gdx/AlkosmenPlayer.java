package alkosmen.gdx;

import alkosmen.gdx.render.CharacterRenderMetrics;
import alkosmen.gdx.render.AlkosmenWalkAnimation;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;

import java.util.function.Predicate;

/**
 * Reusable player entity for Alkosmen.
 *
 * <p>The world position is the point between the character's feet. Movement,
 * animation, collision body and sprite rendering live here instead of inside
 * an individual scene.</p>
 */
public final class AlkosmenPlayer implements Disposable {
    public static final float DEFAULT_SPEED = 135f;
    public static final float DEFAULT_VISIBLE_HEIGHT = 170f;
    public static final float BODY_WIDTH = 36f;
    public static final float BODY_HEIGHT = 26f;

    private final AlkosmenWalkAnimation animation;
    private final Rectangle collisionBody = new Rectangle();

    private float x;
    private float y;
    private float speed = DEFAULT_SPEED;
    private float visibleHeight = DEFAULT_VISIBLE_HEIGHT;
    private Direction direction = Direction.DOWN;
    private CharacterRenderMetrics.Placement placement;

    public AlkosmenPlayer(float spawnX, float spawnY) {
        x = spawnX;
        y = spawnY;

        animation = new AlkosmenWalkAnimation();
        updateCollisionBody();
    }

    /**
     * Reads WASD/arrows and moves the player.
     *
     * @param delta frame delta
     * @param blocked returns true when the proposed player collision body is blocked
     */
    public void update(float delta, Predicate<Rectangle> blocked) {
        updateKeyboard(delta, blocked, true, true);
    }

    public void updateArrows(float delta, Predicate<Rectangle> blocked) {
        updateArrows(delta, blocked, true);
    }

    void updateArrows(float delta, Predicate<Rectangle> blocked, boolean allowUp) {
        updateKeyboard(delta, blocked, false, allowUp);
    }

    private void updateKeyboard(float delta, Predicate<Rectangle> blocked, boolean wasd, boolean allowUp) {
        float moveX = 0f;
        float moveY = 0f;

        if ((wasd && Gdx.input.isKeyPressed(Input.Keys.A)) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) {
            moveX -= 1f;
        }
        if ((wasd && Gdx.input.isKeyPressed(Input.Keys.D)) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) {
            moveX += 1f;
        }
        if ((wasd && Gdx.input.isKeyPressed(Input.Keys.W)) || (allowUp && Gdx.input.isKeyPressed(Input.Keys.UP))) {
            moveY += 1f;
        }
        if ((wasd && Gdx.input.isKeyPressed(Input.Keys.S)) || Gdx.input.isKeyPressed(Input.Keys.DOWN)) {
            moveY -= 1f;
        }

        move(delta, blocked, moveX, moveY, false);
    }

    /** Moves toward a point without changing the existing keyboard controls. */
    public void moveToward(float delta, Predicate<Rectangle> blocked, float targetX, float targetY) {
        float dx = targetX - x, dy = targetY - y;
        float distance = (float) Math.hypot(dx, dy);
        if (distance < .001f) {
            move(delta, blocked, 0f, 0f, true);
        } else {
            move(Math.min(delta, distance / speed), blocked, dx / distance, dy / distance, true);
        }
    }

    private void move(float delta, Predicate<Rectangle> blocked, float moveX, float moveY, boolean diagonal) {
        if (moveX == 0f && moveY == 0f) {
            animation.update(delta, 0f, visibleHeight);
            return;
        }

        // Horizontal input takes precedence when both axes are pressed.
        if (Math.abs(moveX) >= Math.abs(moveY)) {
            direction = moveX < 0f ? Direction.LEFT : Direction.RIGHT;
            if (!diagonal) moveY = 0f;
        } else {
            direction = moveY < 0f ? Direction.DOWN : Direction.UP;
        }

        float nextX = x + moveX * speed * delta;
        float nextY = y + moveY * speed * delta;
        float actualDistance = 0f;
        if (!blocked.test(footprint(nextX, nextY))) {
            actualDistance = (float) Math.hypot(nextX - x, nextY - y);
            x = nextX;
            y = nextY;
            updateCollisionBody();
        }
        animation.update(delta, actualDistance, visibleHeight);
    }

    void walkStairs(StairWalk stairs, float delta) {
        float previous = stairs.step();
        stairs.advance(delta);
        x = stairs.feet().x;
        y = stairs.feet().y;
        updateCollisionBody();
        direction = stairs.arriving() ? Direction.DOWN : Direction.UP;
        visibleHeight = stairs.height();
        animation.stairStep(previous, stairs.step());
    }

    public CharacterRenderMetrics.Placement render(SpriteBatch batch) {
        AlkosmenWalkAnimation.Facing facing = switch (direction) {
            case LEFT -> AlkosmenWalkAnimation.Facing.LEFT;
            case RIGHT -> AlkosmenWalkAnimation.Facing.RIGHT;
            case UP -> AlkosmenWalkAnimation.Facing.UP;
            case DOWN, IDLE -> AlkosmenWalkAnimation.Facing.DOWN;
        };
        placement = animation.draw(batch, facing, animation.moving(), x, y, visibleHeight);
        return placement;
    }

    public void drawDebug(ShapeRenderer shapes) {
        shapes.rect(collisionBody.x, collisionBody.y, collisionBody.width, collisionBody.height);
        CharacterRenderMetrics.drawDebug(shapes, placement);
    }

    public void reset(float spawnX, float spawnY) {
        x = spawnX;
        y = spawnY;
        animation.reset();
        direction = Direction.DOWN;
        updateCollisionBody();
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    public boolean footfall() {
        return animation.footfall();
    }

    public float speed() {
        return speed;
    }

    public void setSpeed(float speed) {
        this.speed = Math.max(0f, speed);
    }

    public float visibleHeight() {
        return visibleHeight;
    }

    public void setVisibleHeight(float visibleHeight) {
        this.visibleHeight = Math.max(1f, visibleHeight);
    }

    public Rectangle collisionBody() {
        return collisionBody;
    }

    public CharacterRenderMetrics.Placement placement() {
        return placement;
    }

    public Direction direction() {
        return direction;
    }

    void faceRight() {
        animation.reset();
        direction = Direction.RIGHT;
    }

    static Rectangle footprint(float footX, float footY) {
        return new Rectangle(footX - BODY_WIDTH / 2f, footY - BODY_HEIGHT / 2f,
            BODY_WIDTH, BODY_HEIGHT);
    }

    private void updateCollisionBody() {
        collisionBody.set(x - BODY_WIDTH / 2f, y - BODY_HEIGHT / 2f, BODY_WIDTH, BODY_HEIGHT);
    }

    @Override
    public void dispose() {
        animation.dispose();
    }

    public enum Direction {
        LEFT, RIGHT, IDLE, UP, DOWN
    }
}
