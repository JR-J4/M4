package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>Точки збереження (Savepoint)</b> — часткове скасування транзакції.
 * <p>
 * Звичайний {@code rollback()} скасовує всю транзакцію. З JDBC 3.0 можна поставити
 * точку збереження і відкотитися тільки до неї: усе, що було до точки, лишається
 * в транзакції, а наприкінці фіксується звичайним {@code commit()}.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * connection.setAutoCommit(false);
 * ... зміни, які треба зберегти ...
 *
 * Savepoint save = connection.setSavepoint();          // безіменна точка
 * Savepoint named = connection.setSavepoint("bonus");  // точка з іменем
 *
 * ... ризиковані зміни ...
 *
 * connection.rollback(save);           // назад до точки, транзакція триває
 * connection.releaseSavepoint(named);  // точка більше не потрібна
 * connection.commit();                 // фіксуємо те, що лишилося
 * }</pre>
 * Аналогія з життя: save/load у грі. Перед босом зберігаєшся — програв, то
 * завантажуєшся з цієї точки, а не починаєш гру спочатку.
 * <p>
 * Реальне застосування: оформлення замовлення з необов'язковими кроками —
 * замовлення й товари мають зберегтися, навіть якщо не вдалося нарахувати бонуси
 * або застосувати промокод. Імпорт файлу, де кожен блок рядків обробляють окремо:
 * зіпсований блок відкочують, решту зберігають.
 * <p>
 * Приклад працює на власних таблицях {@code l8_order} і {@code l8_order_item}:
 * сам створює і сам видаляє.
 */
