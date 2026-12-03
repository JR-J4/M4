package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>Кастомізація ResultSet</b> — тип, паралельність (concurrency) і
 * збереженість (holdability).
 * <p>
 * Під час створення {@code Statement} або {@code PreparedStatement} можна передати
 * три побажання:
 * <ul>
 *     <li><b>тип</b> — як рухатися результатом:
 *         {@code TYPE_FORWARD_ONLY} (лише вперед, за замовчуванням),
 *         {@code TYPE_SCROLL_INSENSITIVE} (в обидва боки, не бачить чужих змін),
 *         {@code TYPE_SCROLL_SENSITIVE} (в обидва боки, бачить чужі зміни);</li>
 *     <li><b>concurrency</b> — чи можна через ResultSet змінювати дані:
 *         {@code CONCUR_READ_ONLY} або {@code CONCUR_UPDATABLE};</li>
 *     <li><b>holdability</b> — чи живе ResultSet після {@code commit()}:
 *         {@code HOLD_CURSORS_OVER_COMMIT} або {@code CLOSE_CURSORS_AT_COMMIT}.</li>
 * </ul>
 * Синтаксис:
 * <pre>{@code
 * Statement statement = connection.createStatement(
 *         ResultSet.TYPE_SCROLL_INSENSITIVE,
 *         ResultSet.CONCUR_UPDATABLE);
 *
 * PreparedStatement ps = connection.prepareStatement(sql,
 *         ResultSet.TYPE_SCROLL_INSENSITIVE,
 *         ResultSet.CONCUR_READ_ONLY,
 *         ResultSet.HOLD_CURSORS_OVER_COMMIT);
 *
 * // Що підтримує конкретна СУБД і драйвер:
 * DatabaseMetaData meta = connection.getMetaData();
 * meta.supportsResultSetType(ResultSet.TYPE_SCROLL_SENSITIVE);
 * meta.supportsResultSetConcurrency(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_UPDATABLE);
 * }</pre>
 * Аналогія з життя: роздруківка таблиці проти спільного Google-документа.
 * Роздруківку можна гортати туди-сюди, але чужих змін у ній не з'явиться
 * (INSENSITIVE). Документ показує правки колег наживо (SENSITIVE). А чи можна
 * в ньому писати самому — окреме питання доступу (READ_ONLY чи UPDATABLE).
 * <p>
 * Реальне застосування: на практиці майже завжди беруть значення за замовчуванням
 * (FORWARD_ONLY + READ_ONLY) і змінюють дані звичайними UPDATE. Решту режимів
 * треба знати, щоб читати чужий код, і щоб розуміти, чому «прокручування назад»
 * кидає виняток. Перш ніж покладатися на режим, перевіряють {@code DatabaseMetaData}:
 * не всі СУБД підтримують усе.
 * <p>
 * Навігацію {@code next()}, {@code previous()}, {@code absolute()} розібрано
 * в лекції 7 (L7-Jdbc, Example03). Блоки 4–7 працюють на власній таблиці
 * {@code l8_stock}, яку приклад сам створює і видаляє.
 */
public class Example08_ResultSetTypes {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

            // === БЛОК 1. Що підтримує MySQL: DatabaseMetaData ===
            // Сценарій: перш ніж писати код зі «спільним документом», питаємо
            // драйвер, які режими він уміє. Відповідь у кожної СУБД своя.

            DatabaseMetaData meta = connection.getMetaData();

            int[] types = {ResultSet.TYPE_FORWARD_ONLY, ResultSet.TYPE_SCROLL_INSENSITIVE,
                    ResultSet.TYPE_SCROLL_SENSITIVE};

            for (int type : types) {
                System.out.printf("%-24s тип: %-5s  READ_ONLY: %-5s  UPDATABLE: %s%n",
                        typeName(type),
                        meta.supportsResultSetType(type),
                        meta.supportsResultSetConcurrency(type, ResultSet.CONCUR_READ_ONLY),
                        meta.supportsResultSetConcurrency(type, ResultSet.CONCUR_UPDATABLE));
            }

            System.out.println("HOLD_CURSORS_OVER_COMMIT: "
                    + meta.supportsResultSetHoldability(ResultSet.HOLD_CURSORS_OVER_COMMIT));
            System.out.println("CLOSE_CURSORS_AT_COMMIT:  "
                    + meta.supportsResultSetHoldability(ResultSet.CLOSE_CURSORS_AT_COMMIT));
            // TYPE_FORWARD_ONLY        тип: true   READ_ONLY: true   UPDATABLE: true
            // TYPE_SCROLL_INSENSITIVE  тип: true   READ_ONLY: true   UPDATABLE: true
            // TYPE_SCROLL_SENSITIVE    тип: false  READ_ONLY: false  UPDATABLE: false
            // HOLD_CURSORS_OVER_COMMIT: true
            // CLOSE_CURSORS_AT_COMMIT:  false

