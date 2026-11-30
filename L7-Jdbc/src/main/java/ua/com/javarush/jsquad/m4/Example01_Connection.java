package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Лекція #7 «JDBC».
 * <p>
 * Тема: <b>Підключення до MySQL</b> — {@code DriverManager}, {@code Connection}, JDBC URL.
 * <p>
 * JDBC (Java DataBase Connectivity) — стандарт, за яким Java-програма розмовляє
 * з будь-якою СУБД. У ньому три основні інтерфейси:
 * <ul>
 *     <li>{@code Connection} — з'єднання з базою даних;</li>
 *     <li>{@code Statement} — запит до бази даних;</li>
 *     <li>{@code ResultSet} — результат запиту.</li>
 * </ul>
 * Самі інтерфейси лежать у JDK (пакет {@code java.sql}), а їхню реалізацію для
 * конкретної СУБД приносить бібліотека — JDBC-драйвер. Потрібний драйвер за
 * початком URL обирає {@code DriverManager}.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * jdbc:mysql://localhost:3306/w3schools?ім'я=значення&ім'я=значення
 *
 * try (Connection connection = DriverManager.getConnection(url, user, password)) {
 *     // працюємо з базою
 * }
 * }</pre>
 * Аналогія з життя: JDBC — це стандарт розетки, а драйвер — перехідник під
 * конкретну країну. Праска (твоя програма) завжди має ту саму вилку, а перехідник
 * для MySQL, PostgreSQL чи Oracle береш окремо. URL — адреса на конверті:
 * місто (хост), під'їзд (порт), квартира (база даних).
 * <p>
 * Реальне застосування: з'єднання з БД відкриває будь-який backend — інтернет-магазин,
 * банк, CRM. Hibernate і Spring Data теж усередині відкривають звичайний JDBC
 * {@code Connection}.
 * <p>
 * У лекції було / зараз використовують:
 * <ul>
 *     <li>залежність {@code mysql:mysql-connector-java} — цей артефакт перейменували,
 *     нові версії виходять як {@code com.mysql:mysql-connector-j};</li>
 *     <li>{@code connection.close()} наприкінці {@code main} — якщо запит кине виняток,
 *     до цього рядка справа не дійде і з'єднання зависне. Тому всюди
 *     try-with-resources: він закриє з'єднання за будь-якого фіналу.</li>
 * </ul>
 */
public class Example01_Connection {

    public static void main(String[] args) {

        // === БЛОК 1. Анатомія JDBC URL ===
        // Сценарій: тімлід надіслав у чат рядок підключення до тестової бази.
        // Читаємо його зліва направо — як поштову адресу.

        System.out.println("URL: " + DbConfig.URL);
        System.out.println("  jdbc:mysql  — протокол: за ним DriverManager обирає драйвер");
        System.out.println("  localhost   — хост, на якому працює сервер MySQL");
        System.out.println("  3306        — порт, який слухає сервер");
        System.out.println("  w3schools   — ім'я бази даних (схеми)");
        // URL: jdbc:mysql://localhost:3306/w3schools

        System.out.println();

        // === БЛОК 2. Який драйвер знайшов DriverManager ===
        // Сценарій: додали залежність у pom.xml і хочемо переконатися, що драйвер
        // справді підхопився. Реєструвати його вручну не треба: раніше для цього
        // писали Class.forName("com.mysql.cj.jdbc.Driver"), а з JDBC 4 драйвер
        // реєструється сам, щойно його jar опиняється в classpath.

        DriverManager.drivers()
                .forEach(driver -> System.out.println("Зареєстрований драйвер: " + driver.getClass().getName()));
        // Зареєстрований драйвер: com.mysql.cj.jdbc.Driver

        System.out.println();

        // === БЛОК 3. Перше підключення ===
        // Сценарій: перший робочий день, перевіряємо, чи пускає нас тестова база.
        // Connection — дорогий ресурс (мережа, пам'ять на сервері), тому відкриваємо
        // його в try-with-resources: щойно блок закінчиться, з'єднання закриється.

        Connection savedLink = null;

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

            savedLink = connection;

            System.out.println("З'єднання живе: " + connection.isValid(2));
            System.out.println("База даних:     " + connection.getCatalog());
            System.out.println("Закрите:        " + connection.isClosed());
            // З'єднання живе: true
            // База даних:     w3schools
            // Закрите:        false

            System.out.println();

            // === БЛОК 4. Хто на тому кінці дроту ===
            // Сценарій: запит працює локально, а на сервері падає. Перше питання
            // в такій ситуації — «а яка там версія MySQL і драйвера?».
            // Відповідь дає DatabaseMetaData.

            DatabaseMetaData metaData = connection.getMetaData();

            System.out.println("СУБД:       " + metaData.getDatabaseProductName()
                    + " " + metaData.getDatabaseProductVersion());
            System.out.println("Драйвер:    " + metaData.getDriverName());
            System.out.println("Версія:     " + metaData.getDriverVersion());
            System.out.println("JDBC:       " + metaData.getJDBCMajorVersion()
                    + "." + metaData.getJDBCMinorVersion());
            System.out.println("Користувач: " + metaData.getUserName());
            // СУБД:       MySQL 8.4.13
            // Драйвер:    MySQL Connector/J
            // Версія:     mysql-connector-j-26.10.0 (Revision: fac9201148ebe3f84a5754cb86ebbacaf1cdce7f)
            // JDBC:       4.2
            // Користувач: w3@172.29.0.1
            // (адреса після @ — звідки сервер бачить клієнта; у Docker це адреса шлюзу,
            //  у тебе вона може бути іншою)

        } catch (SQLException e) {
            DbConfig.explain(e);
            return;
        }

        System.out.println();

        // === БЛОК 5. Після try-with-resources з'єднання закрите ===
        // Сценарій: метод зберіг посилання на Connection «на потім». Поза блоком try
        // воно вже нічого не варте: об'єкт є, а з'єднання немає.

        try {
            System.out.println("Закрите після try: " + savedLink.isClosed());
            // Закрите після try: true
        } catch (SQLException e) {
            DbConfig.explain(e);
        }

        System.out.println();

        // === БЛОК 6. Параметри в кінці URL ===
        // Сценарій: сервер у хмарі відповідає повільно, і програма не повинна чекати
        // його вічно. Параметри з'єднання дописують після «?» і розділяють «&» —
        // так само, як у звичайній веб-адресі.
        //   connectTimeout     — скільки мілісекунд чекати на підключення
        //   connectionTimeZone — у якому часовому поясі читати дати (див. Example06)

        String urlWithParams = DbConfig.URL + "?connectTimeout=3000&connectionTimeZone=LOCAL";

        try (Connection connection = DriverManager.getConnection(
                urlWithParams, DbConfig.USER, DbConfig.PASSWORD)) {

            System.out.println("Підключилися з параметрами: " + connection.getMetaData().getURL());
            // Підключилися з параметрами: jdbc:mysql://localhost:3306/w3schools?connectTimeout=3000&connectionTimeZone=LOCAL

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }
}
