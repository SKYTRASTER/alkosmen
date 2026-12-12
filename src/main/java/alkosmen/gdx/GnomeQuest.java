package alkosmen.gdx;

/** Оба поручения гнома используют один рюкзак и выдаются по очереди. */
final class GnomeQuest {
    enum Stage { MEET, SEARCH, SEARCH_BINS, RETURN, KEY_OFFER, FIND_KEY, COMPLETE }
    enum Bottle { PORCH, BINS }
    private static final int BOTTLE_REWARD = 50;
    private static final int KEY_REWARD = 30;
    private final ZuevkaBackpack bag;
    private Stage stage = Stage.MEET;

    GnomeQuest(ZuevkaBackpack bag) { this.bag = bag; }
    Stage stage() { return stage; }
    boolean offersQuest() { return stage == Stage.MEET || stage == Stage.KEY_OFFER; }
    boolean readyToReturn() { return stage == Stage.RETURN || (stage == Stage.FIND_KEY && bag.hasMailKey()); }

    String reputation() {
        return switch (stage) {
            case MEET, SEARCH, SEARCH_BINS, RETURN -> "Незнакомец";
            case KEY_OFFER, FIND_KEY -> "Свой";
            case COMPLETE -> bag.binCount() == 0 ? "Свой" : "Кореш";
        };
    }

    Bottle target() {
        return switch (stage) {
            case SEARCH -> Bottle.PORCH;
            case SEARCH_BINS -> Bottle.BINS;
            default -> null;
        };
    }

    String offerTitle() { return stage == Stage.MEET ? "Заначка гнома" : "Дело почтовое"; }

    String offerObjective() {
        if (stage == Stage.MEET) return "Верни две бутылки. Награда — " + BOTTLE_REWARD + " руб.";
        return (bag.hasMailKey() ? "Отдай найденный ключ." : "Обыщи баки и верни ключ.")
            + " Награда — " + KEY_REWARD + " руб.";
    }

    String talk() {
        return "Гном-пиздабол: " + switch (stage) {
            case MEET -> "Припрятал две бутылки. Одну у левого угла дома, вторую у баков. "
                + "Забор я стерегу, а за заначкой кто присмотрит?";
            case SEARCH -> "Иди налево вдоль дома, к белью на верёвке. Там первая.";
            case SEARCH_BINS -> "У крайнего правого бака глянь. Горлышко торчит.";
            case RETURN -> {
                bag.returnBottles(BOTTLE_REWARD);
                stage = bag.binCount() > 0 ? Stage.KEY_OFFER : Stage.COMPLETE;
                yield "Обе целы! Держи " + BOTTLE_REWARD + " рублей. Ты теперь свой."
                    + (offersQuest() ? " Погоди, ещё дело есть!" : "");
            }
            case KEY_OFFER -> bag.hasMailKey()
                ? "Да у тебя же мой запасной ключ от почтового ящика! Вернёшь?"
                : "Вынес мусор и заодно запасной ключ от почтового ящика. Пошарь в баках, а?";
            case FIND_KEY -> {
                if (!bag.hasMailKey()) yield "На ключе бирка «Почта». Глянь в баках у дороги.";
                bag.returnMailKey(KEY_REWARD);
                stage = Stage.COMPLETE;
                yield "Вот он! Держи " + KEY_REWARD + " рублей, кореш. Теперь бы сам ящик не выкинуть.";
            }
            case COMPLETE -> {
                if (bag.empties() == 0) yield "Здорово, кореш! Забор на месте, почта тоже.";
                int payment = bag.empties() * 5;
                bag.sellEmpties();
                yield "Тару заберу. Вот тебе ещё " + payment + " руб.";
            }
        };
    }

    void accept() {
        if (stage == Stage.MEET) stage = Stage.SEARCH;
        else if (stage == Stage.KEY_OFFER) stage = Stage.FIND_KEY;
    }

    boolean collect(Bottle bottle) {
        if (bottle == null || bottle != target()) return false;
        bag.takeBottle();
        stage = bottle == Bottle.PORCH ? Stage.SEARCH_BINS : Stage.RETURN;
        return true;
    }

    String objective() {
        return switch (stage) {
            case MEET -> "Поговори с гномом у дома №13";
            case SEARCH -> "Заначка 0/2 — у левого угла дома, под бельём";
            case SEARCH_BINS -> "Заначка 1/2 — ищи горлышко у правого бака";
            case RETURN -> "Заначка 2/2 — отнеси бутылки гному";
            case KEY_OFFER, COMPLETE -> "";
            case FIND_KEY -> bag.hasMailKey() ? "Отнеси ключ от почтового ящика гному"
                : "Дело почтовое — обыщи баки у дороги";
        };
    }
}
