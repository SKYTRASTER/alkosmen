package alkosmen.gdx;

/** Усы, лапы, прописка. Поручение соседки не зависит от заданий гнома. */
final class HallQuest {
    enum Stage { AVAILABLE, SEARCHING, FOUND, DONE }
    static final int REWARD = 50;
    private Stage stage = Stage.AVAILABLE;

    Stage stage() { return stage; }

    void accept() {
        if (stage == Stage.AVAILABLE) stage = Stage.SEARCHING;
    }

    boolean checkTag() {
        if (stage != Stage.SEARCHING) return false;
        stage = Stage.FOUND;
        return true;
    }

    String objective() {
        return switch (stage) {
            case SEARCHING -> "Найди Барсика и проверь жетон на ошейнике";
            case FOUND -> "Скажи Зое Петровне, где Барсик — кв. №3";
            default -> "";
        };
    }

    String neighbor(int flat, ZuevkaBackpack bag) {
        return switch (flat) {
            case 2 -> stage == Stage.SEARCHING
                ? "Соседка: Да вон он, у моего порога! Почеши за ухом, тогда и жетон даст поглядеть."
                : "Соседка: Если ты насчёт кота, то он сам сюда приходит. Я только сметану выставляю.";
            case 3 -> switch (stage) {
                case AVAILABLE -> "Зоя Петровна: У меня Барсик пропал. Погляди в подъезде, а? На жетоне у него тройка. Только скажи, где он. Тащить не надо, он кусается.";
                case SEARCHING -> "Зоя Петровна: Спроси Михалыча из четвёртой. Он с утра на площадке курил, мог видеть.";
                case FOUND -> {
                    bag.pay(REWARD);
                    stage = Stage.DONE;
                    yield "Зоя Петровна: Опять у второй? Я ему дома минтай, а он там сметану ест! Держи " + REWARD + " рублей, выручил.";
                }
                case DONE -> "Зоя Петровна: Барсик теперь на два дома живёт. А за квартиру я одна плачу.";
            };
            case 4 -> switch (stage) {
                case AVAILABLE -> "Михалыч: Ты к Зое? Третья дверь напротив. Она с утра кота ищет.";
                case SEARCHING -> "Михалыч: Барсик внизу, у второй квартиры. За ухом почеши — он сразу шею подставит.";
                case FOUND, DONE -> "Михалыч: Везёт Барсику. Два обеда, а на работу не ходит.";
            };
            default -> throw new IllegalArgumentException("Нет соседей в квартире " + flat);
        };
    }

    void snapshot(ZuevkaSave.State state) { state.hallQuest = stage; }
    void restore(ZuevkaSave.State state) { stage = state.hallQuest; }
}
