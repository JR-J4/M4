package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Лекція #7 «JDBC».
 * <p>
 * Тема: <b>ResultSetMetaData</b> — дані про сам результат: скільки колонок,
 * як вони називаються і якого типу.
 * <p>
 * Досі ми знали наперед, які колонки поверне запит. {@code ResultSetMetaData}
 * потрібен, коли код цього НЕ знає: запит ввів користувач або метод має
 * надрукувати будь-яку таблицю.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * ResultSetMetaData metaData = results.getMetaData();
 *
 * metaData.getColumnCount()         кількість колонок
 * metaData.getColumnName(i)         ім'я колонки в таблиці
 * metaData.getColumnLabel(i)        псевдонім з AS (якщо його немає — ім'я колонки)
 * metaData.getColumnType(i)         тип колонки: числовий код з java.sql.Types
 * metaData.getColumnTypeName(i)     тип колонки: назва в СУБД
 * metaData.getColumnClassName(i)    Java-клас, який поверне getObject(i)
 * metaData.getTableName(i)          з якої таблиці колонка
 * metaData.getCatalogName(i)        з якої бази даних
 * metaData.isAutoIncrement(i)       чи це AUTO_INCREMENT
 * metaData.isNullable(i)            чи може містити NULL
 * }</pre>
 * Аналогія з життя: шапка таблиці в Excel. Рядки — це дані, а шапка каже, що
 * лежить у кожному стовпчику. Без шапки «42» може бути і віком, і ціною, і номером
 * квартири.
 * <p>
 * Реальне застосування: SQL-консоль в IntelliJ IDEA малює таблицю для будь-якого
 * запиту саме так. Експорт у CSV або Excel, адмін-панелі, а також Hibernate, який
 * розкладає колонки по полях об'єкта, — усі читають метадані.
 * <p>
 * У лекції {@code getColumnLabel()} описано як «description колонки». Точніше — це
 * псевдонім з {@code AS}, тобто та назва, яку побачить користувач.
 */
public class Example04_ResultSetMetaData {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

            // === БЛОК 1. Що за колонки повернув запит ===
            // Сценарій: новачок отримав у спадок запит SELECT * і хоче зрозуміти,
            // що в ньому приходить, не відкриваючи схему бази.

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery("SELECT * FROM Products")) {

                ResultSetMetaData metaData = results.getMetaData();

                System.out.println("Колонок: " + metaData.getColumnCount());

                for (int i = 1; i <= metaData.getColumnCount(); i++) {
                    System.out.printf("%d. %-12s %-8s %s%n",
                            i,
                            metaData.getColumnName(i),
                            metaData.getColumnTypeName(i),
                            metaData.getColumnClassName(i));
                }
            }
            // Колонок: 6
            // 1. ProductID    INT      java.lang.Integer
            // 2. ProductName  VARCHAR  java.lang.String
            // 3. SupplierID   INT      java.lang.Integer
            // 4. CategoryID   INT      java.lang.Integer
            // 5. Unit         VARCHAR  java.lang.String
            // 6. Price        DOUBLE   java.lang.Double

            System.out.println();

            // === БЛОК 2. getColumnName() проти getColumnLabel() ===
            // Сценарій: звіт для бухгалтерії — назва товару і ціна з ПДВ 20%.
            // Name — як колонка зветься в таблиці, Label — як її назвали в запиті.
            // Для заголовків таблиці на екрані бери Label.

            String reportSql = """
                    SELECT ProductName AS product, Price * 1.2 AS price_with_vat
                    FROM Products
                    LIMIT 1
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(reportSql)) {

                ResultSetMetaData metaData = results.getMetaData();

                for (int i = 1; i <= metaData.getColumnCount(); i++) {
                    System.out.println("name = " + metaData.getColumnName(i)
                            + ", label = " + metaData.getColumnLabel(i));
                }
            }
            // name = ProductName, label = product
            // name = price_with_vat, label = price_with_vat
            // (у обчислюваної колонки «рідного» імені немає, тому name збігається з label)

            System.out.println();

            // === БЛОК 3. Звідки колонка і які в неї властивості ===
            // Сценарій: запит із JOIN повертає колонки з двох таблиць. Розбираємося,
            // яка звідки прийшла, де первинний ключ з AUTO_INCREMENT і де можливий NULL.
            // У MySQL «каталог» у термінах JDBC — це база даних.

            String joinSql = """
                    SELECT p.ProductID, p.ProductName, c.CategoryName
                    FROM Products p
                    JOIN Categories c ON c.CategoryID = p.CategoryID
                    LIMIT 1
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(joinSql)) {

                ResultSetMetaData metaData = results.getMetaData();

                for (int i = 1; i <= metaData.getColumnCount(); i++) {
                    boolean nullable = metaData.isNullable(i) == ResultSetMetaData.columnNullable;

                    System.out.printf("%-12s таблиця: %s.%-10s auto_increment: %-5b NULL: %b%n",
                            metaData.getColumnName(i),
                            metaData.getCatalogName(i),
                            metaData.getTableName(i),
                            metaData.isAutoIncrement(i),
                            nullable);
                }
            }
            // ProductID    таблиця: w3schools.Products   auto_increment: true  NULL: false
            // ProductName  таблиця: w3schools.Products   auto_increment: false NULL: true
            // CategoryName таблиця: w3schools.Categories auto_increment: false NULL: true

            System.out.println();

            // === БЛОК 4. Універсальний друк будь-якого запиту ===
            // Сценарій: пишемо власну мініконсоль, як в IDE. Метод printTable()
            // нічого не знає про таблиці — заголовки й кількість колонок він
            // дізнається з метаданих.

            printTable(connection, """
                    SELECT ShipperID, ShipperName, Phone
                    FROM Shippers
                    """);
            // ShipperID          | ShipperName        | Phone
            // 1                  | Speedy Express     | (503) 555-9831
            // 2                  | United Package     | (503) 555-3199
            // 3                  | Federal Shipping   | (503) 555-9931

            System.out.println();

            printTable(connection, """
                    SELECT c.CategoryName AS category, COUNT(*) AS products, MAX(p.Price) AS max_price
                    FROM Categories c
                    JOIN Products p ON p.CategoryID = c.CategoryID
                    GROUP BY c.CategoryName
                    ORDER BY products DESC, category
                    LIMIT 3
                    """);
            // category           | products           | max_price
            // Confections        | 13                 | 81.0
            // Beverages          | 12                 | 263.5
            // Condiments         | 12                 | 43.9

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    /** Виконує запит і друкує результат таблицею: шапка з метаданих, далі рядки. */
    private static void printTable(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(sql)) {

            ResultSetMetaData metaData = results.getMetaData();
            int columns = metaData.getColumnCount();

            StringBuilder header = new StringBuilder();

            for (int i = 1; i <= columns; i++) {
                header.append(cell(metaData.getColumnLabel(i), i == columns));
            }
            System.out.println(header);

            while (results.next()) {
                StringBuilder row = new StringBuilder();

                for (int i = 1; i <= columns; i++) {
                    // getString() уміє прочитати колонку будь-якого типу
                    row.append(cell(results.getString(i), i == columns));
                }
                System.out.println(row);
            }
        }
    }

    private static String cell(String value, boolean last) {
        return last ? String.valueOf(value) : String.format("%-18s | ", value);
    }
}
