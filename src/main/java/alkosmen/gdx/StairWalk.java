package alkosmen.gdx;

import alkosmen.gdx.House13.Place;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;

/** Одна непрерывная последовательность шагов для двух ракурсов подъезда. */
final class StairWalk {
    // Уровни ступеней от верха рисунка 400×780. До первой — два шага с площадки.
    private static final int[] FIRST = {380, 360, 340, 320, 301, 282, 264, 246, 229, 212, 195, 178, 164};
    private static final int[] SECOND = {375, 362, 347, 334, 322, 310, 300, 290};
    private static final float STEP_SECONDS = .25f;
    static final float HALL_HEIGHT = 133f;

    private final Rectangle hall;
    private final Place from, to;
    private final Vector2 start, end;
    private final int turn, total;
    private double elapsed;
    private boolean returning;
    private float step;
    private final Vector2 feet = new Vector2();

    StairWalk(Rectangle hall, Place from, Vector2 start, Vector2 end) {
        this.hall = hall;
        this.from = from;
        this.to = from == Place.FIRST ? Place.SECOND : Place.FIRST;
        this.start = start;
        this.end = end;
        turn = levels(from).length + 1;
        total = turn + levels(to).length + 1;
        feet.set(start);
    }

    private static int[] levels(Place floor) {
        return floor == Place.FIRST ? FIRST : SECOND;
    }

    static boolean atEntrance(Rectangle door, float x, float y) {
        float margin = AlkosmenPlayer.BODY_WIDTH / 2;
        return x >= door.x + margin && x <= door.x + door.width - margin
            // Обе точки выхода должны попадать в зону повторного входа.
            && y >= door.y - 52 && y <= door.y;
    }

    // Направление задаётся относительно видимой площадки, а не номера этажа.
    void headToLanding(boolean towardLanding) {
        returning = towardLanding != pastTurn();
    }

    void advance(float delta) {
        elapsed = Math.clamp(elapsed + (returning ? -delta : delta), 0, total * STEP_SECONDS);
        step = (float) (elapsed / STEP_SECONDS);
        int[] levels = levels(floor());
        Vector2 landing = pastTurn() ? end : start;
        float depth = pastTurn() ? total - step : step;
        int i = Math.min((int) depth, levels.length);
        float t = depth - i;
        // Немного замедляем перенос веса при постановке стопы, без остановки на ступени.
        t = MathUtils.lerp(t, t * t * (3 - 2 * t), .4f);
        float y0 = treadY(levels, i, landing.y);
        float y1 = treadY(levels, i + 1, landing.y);
        // К началу марша выравниваемся по его оси, у поворота остаёмся за перилами.
        float center = floor() == Place.FIRST ? 126 : 249;
        float far = floor() == Place.FIRST ? 134 : 249;
        float axis = MathUtils.lerp(center, far, depth / (levels.length + 1));
        feet.x = MathUtils.lerp(landing.x, hall.x + axis * hall.width / 400f, Math.min(1, depth / 2));
        feet.y = MathUtils.lerp(y0, y1, t);
    }

    private float treadY(int[] levels, int i, float landingY) {
        if (i == 0) return landingY;
        float y = hall.y + hall.height - levels[Math.max(0, i - 2)] * hall.height / 780f;
        return i == 1 ? (landingY + y) / 2 : y;
    }

    private boolean pastTurn() { return step >= turn; }
    Place floor() { return pastTurn() ? to : from; }
    boolean arriving() { return pastTurn() != returning; }
    boolean finished() { return returning ? step <= 0 : step >= total; }
    float step() { return step; }
    Vector2 feet() { return feet; }
    float fade() { return Math.max(0, 1 - Math.abs(step - turn) / 2); }

    float height() {
        float depth = pastTurn() ? (total - step) / (total - turn) : step / turn;
        return MathUtils.lerp(HALL_HEIGHT, 104f, depth);
    }
}
