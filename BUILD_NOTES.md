# Нотатки щодо збірки 26.2

Цей build.gradle відновлено з нуля на основі `fabric.mod.json` (версії MC/Loader/Fabric API,
access widener, mixin-конфіг) та вмісту `META-INF/jars` у вашому попередньому зібраному моді.
Якщо щось не збереться - це найімовірніші причини:

1. **media-player-info** хоститься на GitHub Packages і вимагає авторизації (GitHub-токена),
   щоб Gradle міг його завантажити. Розкоментуйте репозиторій у `build.gradle` і додайте токен
   через `gradle.properties` (`gpr.user`, `gpr.token`) або змінні середовища, або просто
   покладіть jar вручну у папку `libs/` і підключіть його як `files('libs/media-player-info-0.1.0.jar')`.
2. **Версії бібліотек** (player-anim, javassist, kotlin, kotlinx-serialization, jna) взяті
   з назв файлів у `META-INF/jars` вашого готового мода - вони мають збігтися, але якщо Gradle
   не знайде якусь версію на Maven Central / maven.kosmx.dev, скажіть мені точну помилку -
   поправлю координати.
3. **fabric.mod.json, lunarix.mixins.json, mixin.json, client.accesswidener** лежать у
   `src/main/java` замість `src/main/resources` - це нестандартно. Я налаштував Gradle, щоб він
   все одно підхопив ці файли як ресурси, але для охайності варто колись перенести їх у
   `src/main/resources`.
4. Файл `mixin.json` не згаданий у `fabric.mod.json` (там підключений лише
   `lunarix.mixins.json`) - схоже, це старий дублікат, можна видалити, якщо він не потрібен.

## Як зібрати
1. Встановіть JDK 21.
2. Відкрийте проєкт в IntelliJ IDEA як Gradle-проєкт (IDE сама згенерує `gradlew`), або самі
   встановіть Gradle і виконайте `gradle wrapper --gradle-version 8.11`, а потім `./gradlew build`.
3. Готовий мод буде в `build/libs/`.

Якщо збірка впаде з помилкою - скиньте мені повний текст помилки, і я поправлю `build.gradle`.
