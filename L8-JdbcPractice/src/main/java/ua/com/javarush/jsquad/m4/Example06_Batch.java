package ua.com.javarush.jsquad.m4;

import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>Batching запитів</b> — {@code addBatch()} і {@code executeBatch()}.
 * <p>
 * Коли треба виконати сотні однотипних запитів, кожен окремий виклик — це
 * поїздка до сервера й назад. Batch-режим накопичує запити в буфері й відправляє
 * їх пачкою. {@code executeBatch()} повертає {@code int[]}: кожна клітинка — кількість
 * рядків, змінених відповідним запитом.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * try (PreparedStatement insert = connection.prepareStatement("INSERT INTO t (a, b) VALUES (?, ?)")) {
 *     for (Item item : items) {
 *         insert.setString(1, item.a());
 *         insert.setInt(2, item.b());
 *         insert.addBatch();               // покласти запит у буфер
 *     }
 *     int[] counts = insert.executeBatch(); // виконати весь буфер
 * }
 * }</pre>
 * Для MySQL важливий параметр JDBC URL {@code rewriteBatchedStatements=true}:
 * без нього драйвер усе одно відправляє запити по одному, а з ним склеює
 * INSERT-и в один {@code INSERT ... VALUES (...), (...), ...}. Різницю видно в блоці 1.
 * <p>
 * Аналогія з життя: перевезти 1000 коробок. Можна возити по одній на легковику —
 * 1000 поїздок. Можна завантажити вантажівку й поїхати один раз.
 * <p>
 * Реальне застосування: імпорт CSV-файлу з товарами, масове розсилання сповіщень,
 * перенесення даних між системами, нічні звіти. Великі обсяги ділять на порції
 * (по 500–1000 запитів), щоб не тримати в пам'яті мільйон запитів одразу.
 * <p>
 * Приклад працює на власній таблиці {@code l8_import}: сам створює і видаляє.
 * Час виконання у ваших запусках буде інший — залежить від комп'ютера й Docker;
 * важливе співвідношення, а не абсолютні числа.
 */
public class Example06_Batch {

