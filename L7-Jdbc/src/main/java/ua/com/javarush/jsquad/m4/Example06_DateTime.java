package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Лекція #7 «JDBC».
 * <p>
 * Тема: <b>Дата і час</b> — {@code getObject(колонка, Клас)}, Java DateTime API
 * і часовий пояс з'єднання.
 * <p>
 * JDBC вигадали понад 20 років тому, тому його «рідні» типи дат —
 * {@code java.sql.Date}, {@code java.sql.Time}, {@code java.sql.Timestamp}.
 * Сьогодні з датами працюють через {@code java.time}:
 * <pre>{@code
 * DATE                 LocalDate
 * TIME                 LocalTime
 * DATETIME, TIMESTAMP  LocalDateTime, OffsetDateTime, ZonedDateTime
 * }</pre>
 * Синтаксис:
 * <pre>{@code
 * LocalDate birthDate = results.getObject("BirthDate", LocalDate.class);
 * LocalDateTime createdAt = results.getObject("created_at", LocalDateTime.class);
 * }</pre>
 * Часовий пояс з'єднання задають параметрами в URL:
 * <pre>{@code
 * jdbc:mysql://localhost:3306/w3schools?connectionTimeZone=LOCAL&forceConnectionTimeZoneToSession=true
 *
 * connectionTimeZone                LOCAL | SERVER | назва поясу, напр. Europe/Kyiv
 * forceConnectionTimeZoneToSession  true | false — чи перемкнути сесію на сервері на цей пояс
 * preserveInstants                  true | false — чи перераховувати момент часу між поясами
 * }</pre>
 * Аналогія з життя: дзвінок другові в Нью-Йорк. «Зідзвонимося о 15:00» нічого не
 * означає, доки ви не домовилися, за чиїм годинником. {@code LocalDateTime} — це
 * «15:00» на папірці, {@code OffsetDateTime} — «15:00 за Києвом».
 * <p>
 * Реальне застосування: дата народження, час створення замовлення, термін дії
 * знижки. Помилка з поясами — класика: замовлення, зроблене о 00:30, потрапляє
 * у звіт за вчора, бо сервер живе в UTC.
 * <p>
 * У лекції було / як насправді з актуальним драйвером (перевірено запуском):
 * <ul>
 *     <li>{@code getObject(9, Instant.class)} — драйвер MySQL такого перетворення
 *     не підтримує й кидає виняток. Беремо {@code OffsetDateTime} і викликаємо
 *     {@code toInstant()} — див. блок 4;</li>
 *     <li>значення параметрів за замовчуванням на слайді — SERVER / true / false.
 *     У Connector/J вони інші: {@code connectionTimeZone} не заданий (працює як
 *     LOCAL), {@code forceConnectionTimeZoneToSession=false},
 *     {@code preserveInstants=true}.</li>
 * </ul>
 */
public class Example06_DateTime {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

            String employeesSql = """
                    SELECT FirstName, LastName, BirthDate
                    FROM Employees
                    ORDER BY EmployeeID
                    LIMIT 3
                    """;

