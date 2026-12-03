package ua.com.javarush.jsquad.m4;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>Транзакції в JDBC</b> — {@code setAutoCommit(false)}, {@code commit()},
 * {@code rollback()}.
 * <p>
 * Транзакція — група дій, які виконуються або всі разом, або жодна. У транзакції
 * три стани: <i>initial</i> (до початку), <i>success</i> (усе виконано й зафіксовано)
 * і <i>failed</i> (щось пішло не так — повертаємося в initial).
 * <p>
 * За замовчуванням {@code Connection} працює в режимі <b>AutoCommit</b>: кожен
 * {@code executeUpdate()} — окрема транзакція, яка фіксується одразу. Щоб об'єднати
 * кілька команд, AutoCommit вимикають і викликають {@code commit()} самі.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * connection.setAutoCommit(false);     // begin: далі все — одна транзакція
 * try {
 *     ... executeUpdate() ...
 *     ... executeUpdate() ...
 *     connection.commit();             // success: фіксуємо все разом
 * } catch (SQLException e) {
 *     connection.rollback();           // failed: скасовуємо все разом
 * } finally {
 *     connection.setAutoCommit(true);  // повертаємо з'єднання в звичний режим
 * }
 * }</pre>
 * Аналогія з життя: переказ на картку друга. Банк знімає гроші з вашого рахунку
 * і зараховує другові. Якщо світло вимкнули між цими кроками, гроші не можуть
 * просто зникнути — або пройшли обидва кроки, або жоден.
 * <p>
 * Реальне застосування: оплата замовлення (списати гроші + змінити статус +
 * зменшити залишок на складі), переказ між рахунками, реєстрація користувача
 * разом з його профілем і налаштуваннями.
 * <p>
 * Параметри в запитах передаються через {@code PreparedStatement} — докладно
 * про нього в {@link Example03_PreparedStatement}.
 * <p>
 * Приклад працює на власній таблиці {@code l8_account}: сам створює і сам видаляє.
 * Рівні ізоляції й паралельні транзакції — тема лекції 18.
 */
public class Example01_Transactions {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("DROP TABLE IF EXISTS l8_account");
            statement.executeUpdate("""
                    CREATE TABLE l8_account (
                        id      INT PRIMARY KEY,
                        owner   VARCHAR(50) NOT NULL,
                        balance DECIMAL(10, 2) NOT NULL CHECK (balance >= 0)
                    )
                    """);

