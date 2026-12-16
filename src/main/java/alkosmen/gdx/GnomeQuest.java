package alkosmen.gdx;

import java.util.EnumSet;
import java.util.List;

/** Цепочка поручений. Прогресс сохраняется при закрытии окна и повторном разговоре. */
final class GnomeQuest {
    enum Bottle { PORCH, BINS }
    enum Spot { SIGN, NUMBER, MANHOLE, LAUNDRY, HOUSE_KEY }
    enum Job {
        STASH("Заначка гнома", 50, "Свой",
            "Слышь, я тут две бутылочки припрятал. Одну у левого дома, вторую у баков. Ты это... Принеси их мне, а? А то я ж тут забор стерегу.",
            "Верни две бутылки.", "Обе целы! Ты теперь свой. Погоди, ещё дело есть!"),
        BINS("Мусорная ревизия", 30, "Кореш",
            "Выкинул пакет со всем ценным. С каким ещё ценным? Вот ты и выяснишь. Проверь все баки у дороги.",
            "Обыщи все баки.", "Бирка с номером 13! А я уж думал, это номер моей зарплаты."),
        ADDRESS("А где я живу?", 20, "Сосед",
            "На бирке тринадцать. Это мой дом или размер валенок? Глянь название улицы и номер на стене.",
            "Сверь указатель и номер дома.", "Точно мой дом! Валенки у меня сорок второго."),
        CALL("Дворовый телефон", 25, "Связист",
            "Обычная связь тут не ловит. Стучишь три раза по люку на дороге, и тебе снизу отвечают. Попробуй!",
            "Трижды постучи по люку.", "Послал? Значит, связь есть! Только мы, похоже, номером ошиблись."),
        DRUMS("Три тенора", 35, "Маэстро",
            "В люке нам петь отказались. Давай сами! Стучи по бакам — левый, правый, средний.",
            "Повтори ритм на баках.", "Слышал, как собаки подхватили? Вот это я понимаю, оркестр!"),
        FLAG("Большая стирка", 40, "Напарник",
            "А что за оркестр без знамени? Сними платок с верёвки и привяжи к указателю.",
            "Повесь платок на указатель.", "Издалека видно! Это, конечно, мои трусы, но пусть будет флаг."),
        HOUSE("Ключ от квартиры", 50, "Хранитель",
            "Вспомнил! Я у причала на камнях сидел. В кармане дырка, а ключа от квартиры нет. Поищи справа от меня.",
            "Найди ключ у камней и покажи мне.", "Твой ключ! Первый этаж, слева. Или ты и это забыл?");

        final String title, rank, pitch, task, thanks;
        final int reward;
        Job(String title, int reward, String rank, String pitch, String task, String thanks) {
            this.title = title;
            this.reward = reward;
            this.rank = rank;
            this.pitch = pitch;
            this.task = task;
            this.thanks = thanks;
        }
    }

    private final ZuevkaBackpack bag;
    private final List<String> rhythm;
    private final EnumSet<Spot> visited = EnumSet.noneOf(Spot.class);
    private static final Job[] JOBS = Job.values();
    private int completed;
    private boolean active;
    private int knocks;
    private int beats;
    private boolean flagRaised;

    GnomeQuest(ZuevkaBackpack bag) {
        this.bag = bag;
        rhythm = List.of("bin_west", "bin_east", "bin_middle").stream().filter(bag::canSearch).toList();
    }

    void snapshot(ZuevkaSave.State state) {
        state.completed = completed;
        state.active = active;
        state.knocks = knocks;
        state.beats = beats;
        state.flagRaised = flagRaised;
        state.visited = visited.toArray(Spot[]::new);
    }

    void restore(ZuevkaSave.State state) {
        if (state.completed < 0 || state.completed > JOBS.length || (state.completed == JOBS.length && state.active)
                || state.knocks < 0 || state.knocks > 3 || state.beats < 0 || state.beats > rhythm.size()) {
            throw new IllegalArgumentException("Некорректный прогресс поручений гнома");
        }
        completed = state.completed;
        active = state.active;
        knocks = state.knocks;
        beats = state.beats;
        flagRaised = state.flagRaised;
        visited.clear();
        visited.addAll(List.of(state.visited));
    }

    int completed() { return completed; }
    boolean finished() { return completed == JOBS.length; }
    Job job() { return finished() ? null : JOBS[completed]; }
    boolean offersQuest() { return !active && !finished(); }
    boolean flagRaised() { return flagRaised; }
    boolean laundryTaken() { return flagRaised || visited.contains(Spot.LAUNDRY); }
    String reputation() { return completed == 0 ? "Незнакомец" : JOBS[completed - 1].rank; }
    String offerTitle() { return job().title; }
    String offerObjective() { return job().task + " Награда — " + job().reward + " руб."; }

    String excuse() {
        return switch (job()) {
            case STASH -> "Я уже один раз за ними сходил. Поэтому их теперь две, а было шесть.";
            case BINS -> "В прошлый раз я туда залез, а меня увезли. Два дня пешком обратно шёл.";
            case ADDRESS -> "Я без очков только тринадцать вижу. Вчера на автобус сел, думал, домой зашёл.";
            case CALL -> "Он мой стук знает. Я два раза стучу, а он сразу матерится.";
            case DRUMS -> "Я до края бака только лбом достаю. А мне ещё думать сегодня.";
            case FLAG -> "Я на этой верёвке со вчерашнего вечера висел. Ты ж сам меня утром снял.";
            case HOUSE -> "Я там уже на коленях всё облазил. Нашёл рубль, два окурка и повод туда не возвращаться.";
        };
    }