public class Example02_Savepoint {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
             Statement statement = connection.createStatement()) {

            dropTables(statement);
            statement.executeUpdate("""
                    CREATE TABLE l8_order (
                        id       INT PRIMARY KEY,
                        customer VARCHAR(50) NOT NULL,
                        bonus    INT NOT NULL DEFAULT 0
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE l8_order_item (
                        order_id INT NOT NULL,
                        product  VARCHAR(50) NOT NULL,
                        quantity INT NOT NULL CHECK (quantity > 0)
                    )
                    """);

            try {

                // === БЛОК 1. Відкат до точки збереження ===
                // Сценарій: клієнт оформлює замовлення. Спочатку записуємо саме
                // замовлення, потім ставимо точку збереження й нараховуємо бонуси.
                // Сервіс бонусів відповів помилкою — бонуси скасовуємо, а
                // замовлення залишаємо: клієнт не має втратити покупку через бонуси.

                connection.setAutoCommit(false);
                try {
                    insertOrder(connection, 1, "Олена");
                    insertItem(connection, 1, "Chais", 2);

                    Savepoint beforeBonus = connection.setSavepoint();

                    statement.executeUpdate("UPDATE l8_order SET bonus = 50 WHERE id = 1");
                    System.out.println("Бонуси нараховано: " + bonusOf(statement));

                    // Сервіс бонусів повідомив про помилку — відкочуємося до точки
                    connection.rollback(beforeBonus);
                    System.out.println("rollback(beforeBonus), бонуси: " + bonusOf(statement));

                    connection.commit();
                } finally {
                    connection.setAutoCommit(true);
                }

                printOrders(statement);
                // Бонуси нараховано: 50
                // rollback(beforeBonus), бонуси: 0
                //   Замовлення #1 (Олена), бонуси: 0
                //     Chais × 2

                System.out.println();

                // === БЛОК 2. Кілька точок — як кілька збережень у грі ===
                // Сценарій: у кошику три товари, кожен додаємо після своєї точки
                // збереження. Третій товар має кількість 0 — CHECK його не
                // пропускає. Відкочуємо тільки третій крок, перші два лишаються.

                connection.setAutoCommit(false);
                try {
                    insertOrder(connection, 2, "Тарас");

                    String[] products = {"Chang", "Ikura", "Konbu"};
                    int[] quantities = {1, 3, 0};

                    for (int i = 0; i < products.length; i++) {
                        Savepoint step = connection.setSavepoint("item_" + (i + 1));
                        try {
                            insertItem(connection, 2, products[i], quantities[i]);
                            System.out.println("Додано: " + products[i]);
                        } catch (SQLException e) {
                            connection.rollback(step);
                            System.out.println("Відкат до " + step.getSavepointName() + ": " + e.getMessage());
                        }
                    }

                    connection.commit();
                } finally {
                    connection.setAutoCommit(true);
                }

                printOrders(statement);
                // Додано: Chang
                // Додано: Ikura
                // Відкат до item_3: Check constraint 'l8_order_item_chk_1' is violated.
                //   Замовлення #1 (Олена), бонуси: 0
                //     Chais × 2
                //   Замовлення #2 (Тарас), бонуси: 0
                //     Chang × 1
                //     Ikura × 3

                System.out.println();

                // === БЛОК 3. rollback() без точки скасовує все ===
                // Сценарій: замовлення №3 ставили з точкою збереження, але потім
                // клієнт натиснув «Скасувати». Звичайний rollback() ігнорує точки
                // і повертає базу до стану перед транзакцією.

                connection.setAutoCommit(false);
                try {
                    insertOrder(connection, 3, "Ірина");
                    connection.setSavepoint("after_order");
                    insertItem(connection, 3, "Tofu", 5);

                    connection.rollback();
                } finally {
                    connection.setAutoCommit(true);
                }

                printOrders(statement);
                //   Замовлення #1 (Олена), бонуси: 0
                //     Chais × 2
                //   Замовлення #2 (Тарас), бонуси: 0
                //     Chang × 1
                //     Ikura × 3

                System.out.println();

                // === БЛОК 4. releaseSavepoint(): точка більше не потрібна ===
                // Сценарій: кроки пройшли успішно, точку можна видалити. Після
                // releaseSavepoint() відкотитися до неї вже не можна — сервер не
                // знає такої точки. Точки також зникають після commit() і rollback().

                connection.setAutoCommit(false);
                try {
                    Savepoint savepoint = connection.setSavepoint("checked");
                    connection.releaseSavepoint(savepoint);

                    try {
                        connection.rollback(savepoint);
                    } catch (SQLException e) {
                        System.out.println("rollback до видаленої точки: " + e.getMessage());
                    }

                    connection.rollback();
                } finally {
                    connection.setAutoCommit(true);
                }
                // rollback до видаленої точки: SAVEPOINT checked does not exist

            } finally {
                dropTables(statement);
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    private static void insertOrder(Connection connection, int id, String customer) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO l8_order (id, customer) VALUES (?, ?)")) {
            insert.setInt(1, id);
            insert.setString(2, customer);
            insert.executeUpdate();
        }
    }

    private static void insertItem(Connection connection, int orderId, String product, int quantity)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO l8_order_item (order_id, product, quantity) VALUES (?, ?, ?)")) {
            insert.setInt(1, orderId);
            insert.setString(2, product);
            insert.setInt(3, quantity);
            insert.executeUpdate();
        }
    }

    private static int bonusOf(Statement statement) throws SQLException {
        try (ResultSet results = statement.executeQuery("SELECT bonus FROM l8_order WHERE id = 1")) {
            results.next();
            return results.getInt("bonus");
        }
    }

    private static void printOrders(Statement statement) throws SQLException {
        String sql = """
                SELECT o.id, o.customer, o.bonus, i.product, i.quantity
                FROM l8_order AS o
                LEFT JOIN l8_order_item AS i ON i.order_id = o.id
                ORDER BY o.id, i.product
                """;

        int currentOrder = 0;
        try (ResultSet results = statement.executeQuery(sql)) {
            while (results.next()) {
                int id = results.getInt("id");
                if (id != currentOrder) {
                    System.out.println("  Замовлення #" + id + " (" + results.getString("customer")
                            + "), бонуси: " + results.getInt("bonus"));
                    currentOrder = id;
                }
                if (results.getString("product") != null) {
                    System.out.println("    " + results.getString("product") + " × " + results.getInt("quantity"));
                }
            }
        }
    }

    private static void dropTables(Statement statement) throws SQLException {
        statement.executeUpdate("DROP TABLE IF EXISTS l8_order_item");
        statement.executeUpdate("DROP TABLE IF EXISTS l8_order");
    }
}