    private static final int ROWS = 2_000;

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);

             Connection rewriting = DriverManager.getConnection(
                     DbConfig.URL + "?rewriteBatchedStatements=true", DbConfig.USER, DbConfig.PASSWORD);
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("DROP TABLE IF EXISTS l8_import");
            statement.executeUpdate("""
                    CREATE TABLE l8_import (
                        id    INT PRIMARY KEY,
                        name  VARCHAR(50) NOT NULL,
                        price DECIMAL(10, 2) NOT NULL
                    )
                    """);

            try {

                // === БЛОК 1. Чотири способи вставити 2000 рядків ===
                // Сценарій: імпортуємо прайс постачальника на 2000 позицій
                // і порівнюємо швидкість.
                //   а) по одному запиту, кожен — окрема транзакція (AutoCommit);
                //   б) по одному запиту, але все в одній транзакції;
                //   в) batch в одній транзакції;
                //   г) batch + rewriteBatchedStatements=true.

                long a = measure(() -> insertOneByOne(connection));
                truncate(statement);

                long b = measure(() -> inTransaction(connection, () -> insertOneByOne(connection)));
                truncate(statement);

                long c = measure(() -> inTransaction(connection, () -> insertBatch(connection)));
                truncate(statement);

                long d = measure(() -> inTransaction(rewriting, () -> insertBatch(rewriting)));

                System.out.println("а) по одному, AutoCommit:     " + a + " мс");
                System.out.println("б) по одному, одна транзакція: " + b + " мс");
                System.out.println("в) batch, одна транзакція:     " + c + " мс");
                System.out.println("г) batch + rewrite:            " + d + " мс");
                System.out.println("Рядків у таблиці: " + count(statement));
                // а) по одному, AutoCommit:     2292 мс
                // б) по одному, одна транзакція: 523 мс
                // в) batch, одна транзакція:     495 мс
                // г) batch + rewrite:            25 мс
                // Рядків у таблиці: 2000
                //
                // Без rewrite batch у MySQL майже не прискорює вставку: драйвер усе одно
                // надсилає запити по одному. Основний виграш — від однієї транзакції
                // (сервер не фіксує кожен рядок окремо) і від rewriteBatchedStatements.

                System.out.println();

                // === БЛОК 2. Що повертає executeBatch() ===
                // Сценарій: оновлюємо ціни трьох груп товарів і хочемо знати,
                // скільки рядків зачепив кожен запит пачки.

                String update = "UPDATE l8_import SET price = price * ? WHERE id BETWEEN ? AND ?";

                try (PreparedStatement priceUpdate = connection.prepareStatement(update)) {
                    int[][] ranges = {{1, 10}, {11, 15}, {5000, 5001}};

                    for (int[] range : ranges) {
                        priceUpdate.setDouble(1, 1.1);
                        priceUpdate.setInt(2, range[0]);
                        priceUpdate.setInt(3, range[1]);
                        priceUpdate.addBatch();
                    }

                    int[] counts = priceUpdate.executeBatch();
                    System.out.println("Змінено рядків по запитах: " + Arrays.toString(counts));
                }
                // Змінено рядків по запитах: [10, 5, 0]

                // Із rewriteBatchedStatements=true драйвер склеює INSERT-и в один запит
                // і вже не знає, скільки рядків додав кожен окремий запит. Тоді в масиві
                // стоїть Statement.SUCCESS_NO_INFO (-2): «виконано, кількість невідома».
                try (PreparedStatement insert = rewriting.prepareStatement(
                        "INSERT INTO l8_import (id, name, price) VALUES (?, ?, ?)")) {
                    for (int id = 10_001; id <= 10_003; id++) {
                        insert.setInt(1, id);
                        insert.setString(2, "Товар " + id);
                        insert.setDouble(3, 1.0);
                        insert.addBatch();
                    }
                    System.out.println("Batch INSERT з rewrite:   " + Arrays.toString(insert.executeBatch()));
                }
                // Batch INSERT з rewrite:   [-2, -2, -2]

                System.out.println();

                // === БЛОК 3. Batch зі звичайного Statement: різні запити ===
                // Сценарій: нічне обслуговування — кілька різних команд, які
                // треба виконати разом. У Statement.addBatch() передають готовий SQL
                // (без параметрів, тож лише константні запити — без даних користувача).

                try (Statement maintenance = connection.createStatement()) {
                    maintenance.addBatch("UPDATE l8_import SET name = UPPER(name) WHERE id <= 3");
                    maintenance.addBatch("DELETE FROM l8_import WHERE id > 10000");
                    maintenance.addBatch("INSERT INTO l8_import (id, name, price) VALUES (0, 'Службовий', 0)");

                    int[] counts = maintenance.executeBatch();
                    System.out.println("UPDATE, DELETE, INSERT: " + Arrays.toString(counts));
                }
                // UPDATE, DELETE, INSERT: [3, 3, 1]

                System.out.println();

                // === БЛОК 4. Великий обсяг — порціями ===
                // Сценарій: у файлі 10 000 рядків. Відправляємо порціями по 1000,
                // щоб буфер не розростався в пам'яті. Усе — одна транзакція.

                truncate(statement);

                rewriting.setAutoCommit(false);
                try (PreparedStatement insert = rewriting.prepareStatement(
                        "INSERT INTO l8_import (id, name, price) VALUES (?, ?, ?)")) {

                    int batchSize = 1_000;
                    int sent = 0;

                    for (int id = 1; id <= 10_000; id++) {
                        insert.setInt(1, id);
                        insert.setString(2, "Товар " + id);
                        insert.setDouble(3, id % 100 + 0.99);
                        insert.addBatch();

                        if (id % batchSize == 0) {
                            insert.executeBatch();
                            sent++;
                        }
                    }
                    insert.executeBatch();   // хвіст, якщо кількість не кратна batchSize

                    rewriting.commit();
                    System.out.println("Порцій відправлено: " + sent + ", рядків у таблиці: " + count(statement));
                } catch (SQLException e) {
                    rewriting.rollback();
                    throw e;
                } finally {
                    rewriting.setAutoCommit(true);
                }
                // Порцій відправлено: 10, рядків у таблиці: 10000

                System.out.println();

                // === БЛОК 5. Помилка всередині пачки: BatchUpdateException ===
                // Сценарій: у файлі імпорту третій рядок дублює вже наявний id.
                // executeBatch() кидає BatchUpdateException, а getUpdateCounts()
                // показує, які запити пройшли (1) і який упав (-3 = EXECUTE_FAILED).
                // MySQL-драйвер за замовчуванням виконує решту пачки після помилки,
                // тому без транзакції частина даних уже потрапила б у таблицю.
                // У транзакції rollback() прибирає всю пачку.

                connection.setAutoCommit(false);
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO l8_import (id, name, price) VALUES (?, ?, ?)")) {

                    int[] ids = {20_001, 20_002, 1, 20_003};   // id = 1 уже є в таблиці

                    for (int id : ids) {
                        insert.setInt(1, id);
                        insert.setString(2, "Новий " + id);
                        insert.setDouble(3, 9.99);
                        insert.addBatch();
                    }

                    insert.executeBatch();
                    connection.commit();

                } catch (BatchUpdateException e) {
                    connection.rollback();
                    System.out.println("Помилка: " + e.getMessage());
                    System.out.println("getUpdateCounts(): " + Arrays.toString(e.getUpdateCounts()));
                } finally {
                    connection.setAutoCommit(true);
                }

                System.out.println("Рядків після rollback(): " + count(statement));
                // Помилка: Duplicate entry '1' for key 'l8_import.PRIMARY'
                // getUpdateCounts(): [1, 1, -3, 1]
                // Рядків після rollback(): 10000

            } finally {
                statement.executeUpdate("DROP TABLE IF EXISTS l8_import");
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    /** Вставляє ROWS рядків по одному запиту. */
    private static void insertOneByOne(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO l8_import (id, name, price) VALUES (?, ?, ?)")) {
            for (int id = 1; id <= ROWS; id++) {
                insert.setInt(1, id);
                insert.setString(2, "Товар " + id);
                insert.setDouble(3, id % 100 + 0.99);
                insert.executeUpdate();
            }
        }
    }

    /** Вставляє ROWS рядків однією пачкою. */
    private static void insertBatch(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO l8_import (id, name, price) VALUES (?, ?, ?)")) {
            for (int id = 1; id <= ROWS; id++) {
                insert.setInt(1, id);
                insert.setString(2, "Товар " + id);
                insert.setDouble(3, id % 100 + 0.99);
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    /** Дія з БД, яка може кинути SQLException, — щоб передавати її як лямбду. */
    @FunctionalInterface
    private interface SqlAction {
        void run() throws SQLException;
    }

    /** Виконує дію в одній транзакції: commit() у разі успіху, rollback() у разі помилки. */
    private static void inTransaction(Connection connection, SqlAction action) throws SQLException {
        connection.setAutoCommit(false);
        try {
            action.run();
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    /** Повертає час виконання дії в мілісекундах. */
    private static long measure(SqlAction action) throws SQLException {
        long start = System.nanoTime();
        action.run();
        return (System.nanoTime() - start) / 1_000_000;
    }

    private static void truncate(Statement statement) throws SQLException {
        statement.executeUpdate("TRUNCATE TABLE l8_import");
    }

    private static int count(Statement statement) throws SQLException {
        try (ResultSet results = statement.executeQuery("SELECT COUNT(*) FROM l8_import")) {
            results.next();
            return results.getInt(1);
        }
    }
}