            try {

                // === БЛОК 1. AutoCommit увімкнений за замовчуванням ===
                // Сценарій: відкриваємо два рахунки. Кожен INSERT фіксується
                // одразу після виконання — commit() викликати не треба.

                System.out.println("AutoCommit за замовчуванням: " + connection.getAutoCommit());

                statement.executeUpdate("""
                        INSERT INTO l8_account (id, owner, balance)
                        VALUES (1, 'Олена', 1000.00),
                               (2, 'Тарас', 200.00)
                        """);

                printBalances(statement);
                // AutoCommit за замовчуванням: true
                //   Олена: 1000.00
                //   Тарас: 200.00
                //   Разом: 1200.00

                System.out.println();

                // === БЛОК 2. Без транзакції гроші зникають ===
                // Сценарій: Олена переказує Тарасу 300. Гроші з її рахунку вже
                // списано, а на зарахуванні програма впала (імітуємо виняток).
                // В AutoCommit списання вже зафіксоване — 300 гривень зникли.

                try {
                    transferWithoutTransaction(connection, 1, 2, 300.00);
                } catch (IllegalStateException e) {
                    System.out.println("Збій: " + e.getMessage());
                }

                printBalances(statement);
                // Збій: сервер зарахування не відповідає
                //   Олена: 700.00
                //   Тарас: 200.00
                //   Разом: 900.00

                // Повертаємо гроші, щоб наступні блоки почали з чистого стану
                statement.executeUpdate("UPDATE l8_account SET balance = 1000.00 WHERE id = 1");

                System.out.println();

                // === БЛОК 3. Той самий збій, але в транзакції ===
                // Сценарій: той самий переказ і той самий збій. Тепер списання
                // й зарахування — одна транзакція, тож rollback() скасовує списання.

                try {
                    connection.setAutoCommit(false);

                    try {
                        transferWithoutTransaction(connection, 1, 2, 300.00);
                        connection.commit();
                    } catch (IllegalStateException e) {
                        connection.rollback();
                        System.out.println("Збій: " + e.getMessage() + " — rollback()");
                    }
                } finally {
                    connection.setAutoCommit(true);
                }

                printBalances(statement);
                // Збій: сервер зарахування не відповідає — rollback()
                //   Олена: 1000.00
                //   Тарас: 200.00
                //   Разом: 1200.00

                System.out.println();

                // === БЛОК 4. Успішна транзакція: commit() ===
                // Сценарій: переказ пройшов без збоїв — обидві зміни фіксуються разом.

                boolean ok = transfer(connection, 1, 2, 300.00);

                System.out.println("Переказ 300 від Олени Тарасу: " + (ok ? "успішно" : "скасовано"));
                printBalances(statement);
                // Переказ 300 від Олени Тарасу: успішно
                //   Олена: 700.00
                //   Тарас: 500.00
                //   Разом: 1200.00

                System.out.println();

                // === БЛОК 5. Помилку кидає сама база — теж rollback() ===
                // Сценарій: Тарас намагається переказати 900, а в нього лише 500.
                // Зарахування Олені проходить першим, а списання порушує
                // CHECK (balance >= 0) — MySQL кидає SQLException. Зарахування
                // вже виконано, але rollback() його скасовує: Олена не отримує
                // гроші «з повітря».

                boolean failed = transfer(connection, 2, 1, 900.00);

                System.out.println("Переказ 900 від Тараса Олені: " + (failed ? "успішно" : "скасовано"));
                printBalances(statement);
                // Помилка: Check constraint 'l8_account_chk_1' is violated. — rollback()
                // Переказ 900 від Тараса Олені: скасовано
                //   Олена: 700.00
                //   Тарас: 500.00
                //   Разом: 1200.00

                System.out.println();

                // === БЛОК 6. Незафіксовані зміни бачить лише своє з'єднання ===
                // Сценарій: поки транзакція не закрита, інші користувачі бачать
                // старі дані. Відкриваємо друге з'єднання — «іншого користувача».

                try (Connection other = DriverManager.getConnection(
                        DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

                    connection.setAutoCommit(false);
                    try {
                        statement.executeUpdate("UPDATE l8_account SET balance = 0 WHERE id = 1");

                        System.out.println("Своє з'єднання до commit():  Олена = " + balanceOf(connection, 1));
                        System.out.println("Чуже з'єднання до commit():  Олена = " + balanceOf(other, 1));

                        connection.rollback();
                    } finally {
                        connection.setAutoCommit(true);
                    }

                    System.out.println("Після rollback() усі бачать: Олена = " + balanceOf(other, 1));
                }
                // Своє з'єднання до commit():  Олена = 0.00
                // Чуже з'єднання до commit():  Олена = 700.00
                // Після rollback() усі бачать: Олена = 700.00

            } finally {
                statement.executeUpdate("DROP TABLE IF EXISTS l8_account");
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    /**
     * Правильний переказ: обидва UPDATE — одна транзакція.
     * Повертає true, якщо транзакцію зафіксовано, і false, якщо її відкочено.
     */
    private static boolean transfer(Connection connection, int fromId, int toId, double amount)
            throws SQLException {

        String debit = "UPDATE l8_account SET balance = balance - ? WHERE id = ?";
        String credit = "UPDATE l8_account SET balance = balance + ? WHERE id = ?";

        connection.setAutoCommit(false);

        try (PreparedStatement creditStatement = connection.prepareStatement(credit);
             PreparedStatement debitStatement = connection.prepareStatement(debit)) {

            creditStatement.setDouble(1, amount);
            creditStatement.setInt(2, toId);
            creditStatement.executeUpdate();

            debitStatement.setDouble(1, amount);
            debitStatement.setInt(2, fromId);
            debitStatement.executeUpdate();

            connection.commit();
            return true;

        } catch (SQLException e) {
            connection.rollback();
            System.out.println("Помилка: " + e.getMessage() + " — rollback()");
            return false;

        } finally {
            connection.setAutoCommit(true);
        }
    }

    /** Переказ без власної транзакції, який «падає» між списанням і зарахуванням. */
    private static void transferWithoutTransaction(Connection connection, int fromId, int toId, double amount)
            throws SQLException {

        try (PreparedStatement debit = connection.prepareStatement(
                "UPDATE l8_account SET balance = balance - ? WHERE id = ?")) {
            debit.setDouble(1, amount);
            debit.setInt(2, fromId);
            debit.executeUpdate();
        }

        // Тут мало б бути зарахування на рахунок toId, але програма «падає»
        throw new IllegalStateException("сервер зарахування не відповідає");
    }

    private static BigDecimal balanceOf(Connection connection, int id) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT balance FROM l8_account WHERE id = ?")) {
            select.setInt(1, id);
            try (ResultSet results = select.executeQuery()) {
                results.next();
                return results.getBigDecimal("balance");
            }
        }
    }

    private static void printBalances(Statement statement) throws SQLException {
        String sql = """
                SELECT owner, balance
                FROM l8_account
                ORDER BY id
                """;

        BigDecimal total = BigDecimal.ZERO;
        try (ResultSet results = statement.executeQuery(sql)) {
            while (results.next()) {
                BigDecimal balance = results.getBigDecimal("balance");
                System.out.println("  " + results.getString("owner") + ": " + balance);
                total = total.add(balance);
            }
        }
        System.out.println("  Разом: " + total);
    }
}