    String comeback() {
        return switch (job()) {
            case STASH -> "Ага. А как пиво кончится, опять начнёшь меня видеть.";
            case BINS -> "Я оттуда. Баки по дороге, если что.";
            case ADDRESS -> "Ты мне хоть улицу скажи, я ж заблужусь.";
            case CALL -> "О, дозвонился уже?";
            case DRUMS -> "Мимо ритма. Давай ещё раз, на третий удар.";
            case FLAG -> "Трусы хоть с верёвки сними. Ветер в мою сторону.";
            case HOUSE -> "Я-то пойду. А ты где ночевать будешь?";
        };
    }

    boolean readyToReturn() {
        return active && switch (job()) {
            case STASH -> bag.bottles() == 2;
            case BINS -> bag.searchedCount() == bag.binCount();
            case ADDRESS -> visited.contains(Spot.SIGN) && visited.contains(Spot.NUMBER);
            case CALL -> knocks == 3;
            case DRUMS -> beats == rhythm.size();
            case FLAG -> flagRaised;
            case HOUSE -> bag.hasHouseKey();
        };
    }

    void accept() {
        if (offersQuest()) active = true;
    }

    String talk() {
        String speaker = "Гном-пиздабол: ";
        if (finished()) {
            if (bag.empties() == 0) return speaker + "Забор на месте, флаг висит. Береги ключ!";
            int payment = bag.empties() * 5;
            bag.sellEmpties();
            return speaker + "Тару заберу. Вот тебе ещё " + payment + " руб.";
        }
        Job current = job();
        if (offersQuest()) return speaker + current.pitch;
        if (!readyToReturn()) return speaker + objective();
        if (current == Job.STASH) bag.returnBottles();
        bag.pay(current.reward);
        completed++;
        active = false;
        return speaker + current.thanks;
    }

    Bottle target() {
        if (!active || job() != Job.STASH || readyToReturn()) return null;
        return bag.bottles() == 0 ? Bottle.PORCH : Bottle.BINS;
    }

    boolean collect(Bottle bottle) {
        if (bottle == null || bottle != target()) return false;
        bag.takeBottle();
        return true;
    }

    boolean playingRhythm() {
        return active && job() == Job.DRUMS && !readyToReturn();
    }

    String useBin(String id) {
        if (playingRhythm()) {
            if (!rhythm.get(beats).equals(id)) {
                beats = 0;
                return "Мимо! Давай сначала.";
            }
            beats++;
            return readyToReturn() ? "Бам! Вдалеке залаяли собаки. На бис просят!" : "Бум! " + beats + "/" + rhythm.size();
        }
        String found = bag.search(id);
        return readyToReturn() && job() == Job.BINS ? found + " Все баки проверены." : found;
    }

    boolean available(Spot spot) {
        if (!active || readyToReturn()) return false;
        return switch (job()) {
            case ADDRESS -> (spot == Spot.SIGN || spot == Spot.NUMBER) && !visited.contains(spot);
            case CALL -> spot == Spot.MANHOLE;
            case FLAG -> spot == (laundryTaken() ? Spot.SIGN : Spot.LAUNDRY);
            case HOUSE -> spot == Spot.HOUSE_KEY;
            default -> false;
        };
    }

    String inspect(Spot spot) {
        if (!available(spot)) return null;
        visited.add(spot);
        return switch (spot) {
            case SIGN -> {
                if (job() == Job.ADDRESS) yield "Улица Хуерлова. Такое название даже я запомню.";
                flagRaised = true;
                yield "Готово. Теперь у улицы ещё и герб есть.";
            }
            case NUMBER -> "На стене номер 13. Прямо как на бирке.";
            case MANHOLE -> switch (++knocks) {
                case 1 -> "Тук. Тишина.";
                case 2 -> "Тук. Кто-то внизу кашлянул.";
                default -> "Мужик из люка: Вы кто такие? Я вас не звал! Идите нахуй!";
            };
            case LAUNDRY -> "Забрал платок. Странно, зачем платку резинка?";
            case HOUSE_KEY -> {
                bag.takeHouseKey();
                yield "На бирке дом №13, квартира №1. Покажу ключ гному.";
            }
        };
    }

    String objective() {
        if (finished()) return "";
        if (!active) return completed == 0 ? "Поговори с гномом у дома №13" : "";
        if (readyToReturn()) return job() == Job.STASH ? "Заначка 2/2 — отнеси бутылки гному"
            : job().title + " — вернись к гному";
        return switch (job()) {
            case STASH -> target() == Bottle.PORCH ? "Заначка 0/2 — у левого угла дома, под бельём"
                : "Заначка 1/2 — ищи горлышко у правого бака";
            case BINS -> "Проверь баки у дороги — " + bag.searchedCount() + "/" + bag.binCount();
            case ADDRESS -> visited.contains(Spot.SIGN) ? "Найди номер на стене слева от двери"
                : visited.contains(Spot.NUMBER) ? "Прочти синий указатель слева от дома" : "Прочти указатель и номер дома";
            case CALL -> "Постучи по люку на дороге ниже ящика — " + knocks + "/3";
            case DRUMS -> "Сыграй на баках — левый, правый, средний. " + beats + "/" + rhythm.size();
            case FLAG -> laundryTaken() ? "Привяжи платок к синему указателю"
                : "Сними платок с бельевой верёвки у дома";
            case HOUSE -> "Ищи ключ от квартиры среди камней у причала";
        };
    }
}
