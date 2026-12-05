# Аналіз журналів Java 25 та Kotlin

Лабораторна робота №5. Варіант 1: ІО-41, позиція 08; за правилом Study `4108 % 3 = 1`.

Java-репозиторій повертає фрагменти журналів, які Kotlin паралельно читає у віртуальних потоках. JSpecify позначає відсутній фрагмент nullable. `HybridApp` викликає статичне JVM-представлення extension-функції та фасад `CompletableFuture` з типовими межами 0–5. Закривайте `ServerTelemetryProcessor` після використання.

З JDK 25:

```sh
./gradlew build
./gradlew test
./gradlew run
javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/*.class | grep 'major version'
javap -p -classpath build/classes/kotlin/main ua.kpi.comsys.polyglot.kotlin.ServerTelemetryProcessor
```

Очікувана major version — 69. Тести викликають фасад з Java, перевіряють перекриття трьох читань, тип потоків, порожній фрагмент, межі та причину помилки читання.
