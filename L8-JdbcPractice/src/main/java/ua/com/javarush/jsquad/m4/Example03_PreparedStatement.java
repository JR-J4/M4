package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>PreparedStatement</b> — «підготовлений» запит з параметрами.
 * <p>
 * Запит пишуть один раз, а на місцях, куди підставляються значення, ставлять
 * знаки питання {@code ?}. Значення задають окремо методами {@code setXxx()} —
 * драйвер сам подбає про лапки, екранування й формат дат.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * String sql = "SELECT * FROM Customers WHERE Country = ? AND City = ?";
 *
 * try (PreparedStatement statement = connection.prepareStatement(sql)) {
 *     statement.setString(1, "Germany");   // номери параметрів — з 1, а не з 0
 *     statement.setString(2, "Berlin");
 *
 *     try (ResultSet results = statement.executeQuery()) {   // без рядка SQL!
 *         ...
 *     }
 * }
 * }</pre>
 * Методи для параметрів: {@code setString()}, {@code setInt()}, {@code setLong()},
 * {@code setDouble()}, {@code setBigDecimal()}, {@code setBoolean()},
 * {@code setNull()}, {@code setObject()} (зокрема для {@code LocalDate}).
 * <p>
 * Аналогія з життя: бланк у банку. Форма надрукована заздалегідь, у ній є порожні
 * клітинки «ПІБ», «Сума», «Дата». Клієнт лише заповнює клітинки — переписати
 * сам бланк він не може.
 * <p>
 * Реальне застосування: будь-який запит з даними від користувача — пошук товарів,
 * вхід на сайт, фільтри каталогу, збереження форми. На практиці звичайний
 * {@code Statement} з даними користувача не використовують узагалі: це і зручніше,
 * і захищає від SQL-ін'єкцій ({@link Example04_SqlInjection}).
 * <p>
 * Блоки 1–3 і 5 читають w3schools, блок 4 працює на власній таблиці
 * {@code l8_contact} (сам створює і видаляє).
 */
public class Example03_PreparedStatement {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

            // === БЛОК 1. Один параметр ===
            // Сценарій: менеджер з продажу у Німеччині хоче бачити список своїх
            // клієнтів. Країна приходить з фільтра на сторінці — підставляємо її
            // через ?, а не вклеюємо в текст запиту.

            String byCountry = """
                    SELECT CustomerName, City
                    FROM Customers
                    WHERE Country = ?
                    ORDER BY CustomerName
                    LIMIT 4
                    """;

            try (PreparedStatement statement = connection.prepareStatement(byCountry)) {
                statement.setString(1, "Germany");

                try (ResultSet results = statement.executeQuery()) {
                    while (results.next()) {
                        System.out.println(results.getString("CustomerName") + " — " + results.getString("City"));
                    }
                }
            }
            // Alfreds Futterkiste — Berlin
            // Blauer See Delikatessen — Mannheim
            // Die Wandernde Kuh — Stuttgart
            // Drachenblut Delikatessend — Aachen

            System.out.println();

            // === БЛОК 2. Кілька параметрів різних типів ===
            // Сценарій: фільтр каталогу «Категорія: напої, ціна до 15».
            // Номер параметра — його позиція в запиті, рахуючи з 1.

            String byCategoryAndPrice = """
                    SELECT ProductName, Price
                    FROM Products
                    WHERE CategoryID = ?
                      AND Price < ?
                    ORDER BY Price
                    """;

            try (PreparedStatement statement = connection.prepareStatement(byCategoryAndPrice)) {
                statement.setInt(1, 1);        // перший ?  — CategoryID
                statement.setDouble(2, 15.0);  // другий ?  — Price

                try (ResultSet results = statement.executeQuery()) {
                    while (results.next()) {
                        System.out.println(results.getString("ProductName") + ": " + results.getDouble("Price"));
                    }
                }
            }
            // Guaraná Fantástica: 4.5
            // Rhönbräu Klosterbier: 7.75
            // Sasquatch Ale: 14.0
            // Laughing Lumberjack Lager: 14.0

            System.out.println();

            // === БЛОК 3. Один запит — багато разів ===
            // Сценарій: звіт «скільки клієнтів у кожній країні зі списку».
            // Запит підготували один раз, далі лише міняємо параметр і виконуємо.
            // Сервер не розбирає SQL щоразу заново, а код не дублюється.

            String countByCountry = """
                    SELECT COUNT(*)
                    FROM Customers
                    WHERE Country = ?
                    """;

            String[] countries = {"Mexico", "Italy", "Poland", "Ukraine"};

            try (PreparedStatement statement = connection.prepareStatement(countByCountry)) {
                for (String country : countries) {
                    statement.setString(1, country);

                    try (ResultSet results = statement.executeQuery()) {
                        results.next();
                        System.out.println(country + ": " + results.getInt(1));
                    }
                }
            }
            // Mexico: 5
            // Italy: 3
            // Poland: 1
            // Ukraine: 0

