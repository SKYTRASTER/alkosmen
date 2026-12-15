package alkosmen.gdx;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/** Рюкзак сектора. Координаты относительно левого верхнего угла панели. */
final class BackpackView {
    private static final Color GOLD = Color.valueOf("F8CF78");
    private static final Color PAPER = Color.valueOf("FFEBC3");
    private static final Color DIM = Color.valueOf("BFA78B");
    private static final Color WOOD = Color.valueOf("302019");
    private static final Color INSET = Color.valueOf("211712");
    private static final Color BRASS = Color.valueOf("A47740");

    private BackpackView() { }

    static void draw(ShapeRenderer shapes, SpriteBatch batch, BitmapFont font, TextureRegion bottle,
                     Texture gnome, ZuevkaBackpack bag, GnomeQuest quest, float x, float y, float w, float h) {
        float top = y + h;
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(BRASS);
        shapes.rect(x, y, w, h);
        shapes.setColor(WOOD);
        shapes.rect(x + 3, y + 3, w - 6, h - 6);
        shapes.setColor(INSET);
        shapes.rect(x + 4, top - 69, w - 8, 65);
        shapes.rect(x + 25, y + 47, w - 50, 78);
        for (int i = 0; i < 3; i++) {
            float row = top - 153 - i * 78;
            shapes.setColor(BRASS);
            shapes.rect(x + 28, row, 66, 66);
            shapes.setColor(INSET);
            shapes.rect(x + 30, row + 2, 62, 62);
        }
        shapes.setColor(GOLD);
        shapes.rectLine(x + w - 30, top - 30, x + w - 14, top - 14, 2);
        shapes.rectLine(x + w - 30, top - 14, x + w - 14, top - 30, 2);
        if (bag.hasHouseKey()) {
            float k = x + 48, v = top - 198;
            shapes.circle(k, v, 10, 20);
            shapes.rect(k, v - 3, 34, 6);
            shapes.rect(k + 28, v - 10, 6, 10);
            shapes.rect(k + 19, v - 8, 5, 8);
            shapes.setColor(INSET);
            shapes.circle(k, v, 5, 16);
        }
        shapes.end();
        batch.begin();
        batch.setColor(Color.WHITE);
        if (bag.bottles() > 0) batch.draw(bottle, x + 50, top - 146, 22, 52);
        if (bag.empties() > 0) {
            batch.setColor(.62f, .85f, .69f, .8f);
            batch.draw(bottle, x + 51, top - 301, 20, 49);
            batch.setColor(Color.WHITE);
        }
        font.setColor(PAPER);
        font.getData().setScale(1.28f);
        font.draw(batch, "Рюкзак", x + 28, top - 20);
        font.getData().setScale(1f);
        font.setColor(GOLD);
        font.draw(batch, bag.rubles() + " руб.", x + w - 171, top - 24);
        if (gnome == null) {
            row(batch, font, x, top - 100, "Бутылка", bag.bottles(), "");
            row(batch, font, x, top - 178, "Ключ от дома №13", 0, "Куда же я его дел?");
            row(batch, font, x, top - 256, "Пустая бутылка", bag.empties(), "");
            font.setColor(PAPER);
            font.draw(batch, "Подойди к дому №13", x + 43, y + 93);
        } else {
            drawQuest(batch, font, gnome, bag, quest, x, y, top);
        }
        font.setColor(PAPER);
        font.draw(batch, "Обыскано баков   " + bag.searchedCount() + "/" + bag.binCount(), x + 395, y + 93);
        font.setColor(Color.WHITE);
        batch.end();
    }

    private static void drawQuest(SpriteBatch batch, BitmapFont font, Texture gnome, ZuevkaBackpack bag,
                                  GnomeQuest quest, float x, float y, float top) {
        batch.draw(gnome, x + 33, y + 49, 78, 78);
        row(batch, font, x, top - 100, "Заначка гнома", bag.bottles(),
            quest.completed() > 0 ? "Обе бутылки возвращены гному" : "Собери обе бутылки и верни гному");
        row(batch, font, x, top - 178, "Ключ от дома №13", bag.hasHouseKey() ? 1 : 0,
            bag.hasHouseKey() ? "Подходит к двери дома. Почтовый ключ внутри."
                : "Гном расскажет о ключе после шести поручений");
        row(batch, font, x, top - 256, "Пустая бутылка", bag.empties(),
            quest.finished() ? "Гном принимает тару по 5 руб. за штуку"
                : "После всех поручений гном даст 5 руб. за штуку");
        font.setColor(GOLD);
        font.draw(batch, "Гном", x + 119, y + 110);
        font.setColor(PAPER);
        font.draw(batch, quest.reputation(), x + 119, y + 79);
        font.getData().setScale(.76f);
        font.setColor(DIM);
        font.draw(batch, "Поручения гнома   " + quest.completed() + "/7", x + 28, y + 29);
        font.getData().setScale(1f);
    }

    private static void row(SpriteBatch batch, BitmapFont font, float x, float y,
                            String name, int count, String description) {
        font.setColor(count > 0 ? PAPER : DIM);
        font.draw(batch, name, x + 115, y);
        font.draw(batch, "x " + count, x + 607, y);
        font.setColor(DIM);
        font.getData().setScale(.78f);
        font.draw(batch, description, x + 115, y - 26);
        font.getData().setScale(1f);
    }
}
