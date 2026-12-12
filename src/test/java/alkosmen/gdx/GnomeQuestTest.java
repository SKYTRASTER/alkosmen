package alkosmen.gdx;

import com.badlogic.gdx.files.FileHandle;
import java.util.List;

public final class GnomeQuestTest {
    public static void main(String[] args) {
        var map = new ZuevkaSectorMap(new FileHandle(
            "src/main/resources/" + ZuevkaSectorMap.BASE + "objects.json"));
        var bins = map.scenery().stream().filter(ZuevkaSectorMap.Scenery::isBin).toList();
        assert bins.size() == 3;
        assert map.entrance != null && !map.entrance.inRange(map.spawnX, map.spawnY);
        var route = ZuevkaPathfinder.find(map, map.spawnX, map.spawnY, map.entrance.x(), map.entrance.y());
        assert !route.isEmpty() && map.entrance.inRange(route.getLast().x, route.getLast().y);
        for (var bin : bins) {
            var path = ZuevkaPathfinder.find(map, map.spawnX, map.spawnY, bin.x(), bin.y() - 23);
            assert !path.isEmpty() && path.getLast().dst(bin.x(), bin.y()) <= 76 : bin.id();
        }
        play(bins, false);
        play(bins, true);
        play(List.of(bins.getFirst()), true);
        System.out.println("Gnome quests, backpack, rewards and sector interactions passed");
    }

    private static void play(List<ZuevkaSectorMap.Scenery> bins, boolean early) {
        var bag = new ZuevkaBackpack(bins);
        var quest = new GnomeQuest(bag);
        int coins = bins.size() > 1 ? 15 : 0;
        int empties = Math.max(0, bins.size() - 2);
        assert quest.target() == null && !quest.collect(GnomeQuest.Bottle.BINS);
        if (early) loot(bag, bins);
        quest.talk();
        assert quest.stage() == GnomeQuest.Stage.MEET && quest.target() == null;
        quest.accept();
        assert quest.target() == GnomeQuest.Bottle.PORCH;
        assert !quest.collect(GnomeQuest.Bottle.BINS);
        assert quest.collect(GnomeQuest.Bottle.PORCH) && !quest.collect(GnomeQuest.Bottle.PORCH);
        assert bag.bottles() == 1 && quest.target() == GnomeQuest.Bottle.BINS;
        assert quest.collect(GnomeQuest.Bottle.BINS) && !quest.collect(GnomeQuest.Bottle.BINS);
        assert quest.stage() == GnomeQuest.Stage.RETURN && bag.bottles() == 2;
        quest.talk();
        assert quest.stage() == GnomeQuest.Stage.KEY_OFFER && quest.target() == null;
        assert bag.bottles() == 0 && quest.reputation().equals("Свой");
        assert quest.objective().isEmpty();
        quest.talk();
        quest.talk();
        assert quest.offersQuest() && bag.rubles() == 50 + (early ? coins : 0);
        quest.accept();
        if (!early) {
            quest.talk();
            assert !quest.readyToReturn() && bag.rubles() == 50;
            loot(bag, bins);
        }
        assert bag.empties() == empties && bag.hasMailKey() && quest.readyToReturn();
        assert bag.rubles() == 50 + coins;
        quest.talk();
        assert quest.stage() == GnomeQuest.Stage.COMPLETE && !bag.hasMailKey();
        assert quest.reputation().equals("Кореш") && quest.objective().isEmpty();
        assert bag.rubles() == 80 + coins;
        quest.accept();
        quest.talk();
        quest.talk();
        assert bag.rubles() == 80 + coins + empties * 5 && bag.empties() == 0;
        assert !quest.offersQuest() && !quest.readyToReturn();
        for (var bin : bins) bag.search(bin.id());
        assert !bag.hasMailKey() && bag.rubles() == 80 + coins + empties * 5 && bag.empties() == 0;
    }

    private static void loot(ZuevkaBackpack bag, List<ZuevkaSectorMap.Scenery> bins) {
        for (var bin : bins) {
            assert bag.canSearch(bin.id());
            bag.search(bin.id());
            assert !bag.canSearch(bin.id());
            bag.search(bin.id());
        }
        assert bag.searchedCount() == bins.size();
    }
}