            System.out.println();

            // === БЛОК 4. INSERT: NULL, дата і згенерований ключ ===
            // Сценарій: форма «Залишити контакт». Телефон необов'язковий —
            // якщо його немає, пишемо NULL через setNull(). Дату передаємо як
            // LocalDate через setObject(). Після вставки хочемо знати id нового
            // запису — просимо драйвер повернути згенеровані ключі.

            try (Statement ddl = connection.createStatement()) {
                ddl.executeUpdate("DROP TABLE IF EXISTS l8_contact");
                ddl.executeUpdate("""
                        CREATE TABLE l8_contact (
                            id         INT PRIMARY KEY AUTO_INCREMENT,
                            first_name VARCHAR(50) NOT NULL,
                            phone      VARCHAR(20),
                            created    DATE NOT NULL
                        )
                        """);

                try {
                    String insert = "INSERT INTO l8_contact (first_name, phone, created) VALUES (?, ?, ?)";

                    String[] names = {"Олена", "Тарас"};
                    String[] phones = {"+380501234567", null};

                    try (PreparedStatement statement = connection.prepareStatement(
                            insert, Statement.RETURN_GENERATED_KEYS)) {

                        for (int i = 0; i < names.length; i++) {
                            statement.setString(1, names[i]);

                            if (phones[i] == null) {
                                statement.setNull(2, Types.VARCHAR);
                            } else {
                                statement.setString(2, phones[i]);
                            }

                            statement.setObject(3, LocalDate.of(2026, 12, 3));

                            int inserted = statement.executeUpdate();

                            try (ResultSet keys = statement.getGeneratedKeys()) {
                                keys.next();
                                System.out.println("Додано рядків: " + inserted + ", новий id = " + keys.getInt(1));
                            }
                        }
                    }

                    try (ResultSet results = ddl.executeQuery("SELECT * FROM l8_contact ORDER BY id")) {
                        while (results.next()) {
                            System.out.println(results.getInt("id") + ". " + results.getString("first_name")
                                    + ", телефон: " + results.getString("phone")
                                    + ", дата: " + results.getObject("created", LocalDate.class));
                        }
                    }
                } finally {
                    ddl.executeUpdate("DROP TABLE IF EXISTS l8_contact");
                }
            }
            // Додано рядків: 1, новий id = 1
            // Додано рядків: 1, новий id = 2
            // 1. Олена, телефон: +380501234567, дата: 2026-12-03
            // 2. Тарас, телефон: null, дата: 2026-12-03

            System.out.println();

            // === БЛОК 5. LIKE з параметром ===
            // Сценарій: рядок пошуку на сайті — користувач ввів «choc».
            // Символи % додаємо до значення параметра, а не в SQL: «LIKE '%?%'»
            // не спрацює, бо ? у лапках — це просто знак питання, а не параметр.

            String search = """
                    SELECT ProductName
                    FROM Products
                    WHERE ProductName LIKE ?
                    """;

            String userInput = "choc";

            try (PreparedStatement statement = connection.prepareStatement(search)) {
                statement.setString(1, "%" + userInput + "%");

                try (ResultSet results = statement.executeQuery()) {
                    while (results.next()) {
                        System.out.println(results.getString("ProductName"));
                    }
                }
            }
            // Teatime Chocolate Biscuits
            // Chocolade

            System.out.println();

            // === БЛОК 6. Типові помилки ===
            // Сценарій: три помилки, які роблять усі, хто вперше пише PreparedStatement.

            // 6.1. Нумерація з 0, як у масивах
            try (PreparedStatement statement = connection.prepareStatement(byCountry)) {
                statement.setString(0, "Germany");
            } catch (SQLException e) {
                System.out.println("setString(0, ...): " + e.getMessage());
            }
            // setString(0, ...): Parameter index out of range (0 < 1 ).

            // 6.2. Забули задати один з параметрів
            try (PreparedStatement statement = connection.prepareStatement(byCategoryAndPrice)) {
                statement.setInt(1, 1);
                statement.executeQuery();
            } catch (SQLException e) {
                System.out.println("Пропущено параметр: " + e.getMessage());
            }
            // Пропущено параметр: No value specified for parameter 2

            // 6.3. Параметром не можна підставити ім'я таблиці чи колонки —
            // лише значення. Драйвер підставить 'Products' у лапках, як рядок.
            try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM ?")) {
                statement.setString(1, "Products");
                statement.executeQuery();
            } catch (SQLException e) {
                System.out.println("Таблиця як параметр: " + e.getMessage());
            }
            // Таблиця як параметр: You have an error in your SQL syntax; ... near ''Products'' at line 1

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }
}