            System.out.println();

            // === БЛОК 2. FORWARD_ONLY: назад не можна ===
            // Сценарій: звичайний Statement за замовчуванням. Прочитали третій
            // товар і захотіли повернутися до другого — драйвер не дозволяє.

            String sql = """
                    SELECT ProductID, ProductName
                    FROM Products
                    ORDER BY ProductID
                    LIMIT 5
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(sql)) {

                System.out.println("Тип за замовчуванням: " + typeName(results.getType()));

                results.next();
                results.next();
                results.next();
                System.out.println("Поточний рядок: " + results.getString("ProductName"));

                results.previous();
            } catch (SQLException e) {
                System.out.println("previous(): " + e.getMessage());
            }
            // Тип за замовчуванням: TYPE_FORWARD_ONLY
            // Поточний рядок: Aniseed Syrup
            // previous(): Operation not allowed for a result set of type ResultSet.TYPE_FORWARD_ONLY.

            System.out.println();

            // === БЛОК 3. SCROLL_INSENSITIVE: рух в обидва боки ===
            // Сценарій: таблиця з пагінацією — «остання сторінка», «назад».
            // Цей тип дозволяє last(), previous(), absolute().

            try (Statement statement = connection.createStatement(
                    ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_READ_ONLY);
                 ResultSet results = statement.executeQuery(sql)) {

                results.last();
                System.out.println("last():     " + results.getString("ProductName"));
                results.previous();
                System.out.println("previous(): " + results.getString("ProductName"));
                results.absolute(1);
                System.out.println("absolute(1): " + results.getString("ProductName"));
            }
            // last():     Chef Anton's Gumbo Mix
            // previous(): Chef Anton's Cajun Seasoning
            // absolute(1): Chais

            System.out.println();

            try (Statement ddl = connection.createStatement()) {
                ddl.executeUpdate("DROP TABLE IF EXISTS l8_stock");
                ddl.executeUpdate("""
                        CREATE TABLE l8_stock (
                            id       INT PRIMARY KEY,
                            product  VARCHAR(50) NOT NULL,
                            quantity INT NOT NULL
                        )
                        """);
                ddl.executeUpdate("""
                        INSERT INTO l8_stock (id, product, quantity)
                        VALUES (1, 'Chais', 39),
                               (2, 'Chang', 17),
                               (3, 'Ikura', 31)
                        """);

                try {
                    String stock = "SELECT id, product, quantity FROM l8_stock ORDER BY id";

                    // === БЛОК 4. INSENSITIVE не бачить чужих змін ===
                    // Сценарій: комірник відкрив звіт про залишки, а в цей час
                    // інший працівник списав 10 пляшок Chang. Відкритий ResultSet
                    // показує старе значення — це «роздруківка», а не живі дані.

                    int seen = readAfterForeignChange(connection, ResultSet.TYPE_SCROLL_INSENSITIVE, stock);

                    System.out.println("У відкритому ResultSet: Chang = " + seen);
                    System.out.println("Новий запит:            Chang = " + quantityOf(connection, 2));
                    // У відкритому ResultSet: Chang = 17
                    // Новий запит:            Chang = 7

                    // Повертаємо залишок, щоб наступний блок почав з того самого стану
                    ddl.executeUpdate("UPDATE l8_stock SET quantity = 17 WHERE id = 2");

                    System.out.println();

                    // === БЛОК 5. Попросили SCROLL_SENSITIVE — «паспорт» є, поведінки немає ===
                    // Сценарій: код писали під іншу СУБД, де SENSITIVE справді працює.
                    // MySQL-драйвер не падає і навіть каже, що тип — SENSITIVE, але
                    // результат усе одно повністю завантажений у пам'ять і чужих змін
                    // не бачить. Правду каже DatabaseMetaData з блоку 1: false.
                    // Висновок: на SENSITIVE у MySQL не покладаються — перечитують дані
                    // новим запитом.

                    try (Statement statement = connection.createStatement(
                            ResultSet.TYPE_SCROLL_SENSITIVE, ResultSet.CONCUR_READ_ONLY);
                         ResultSet results = statement.executeQuery(stock)) {
                        System.out.println("Просили SENSITIVE, getType(): " + typeName(results.getType()));
                    }

                    seen = readAfterForeignChange(connection, ResultSet.TYPE_SCROLL_SENSITIVE, stock);

                    System.out.println("У відкритому ResultSet: Chang = " + seen);
                    System.out.println("Новий запит:            Chang = " + quantityOf(connection, 2));
                    // Просили SENSITIVE, getType(): TYPE_SCROLL_SENSITIVE
                    // У відкритому ResultSet: Chang = 17
                    // Новий запит:            Chang = 7

                    System.out.println();

                    // === БЛОК 6. CONCUR_UPDATABLE: зміна даних через ResultSet ===
                    // Сценарій: інвентаризація. Ідемо по рядках залишків і одразу
                    // виправляємо їх: оновлюємо, додаємо новий товар, видаляємо
                    // той, якого більше немає. Без жодного UPDATE/INSERT/DELETE у коді —
                    // SQL генерує драйвер. Потрібно, щоб у вибірці був первинний ключ.

                    try (Statement statement = connection.createStatement(
                            ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE);
                         ResultSet results = statement.executeQuery(stock)) {

                        // Оновити рядок: updateXxx() змінює значення, updateRow() — пише в базу
                        results.absolute(1);
                        results.updateInt("quantity", 40);
                        results.updateRow();

                        // Видалити рядок
                        results.absolute(3);
                        results.deleteRow();

                        // Додати рядок: спеціальний «рядок вставки»
                        results.moveToInsertRow();
                        results.updateInt("id", 4);
                        results.updateString("product", "Tofu");
                        results.updateInt("quantity", 35);
                        results.insertRow();
                        results.moveToCurrentRow();
                    }

                    try (ResultSet results = ddl.executeQuery(stock)) {
                        while (results.next()) {
                            System.out.println(results.getInt("id") + ". " + results.getString("product")
                                    + ": " + results.getInt("quantity"));
                        }
                    }
                    // 1. Chais: 40
                    // 2. Chang: 7
                    // 4. Tofu: 35

                    System.out.println();

                    // === БЛОК 7. Updatable без первинного ключа не вийде ===
                    // Сценарій: спробували змінювати через ResultSet результат JOIN або
                    // запиту без ключа. Драйвер не знає, який рядок у таблиці
                    // оновлювати, тож updateRow() кидає виняток.

                    try (Statement statement = connection.createStatement(
                            ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE);
                         ResultSet results = statement.executeQuery("SELECT product, quantity FROM l8_stock")) {

                        System.out.println("Concurrency результату: " + concurrencyName(results.getConcurrency()));

                        results.next();
                        results.updateInt("quantity", 0);
                    } catch (SQLException e) {
                        System.out.println("updateInt(): " + DbConfig.firstLine(e.getMessage()));
                    }
                    // Concurrency результату: CONCUR_READ_ONLY
                    // updateInt(): Result Set not updatable (references no primary keys).This result set must come from a statement that was created with a result set type of ResultSet.CONCUR_UPDATABLE, the query must select only one table, can not use functions and must select all primary keys from that table. See the JDBC 2.1 API Specification, section 5.6 for more details.

                } finally {
                    ddl.executeUpdate("DROP TABLE IF EXISTS l8_stock");
                }
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    /**
     * Відкриває ResultSet заданого типу, після чого «інший працівник» з окремого
     * з'єднання списує 10 одиниць Chang. Повертає кількість Chang, яку бачить
     * уже відкритий ResultSet.
     */
    private static int readAfterForeignChange(Connection connection, int type, String sql) throws SQLException {
        try (Statement statement = connection.createStatement(type, ResultSet.CONCUR_READ_ONLY);
             ResultSet results = statement.executeQuery(sql);
             Connection other = DriverManager.getConnection(DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
             PreparedStatement writeOff = other.prepareStatement(
                     "UPDATE l8_stock SET quantity = quantity - ? WHERE id = ?")) {

            writeOff.setInt(1, 10);
            writeOff.setInt(2, 2);
            writeOff.executeUpdate();

            results.absolute(2);
            return results.getInt("quantity");
        }
    }

    private static int quantityOf(Connection connection, int id) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT quantity FROM l8_stock WHERE id = ?")) {
            select.setInt(1, id);
            try (ResultSet results = select.executeQuery()) {
                results.next();
                return results.getInt("quantity");
            }
        }
    }

    private static String typeName(int type) {
        return switch (type) {
            case ResultSet.TYPE_FORWARD_ONLY -> "TYPE_FORWARD_ONLY";
            case ResultSet.TYPE_SCROLL_INSENSITIVE -> "TYPE_SCROLL_INSENSITIVE";
            case ResultSet.TYPE_SCROLL_SENSITIVE -> "TYPE_SCROLL_SENSITIVE";
            default -> "невідомий тип " + type;
        };
    }

    private static String concurrencyName(int concurrency) {
        return concurrency == ResultSet.CONCUR_UPDATABLE ? "CONCUR_UPDATABLE" : "CONCUR_READ_ONLY";
    }
}
