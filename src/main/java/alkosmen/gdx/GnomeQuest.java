package alkosmen.gdx;

/** Small self-contained quest; its state lasts for the current play session. */
final class GnomeQuest {
    enum Stage { MEET, SEARCH, SEARCH_BINS, RETURN, COMPLETE }
    enum Bottle {
        // У крыльца привязка у донышка, у лежащей бутылки — у видимого горлышка.
        PORCH(765, 540), BINS(1276, 746);

        final int x, imageY;
        Bottle(int x, int imageY) {
            this.x = x;
            this.imageY = imageY;
        }
    }
    private Stage stage = Stage.MEET;

    Stage stage() { return stage; }
    Bottle target() {
        return switch (stage) {
            case SEARCH -> Bottle.PORCH;
            case SEARCH_BINS -> Bottle.BINS;
            default -> null;
        };
    }

    String talk() {
        return switch (stage) {
            case MEET -> "Гном-пиздабол: Я две бутылки припрятал, да забыл где. "
                + "Одну вроде у крыльца оставил. Найдёшь её — ищи вторую у мусорных баков. "
                + "Только верни обе, ладно?";
            case SEARCH -> "Гном-пиздабол: Ищи бутылку у крыльца!";
            case SEARCH_BINS -> "Гном-пиздабол: А последнюю я возле мусорных баков оставил.";
            case RETURN -> {
                stage = Stage.COMPLETE;
                yield "Гном-пиздабол: Нашёл! Теперь забор под присмотром!";
            }
            case COMPLETE -> "Гном-пиздабол: Заначка на месте. Ты свой!";
        };
    }

    void accept() {
        if (stage == Stage.MEET) stage = Stage.SEARCH;
    }

    boolean collect(Bottle bottle) {
        if (bottle == null || bottle != target()) return false;
        stage = bottle == Bottle.PORCH ? Stage.SEARCH_BINS : Stage.RETURN;
        return true;
    }

    String objective() {
        return switch (stage) {
            case MEET -> "Нажми на гнома";
            case SEARCH -> "Найди бутылку у крыльца и нажми E";
            case SEARCH_BINS -> "Забери последнюю бутылку у мусорных баков";
            case RETURN -> "Отнеси обе бутылки гному";
            case COMPLETE -> "Заначка возвращена гному!";
        };
    }
}
