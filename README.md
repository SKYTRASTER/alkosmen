# Alkosmen

«Алкосмены» — двухмерная игра на Java и libGDX. Приключение начинается в Зуевке у дома №13.

## Что есть в игре

- «Новая игра» начинает историю с детской фотографии Алкосмена. Вступление можно пропустить кнопкой в правом верхнем углу или клавишей Esc.
- Подойди к дому №13, чтобы встретить гнома и начать цепочку из семи заданий.
- «Меню» ставит игру на паузу. «Продолжить» возвращает героя на прежнее место с рюкзаком и заданиями. Прогресс хранится до выхода из программы.
- В настройках можно выключить музыку меню, развернуть игру на весь экран и открыть тесты сцен.

## Требования

- JDK 21;
- Gradle (или использование `gradlew`/`gradlew.bat` из репозитория);
- Windows/Linux/macOS.

Проект настроен на Java toolchain 21 в `build.gradle`.

## Запуск

Из корня проекта:

```bash
./gradlew run
```

Для Windows PowerShell:

```powershell
.\gradlew.bat run
```

## Windows `.exe`

```powershell
.\gradlew.bat packageWindowsExe
```

Готовое приложение появится в `build/portable/Alkosmen/Alkosmen.exe`. Рядом с ним лежит встроенная Java Runtime, поэтому на целевом Windows-компьютере не нужны Gradle и JDK. Копируй целиком папку `build/portable/Alkosmen`, а не один `.exe`.

Точка входа приложения — `alkosmen.gdx.GdxDesktopLauncher`.

## Управление

Левой кнопкой мыши можно ходить, говорить с персонажами и взаимодействовать с предметами. Стрелки двигают героя, WASD сдвигают камеру. Esc закрывает открытое окно или возвращает в меню. Кнопки рюкзака, карты и меню находятся внизу экрана.

Для проверки [карты Зуевки](src/main/resources/alkosmen/maps/zuevka/sector_01/README.md) без меню используй `./gradlew runZuevkaSector`.

## Прежняя версия на Swing

Для запуска старой игры с ночным рынком и патрулями используй `./gradlew runLegacy` или `.\gradlew.bat runLegacy`. Ниже описаны её управление и файлы.

- движение: `W/A/S/D` или стрелки;
- взаимодействие: `E` или ЛКМ по NPC/точке;
- карта квеста «Тич»: `M`;
- рестарт уровня: `R`.

### Карта и объекты

- `#` - стена (коллизия);
- `.` - пустая клетка;
- `P` - точка спавна игрока;
- `B` - бутылка (цель для сбора);
- `C` - полицейский патруль;
- `E` - выход из уровня, открывается после сбора всех бутылок;
- `N`/`M` - NPC;
- квестовые тексты: `src/main/resources/alkosmen/data/quest_dialogues.tsv`;
- квестовые точки: `src/main/resources/alkosmen/data/quest_steps.tsv`;
- локальное сохранение: SQLite (`%APPDATA%/Alkosmen/save.sqlite` на Windows).

### Конфигурация

Базовые параметры окна читаются из:

- `src/main/resources/alkosmen/config.properties`

Там можно менять размер окна и часть UI-настроек.

### Структура (основное)

- `src/main/java/alkosmen/app/DesktopStartGame.java` - запуск меню и старта игры;
- `src/main/java/alkosmen/Game.java` - игровой цикл, рендер и обработка ввода;
- `src/main/java/alkosmen/game/CopSystem.java` - логика патруля/обнаружения копов;
- `src/main/java/alkosmen/game/GameHudRenderer.java` - отрисовка HUD и overlay;
- `src/main/resources/alkosmen/...` - карты, спрайты, музыка и звуки.
