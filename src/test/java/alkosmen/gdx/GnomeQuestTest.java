package alkosmen.gdx;

import com.badlogic.gdx.files.FileHandle;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import alkosmen.gdx.GnomeQuest.Job;
import alkosmen.gdx.GnomeQuest.Spot;

public final class GnomeQuestTest {
    public static void main(String[] args) throws IOException {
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
        var landmarks = new GnomeLandmarks(map);
        assert landmarks.all().size() == Spot.values().length;
        for (var point : landmarks.all()) {
            var path = ZuevkaPathfinder.find(map, map.spawnX, map.spawnY, point.x(), point.y());
            assert !path.isEmpty() && path.getLast().dst(point.x(), point.y()) <= point.radius() : point.spot();
        }
        play(bins, false);
        play(bins, true);
        play(List.of(bins.getFirst()), true);
        saveAndResume(bins);
        hallQuest(bins);
        System.out.println("Gnome quests, backpack, rewards and sector interactions passed");
    }

    private static void hallQuest(List<ZuevkaSectorMap.Scenery> bins) throws IOException {
        var dir = Files.createTempDirectory("house13-test-");
        var file = dir.resolve("zuevka.json");
        try {
            var store = new ZuevkaSave(file);
            // Сохранение до появления побочного задания.
            Files.writeString(file, "{\"version\":1,\"bins\":{},\"visited\":[],\"rubles\":17}");
            var state = store.read();
            var hall = new HallQuest();
            var bag = new ZuevkaBackpack(bins);
            hall.restore(state);
            bag.restore(state);
            assert hall.stage() == HallQuest.Stage.AVAILABLE;
            assert !hall.checkTag() : "Поглаживание до задания не должно засчитываться";
            hall.neighbor(3, bag);
            assert hall.stage() == HallQuest.Stage.AVAILABLE : "Задание взято без согласия";
            hall.accept();
            hall.neighbor(3, bag);
            assert bag.rubles() == 17;
            hall.snapshot(state);
            store.write(state, true);
            hall = new HallQuest();
            hall.restore(store.read());
            assert hall.stage() == HallQuest.Stage.SEARCHING;
            assert hall.neighbor(4, bag).contains("Барсик");
            assert hall.checkTag() && !hall.checkTag();
            hall.neighbor(2, bag);
            hall.neighbor(4, bag);
            assert bag.rubles() == 17 : "Платит только Зоя Петровна";
            hall.snapshot(state);
            store.write(state, true);
            hall = new HallQuest();
            hall.restore(store.read());
            assert hall.stage() == HallQuest.Stage.FOUND;
            hall.neighbor(3, bag);
            assert bag.rubles() == 67 && hall.objective().isEmpty();
            hall.snapshot(state);
            bag.snapshot(state);
            store.write(state, true);
            var loaded = new ZuevkaSave(file).read();
            bag = new ZuevkaBackpack(bins);
            hall = new HallQuest();
            bag.restore(loaded);
            hall.restore(loaded);
            hall.accept();
            assert !hall.checkTag();
            hall.neighbor(3, bag);
            assert hall.stage() == HallQuest.Stage.DONE && bag.rubles() == 67 : "Повторная выплата";
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }

    private static void saveAndResume(List<ZuevkaSectorMap.Scenery> bins) throws IOException {
        var dir = Files.createTempDirectory("zuevka-test-");
        var path = dir.resolve("zuevka.json");
        try {
            var store = new ZuevkaSave(path);
            assert !store.exists();
            var bag = new ZuevkaBackpack(bins);
            var quest = new GnomeQuest(bag);
            quest.accept();
            quest.collect(GnomeQuest.Bottle.PORCH);
            bag.search("bin_west");
            var state = new ZuevkaSave.State();
            state.x = 746.25f;
            state.y = 182.75f;
            state.gnomeRevealed = true;
            bag.snapshot(state);
            quest.snapshot(state);
            store.write(state, true);

            var saved = new ZuevkaSave(path).read();
            assert saved.x == state.x && saved.y == state.y && saved.gnomeRevealed;
            var restored = new ZuevkaBackpack(bins);
            var resumed = new GnomeQuest(restored);
            restored.restore(saved);
            resumed.restore(saved);
            assert resumed.target() == GnomeQuest.Bottle.BINS && restored.bottles() == 1;
            assert !restored.canSearch("bin_west");
            for (var bin : bins) assert bag.search(bin.id()).equals(restored.search(bin.id()));
            assert restored.rubles() == 15 && restored.empties() == 1;
            resumed.collect(GnomeQuest.Bottle.BINS);
            resumed.talk();
            resumed.accept();
            resumed.talk();
            resumed.accept();
            resumed.inspect(Spot.NUMBER);
            resumed.inspect(Spot.SIGN);
            resumed.talk();
            resumed.accept();
            resumed.inspect(Spot.MANHOLE);
            resumed.inspect(Spot.MANHOLE);
            restored.snapshot(state);
            resumed.snapshot(state);
            store.write(state, false);
            saved = new ZuevkaSave(path).read();
            bag = new ZuevkaBackpack(bins);
            quest = new GnomeQuest(bag);
            bag.restore(saved);
            quest.restore(saved);
            assert quest.job() == Job.CALL && !quest.readyToReturn();
            quest.inspect(Spot.MANHOLE);
            handIn(quest, bag, 25);
            quest.accept();
            quest.useBin("bin_west");
            assert quest.objective().endsWith("1/3");
            assert bag.rubles() == 140 && bag.searchedCount() == 3;
        } finally {
            Files.deleteIfExists(path);
            Files.deleteIfExists(dir);
        }
    }

    private static void play(List<ZuevkaSectorMap.Scenery> bins, boolean early) {
        var bag = new ZuevkaBackpack(bins);
        var quest = new GnomeQuest(bag);
        int coins = bins.size() > 1 ? 15 : 0;
        int empties = Math.max(0, bins.size() - 2);
        assert quest.target() == null && !quest.collect(GnomeQuest.Bottle.BINS);
        if (early) loot(bag, bins);
        quest.talk();
        assert quest.job() == Job.STASH && quest.offersQuest() && quest.target() == null;
        quest.accept();
        assert quest.target() == GnomeQuest.Bottle.PORCH;
        assert !quest.collect(GnomeQuest.Bottle.BINS);
        assert quest.collect(GnomeQuest.Bottle.PORCH) && !quest.collect(GnomeQuest.Bottle.PORCH);
        assert bag.bottles() == 1 && quest.target() == GnomeQuest.Bottle.BINS;
        assert quest.collect(GnomeQuest.Bottle.BINS) && !quest.collect(GnomeQuest.Bottle.BINS);
        assert quest.readyToReturn() && bag.bottles() == 2;
        quest.talk();
        assert quest.job() == Job.BINS && quest.offersQuest() && quest.target() == null;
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
        assert bag.empties() == empties && !bag.hasHouseKey() && quest.readyToReturn();
        assert bag.rubles() == 50 + coins;
        quest.talk();
        assert quest.reputation().equals("Кореш") && quest.objective().isEmpty();
        assert bag.rubles() == 80 + coins;

        accept(quest, Job.ADDRESS);
        assert quest.inspect(Spot.NUMBER) != null && quest.inspect(Spot.NUMBER) == null;
        quest.talk();
        assert !quest.readyToReturn() && bag.rubles() == 80 + coins;
        assert quest.inspect(Spot.SIGN) != null;
        handIn(quest, bag, 20);

        accept(quest, Job.CALL);
        assert quest.inspect(Spot.MANHOLE).startsWith("Тук") && !quest.readyToReturn();
        assert quest.inspect(Spot.MANHOLE).startsWith("Тук") && !quest.readyToReturn();
        assert quest.inspect(Spot.MANHOLE).equals("Мужик из люка: Вы кто такие? Я вас не звал! Идите нахуй!");
        assert quest.inspect(Spot.MANHOLE) == null;
        handIn(quest, bag, 25);

        assert !quest.playingRhythm();
        accept(quest, Job.DRUMS);
        assert quest.playingRhythm();
        if (bins.size() == 3) {
            quest.useBin("bin_west");
            quest.useBin("bin_middle");
            assert !quest.readyToReturn() && quest.playingRhythm();
            quest.useBin("bin_west");
            quest.useBin("bin_east");
            quest.useBin("bin_middle");
        } else quest.useBin(bins.getFirst().id());
        assert !quest.playingRhythm() && quest.readyToReturn();
        handIn(quest, bag, 35);

        accept(quest, Job.FLAG);
        assert quest.inspect(Spot.SIGN) == null && !quest.flagRaised();
        assert quest.inspect(Spot.LAUNDRY) != null;
        assert quest.inspect(Spot.SIGN) != null && quest.flagRaised();
        handIn(quest, bag, 40);

        assert quest.completed() == 6 && !quest.available(Spot.HOUSE_KEY);
        accept(quest, Job.HOUSE);
        assert !bag.hasHouseKey() && quest.available(Spot.HOUSE_KEY);
        assert quest.inspect(Spot.HOUSE_KEY) != null && bag.hasHouseKey();
        assert !quest.available(Spot.HOUSE_KEY) && quest.inspect(Spot.HOUSE_KEY) == null;
        handIn(quest, bag, 50);
        assert quest.finished() && bag.hasHouseKey() && quest.objective().isEmpty();
        quest.accept();
        quest.talk();
        quest.talk();
        assert bag.rubles() == 250 + coins + empties * 5 && bag.empties() == 0;
        assert !quest.offersQuest() && !quest.readyToReturn();
        for (var bin : bins) bag.search(bin.id());
        assert bag.hasHouseKey() && bag.rubles() == 250 + coins + empties * 5 && bag.empties() == 0;
    }

    private static void accept(GnomeQuest quest, Job expected) {
        assert quest.job() == expected && quest.offersQuest() && !quest.readyToReturn();
        assert quest.inspect(Spot.HOUSE_KEY) == null;
        quest.talk();
        quest.talk();
        assert quest.offersQuest();
        quest.accept();
        assert !quest.offersQuest() && !quest.objective().isEmpty();
    }

    private static void handIn(GnomeQuest quest, ZuevkaBackpack bag, int reward) {
        int before = bag.rubles();
        assert quest.readyToReturn() && !quest.available(Spot.HOUSE_KEY);
        quest.talk();
        assert bag.rubles() == before + reward && !quest.readyToReturn();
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
