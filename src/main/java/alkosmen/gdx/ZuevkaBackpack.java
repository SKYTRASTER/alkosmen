package alkosmen.gdx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Содержимое рюкзака и баков в текущей игровой сессии. */
final class ZuevkaBackpack {
    private enum Find { MAIL_KEY, CASH, EMPTY_BOTTLE }
    private final Map<String, Find> bins = new HashMap<>();
    private final int binCount;
    private int rubles;
    private int bottles;
    private int empties;
    private boolean mailKey;

    ZuevkaBackpack(List<ZuevkaSectorMap.Scenery> scenery) {
        var ids = new ArrayList<>(scenery.stream().filter(ZuevkaSectorMap.Scenery::isBin)
            .map(ZuevkaSectorMap.Scenery::id).distinct().toList());
        Collections.shuffle(ids);
        binCount = ids.size();
        // Ключ всегда в доступном баке, даже если часть баков убрали в Tiled.
        for (int i = 0; i < binCount; i++) {
            bins.put(ids.get(i), i == 0 ? Find.MAIL_KEY : i == 1 ? Find.CASH : Find.EMPTY_BOTTLE);
        }
    }

    int rubles() { return rubles; }
    int bottles() { return bottles; }
    int empties() { return empties; }
    boolean hasMailKey() { return mailKey; }
    int binCount() { return binCount; }
    int searchedCount() { return binCount - bins.size(); }
    boolean canSearch(String id) { return bins.containsKey(id); }

    String search(String id) {
        Find find = bins.remove(id);
        if (find == null) return "Тут я уже копался. Второй раз мусор не родится.";
        return switch (find) {
            case MAIL_KEY -> {
                mailKey = true;
                yield "Ключ с биркой «Почта». Надо показать гному.";
            }
            case CASH -> {
                rubles += 15;
                yield "Опа, 15 рублей! А говорят, денег в мусоре нет.";
            }
            case EMPTY_BOTTLE -> {
                empties++;
                yield "Пустая бутылка. Хоть тару сдам.";
            }
        };
    }

    void takeBottle() { bottles++; }

    void returnBottles(int reward) {
        if (bottles != 2) throw new IllegalStateException("Нужны обе бутылки");
        bottles = 0;
        rubles += reward;
    }

    void returnMailKey(int reward) {
        if (!mailKey) throw new IllegalStateException("Нет ключа от почты");
        mailKey = false;
        rubles += reward;
    }

    void sellEmpties() {
        rubles += empties * 5;
        empties = 0;
    }
}