            // === БЛОК 1. Старий спосіб: getDate() і java.sql.Date ===
            // Сценарій: успадкований код десятирічної давнини читає дати народження
            // через getDate(). Тип java.sql.Date незручний — ні додати місяць, ні
            // порахувати різницю, тож його одразу перетворюють на LocalDate.

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(employeesSql)) {

                while (results.next()) {
                    Date sqlDate = results.getDate("BirthDate");
                    LocalDate birthDate = sqlDate.toLocalDate();

                    System.out.println(results.getString("FirstName") + ": " + sqlDate
                            + " (" + sqlDate.getClass().getName() + ") -> " + birthDate.getDayOfWeek());
                }
            }
            // Nancy: 1968-12-08 (java.sql.Date) -> SUNDAY
            // Andrew: 1952-02-19 (java.sql.Date) -> TUESDAY
            // Janet: 1963-08-30 (java.sql.Date) -> FRIDAY

            System.out.println();

            // === БЛОК 2. Сучасний спосіб: getObject(колонка, LocalDate.class) ===
            // Сценарій: HR готує список — скільки років працівникам станом на
            // 1 січня 2026 року. З LocalDate вік рахується одним рядком.

            LocalDate reportDate = LocalDate.of(2026, 1, 1);

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(employeesSql)) {

                while (results.next()) {
                    LocalDate birthDate = results.getObject("BirthDate", LocalDate.class);
                    int age = Period.between(birthDate, reportDate).getYears();

                    System.out.println(results.getString("FirstName") + " " + results.getString("LastName")
                            + ": народилася/народився " + birthDate + ", вік — " + age);
                }
            }
            // Nancy Davolio: народилася/народився 1968-12-08, вік — 57
            // Andrew Fuller: народилася/народився 1952-02-19, вік — 73
            // Janet Leverling: народилася/народився 1963-08-30, вік — 62

            System.out.println();

            // === БЛОК 3. DATE, TIME і DATETIME — у типи java.time ===
            // Сценарій: зустріч із клієнтом 15 березня 2025 року о 14:30.
            // У w3schools немає колонок з часом, тому значення створюємо просто
            // в запиті — драйверу байдуже, колонка це чи вираз.

            String meetingSql = """
                    SELECT CAST('2025-03-15' AS DATE) AS meeting_day,
                           CAST('14:30:00' AS TIME) AS meeting_time,
                           CAST('2025-03-15 14:30:00' AS DATETIME) AS meeting_at
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(meetingSql)) {

                if (results.next()) {
                    LocalDate day = results.getObject("meeting_day", LocalDate.class);
                    LocalTime time = results.getObject("meeting_time", LocalTime.class);
                    LocalDateTime at = results.getObject("meeting_at", LocalDateTime.class);

                    System.out.println("LocalDate:     " + day);
                    System.out.println("LocalTime:     " + time);
                    System.out.println("LocalDateTime: " + at);
                    System.out.println("За годину до:  " + at.minusHours(1));
                }
            }
            // LocalDate:     2025-03-15
            // LocalTime:     14:30
            // LocalDateTime: 2025-03-15T14:30
            // За годину до:  2025-03-15T13:30

            System.out.println();

            // === БЛОК 4. Одне значення DATETIME — кілька типів Java ===
            // Сценарій: той самий час зустрічі треба показати користувачеві
            // (LocalDateTime), передати в інший сервіс (OffsetDateTime) і записати
            // в лог як момент часу (Instant).
            // У DATETIME поясу немає, тому драйвер приписує пояс з'єднання —
            // за замовчуванням це пояс твого комп'ютера.

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(meetingSql)) {

                if (results.next()) {
                    LocalDateTime local = results.getObject("meeting_at", LocalDateTime.class);
                    OffsetDateTime offset = results.getObject("meeting_at", OffsetDateTime.class);
                    ZonedDateTime zoned = results.getObject("meeting_at", ZonedDateTime.class);

                    System.out.println("LocalDateTime:  " + local);
                    System.out.println("OffsetDateTime: " + offset);
                    System.out.println("ZonedDateTime:  " + zoned);
                    System.out.println("Instant:        " + offset.toInstant());

                    // Так написано на слайді — і так не працює:
                    try {
                        Instant instant = results.getObject("meeting_at", Instant.class);
                        System.out.println("Сюди не дійдемо: " + instant);
                    } catch (SQLException e) {
                        System.out.println("getObject(..., Instant.class): " + e.getMessage());
                    }
                }
            }
            // Вивід на комп'ютері з поясом Europe/Kyiv (у тебе пояс буде свій):
            // LocalDateTime:  2025-03-15T14:30
            // OffsetDateTime: 2025-03-15T14:30+02:00
            // ZonedDateTime:  2025-03-15T14:30+02:00[Europe/Kyiv]
            // Instant:        2025-03-15T12:30:00Z
            // getObject(..., Instant.class): Conversion not supported for type java.time.Instant

        } catch (SQLException e) {
            DbConfig.explain(e);
            return;
        }

        System.out.println();

        // === БЛОК 5. «Чому час у базі відстає на дві години?» ===
        // Сценарій: тестувальник створив замовлення о 19:05 за Києвом, а в базі
        // стоїть 17:05. Сервер у Docker живе в UTC, і NOW() повертає час сервера.
        // Гірше інше: драйвер вважає, що 17:05 — це час у ТВОЄМУ поясі, тому
        // OffsetDateTime і Instant показують момент на дві години раніше за справжній.

        System.out.println("Зараз за годинником Java: "
                + OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS)
                + ", Instant " + Instant.now().truncatedTo(ChronoUnit.SECONDS));
        System.out.println();

        showServerNow("");
        // Вивід на комп'ютері з поясом Europe/Kyiv (у тебе час і пояс будуть свої):
        // Зараз за годинником Java: 2026-11-30T19:12:36+02:00, Instant 2026-11-30T17:12:36Z
        //
        // Параметри URL: (без параметрів)
        //   пояс сесії на сервері: SYSTEM
        //   NOW() як LocalDateTime:  2026-11-30T17:12:36
        //   NOW() як OffsetDateTime: 2026-11-30T17:12:36+02:00
        //   той самий момент у UTC:  2026-11-30T15:12:36Z
        //   розбіжність із годинником Java: 2 год

        System.out.println();

        // === БЛОК 6. Лікуємо параметрами з'єднання ===
        // Спосіб 1: connectionTimeZone=LOCAL + forceConnectionTimeZoneToSession=true —
        //   драйвер каже серверу: «у цій сесії рахуй час за моїм поясом».
        //   NOW() тепер збігається з годинником на стіні.
        // Спосіб 2: connectionTimeZone=SERVER — драйвер питає пояс у сервера й
        //   розуміє, що 17:05 — це UTC. Цифри ті самі, але момент часу вже правильний.

        showServerNow("?connectionTimeZone=LOCAL&forceConnectionTimeZoneToSession=true");
        // Параметри URL: ?connectionTimeZone=LOCAL&forceConnectionTimeZoneToSession=true
        //   пояс сесії на сервері: Europe/Kyiv
        //   NOW() як LocalDateTime:  2026-11-30T19:12:36
        //   NOW() як OffsetDateTime: 2026-11-30T19:12:36+02:00
        //   той самий момент у UTC:  2026-11-30T17:12:36Z
        //   розбіжність із годинником Java: 0 год

        System.out.println();

        showServerNow("?connectionTimeZone=SERVER");
        // Параметри URL: ?connectionTimeZone=SERVER
        //   пояс сесії на сервері: SYSTEM
        //   NOW() як LocalDateTime:  2026-11-30T17:12:36
        //   NOW() як OffsetDateTime: 2026-11-30T17:12:36Z
        //   той самий момент у UTC:  2026-11-30T17:12:36Z
        //   розбіжність із годинником Java: 0 год
    }

    /** Відкриває з'єднання із заданими параметрами URL і показує, котра година «на думку» бази. */
    private static void showServerNow(String urlParams) {
        String sql = """
                SELECT @@session.time_zone AS session_zone, NOW() AS server_now
                """;

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL + urlParams, DbConfig.USER, DbConfig.PASSWORD);
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(sql)) {

            if (results.next()) {
                LocalDateTime local = results.getObject("server_now", LocalDateTime.class);
                OffsetDateTime offset = results.getObject("server_now", OffsetDateTime.class);

                System.out.println("Параметри URL: " + (urlParams.isEmpty() ? "(без параметрів)" : urlParams));
                System.out.println("  пояс сесії на сервері: " + results.getString("session_zone"));
                System.out.println("  NOW() як LocalDateTime:  " + local);
                System.out.println("  NOW() як OffsetDateTime: " + offset);
                System.out.println("  той самий момент у UTC:  " + offset.toInstant());

                // Порівнюємо з годинником Java; округлюємо, щоб не заважали секунди
                long minutes = Duration.between(offset.toInstant(), Instant.now()).toMinutes();
                System.out.println("  розбіжність із годинником Java: " + Math.round(minutes / 60.0) + " год");
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }
}
