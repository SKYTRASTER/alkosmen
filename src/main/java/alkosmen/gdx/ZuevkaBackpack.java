package alkosmen.gdx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Содержимое рюкзака и баков в текущей игровой сессии. */
final class ZuevkaBackpack {
    enum Find { TAG, CASH, EMPTY_BOTTLE }
    private final Map<String, Find> bins = new HashMap<>();
    private final int binCount;
    private int rubles;
    private int bottles;
    private int empties;
    private boolean houseKey;

    ZuevkaBackpack(List<ZuevkaSectorMap.Scenery> scenery) {
        var ids = new ArrayList<>(scenery.stream().filter(ZuevkaSectorMap.Scenery::isBin)
            .map(ZuevkaSectorMap.Scenery::id).distinct().toList());
        Collections.shuffle(ids);
        binCount = ids.size();
        for (int i = 0; i < binCount; i++) {
            bins.put(ids.get(i), i == 0 ? Find.TAG : i == 1 ? Find.CASH : Find.EMPTY_BOTTLE);
        }
    }

    void snapshot(ZuevkaSave.State state) {
        state.rubles = rubles;
        state.bottles = bottles;
        state.empties = empties;
        state.houseKey = houseKey;
        state.bins = new HashMap<>(bins);
    }

    void restore(ZuevkaSave.State state) {
        if (state.rubles < 0 || state.bottles < 0 || state.bottles > 2 || state.empties < 0
                || !bins.keySet().containsAll(state.bins.keySet()) || state.bins.containsValue(null)) {
            throw new IllegalArgumentException("Некорректное содержимое рюкзака или баков");
        }
        rubles = state.rubles;
        bottles = state.bottles;
        empties = state.empties;
        houseKey = state.houseKey;
        bins.clear();
        bins.putAll(state.bins);
    }

    int rubles() { return rubles; }
    int bottles() { return bottles; }
    int empties() { return empties; }
    boolean hasHouseKey() { return houseKey; }
    void takeHouseKey() { houseKey = true; }

    int binCount() { return binCount; }
    int searchedCount() { return binCount - bins.size(); }
    boolean canSearch(String id) { return bins.containsKey(id); }

    String search(String id) {
        Find find = bins.remove(id);
        if (find == null) return "Тут я уже копался. Второй раз мусор не родится.";
        return switch (find) {
            case TAG -> "Жестяная бирка с цифрой 13. Прямо как номер моего дома.";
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

    void returnBottles() {
        if (bottles != 2) throw new IllegalStateException("Нужны обе бутылки");
        bottles = 0;
    }

    void pay(int reward) { rubles += reward; }

    void sellEmpties() {
        rubles += empties * 5;
        empties = 0;
    }
}
