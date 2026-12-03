package ua.com.javarush.jsquad.m4;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>CallableStatement</b> — виклик збережених процедур.
 * <p>
 * Збережена процедура — це іменований шматок SQL-коду, який лежить у самій базі.
 * {@code CallableStatement} успадковує {@code PreparedStatement} і вміє передавати
 * процедурі параметри трьох видів:
 * <ul>
 *     <li>{@code IN} — значення йде в процедуру (як звичайний параметр);</li>
 *     <li>{@code OUT} — процедура повертає значення через параметр;</li>
 *     <li>{@code INOUT} — значення йде в процедуру, змінюється і повертається.</li>
 * </ul>
 * Крім того, процедура може повернути один або кілька {@code ResultSet}.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * // Процедура в MySQL:
 * CREATE PROCEDURE country_stats(IN p_country VARCHAR(255), OUT p_count INT) ...
 *
 * // Виклик з Java: escape-синтаксис JDBC {call ...} однаковий для всіх СУБД
 * try (CallableStatement call = connection.prepareCall("{call country_stats(?, ?)}")) {
 *     call.setString(1, "Germany");                  // IN
 *     call.registerOutParameter(2, Types.INTEGER);   // OUT — реєструємо до виконання
 *     call.execute();
 *     int count = call.getInt(2);                    // читаємо після виконання
 * }
 * }</pre>
 * Аналогія з життя: кавовий автомат. Не треба знати, як він меле зерна й гріє
 * воду, — натискаєш «Капучино» (назва процедури), обираєш розмір (IN), а
 * отримуєш каву й решту (OUT).
 * <p>
 * Реальне застосування: банківські й облікові системи, де складна логіка
 * (нарахування відсотків, закриття дня) живе в базі й викликається з різних
 * застосунків. У сучасних Java-проєктах логіку частіше тримають у коді, але
 * процедури в «старих» базах трапляються постійно — і викликати їх доведеться.
 * <p>
 * Приклад сам створює процедури з префіксом {@code l8_} і видаляє їх наприкінці.
 * {@code DELIMITER}, який потрібен у консолі MySQL, у JDBC не потрібен: драйвер
 * відправляє весь текст {@code CREATE PROCEDURE} як одну команду.
 */
public class Example05_CallableStatement {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
             Statement statement = connection.createStatement()) {

            dropProcedures(statement);
            createProcedures(statement);

            try {

                // === БЛОК 1. Процедура з IN-параметром повертає ResultSet ===
                // Сценарій: у базі вже є процедура «клієнти країни», її написав
                // DBA. Нам лишається викликати її з Java й прочитати результат.

                try (CallableStatement call = connection.prepareCall("{call l8_customers_by_country(?)}")) {
                    call.setString(1, "Mexico");

                    try (ResultSet results = call.executeQuery()) {
                        while (results.next()) {
                            System.out.println(results.getString("CustomerName"));
                        }
                    }
                }
                // Ana Trujillo Emparedados y helados
                // Antonio Moreno Taquería
                // Centro comercial Moctezuma
                // Pericles Comidas clásicas
                // Tortuga Restaurante

                System.out.println();

                // === БЛОК 2. OUT-параметри ===
                // Сценарій: дашборд країни — скільки там клієнтів і замовлень.
                // Процедура рахує обидва числа і повертає їх через OUT-параметри.
                // Тип OUT-параметра реєструють до execute(), читають — після.

                try (CallableStatement call = connection.prepareCall("{call l8_country_stats(?, ?, ?)}")) {
                    String[] countries = {"Germany", "USA", "Ukraine"};

                    call.registerOutParameter(2, Types.INTEGER);
                    call.registerOutParameter(3, Types.INTEGER);

                    for (String country : countries) {
                        call.setString(1, country);
                        call.execute();

                        System.out.println(country + ": клієнтів " + call.getInt(2) + ", замовлень " + call.getInt(3));
                    }
                }
                // Germany: клієнтів 11, замовлень 25
                // USA: клієнтів 13, замовлень 29
                // Ukraine: клієнтів 0, замовлень 0

                System.out.println();

                // === БЛОК 3. INOUT-параметр ===
                // Сценарій: процедура знижки отримує ціну, зменшує її на відсоток
                // і повертає нову ціну в тому самому параметрі.

                try (CallableStatement call = connection.prepareCall("{call l8_apply_discount(?, ?)}")) {
                    call.setBigDecimal(1, new BigDecimal("250.00"));   // вхідне значення INOUT
                    call.registerOutParameter(1, Types.DECIMAL);       // і він же — вихідний
                    call.setInt(2, 15);                                // IN: відсоток знижки
                    call.execute();

                    System.out.println("250.00 зі знижкою 15% = " + call.getBigDecimal(1));
                }
                // 250.00 зі знижкою 15% = 212.50

                System.out.println();

                // === БЛОК 4. Кілька ResultSet з однієї процедури ===
                // Сценарій: картка категорії — назва категорії й три найдорожчі
                // товари. Процедура робить два SELECT, Java читає їх по черзі:
                // execute() повертає true, якщо перший результат — ResultSet,
                // getMoreResults() переходить до наступного.

                try (CallableStatement call = connection.prepareCall("{call l8_category_card(?)}")) {
                    call.setInt(1, 1);

                    boolean hasResultSet = call.execute();
                    int number = 1;

                    while (hasResultSet) {
                        System.out.println("ResultSet #" + number++ + ":");

                        try (ResultSet results = call.getResultSet()) {
                            while (results.next()) {
                                System.out.println("  " + results.getString(1) + " — " + results.getString(2));
                            }
                        }

                        hasResultSet = call.getMoreResults();
                    }
                }
                // ResultSet #1:
                //   Beverages — Soft drinks, coffees, teas, beers, and ales
                // ResultSet #2:
                //   Côte de Blaye — 263.5
                //   Ipoh Coffee — 46.0
                //   Chang — 19.0

                System.out.println();

                // === БЛОК 5. Виклик неіснуючої процедури ===
                // Сценарій: процедуру перейменували, а Java-код ні. Помилка
                // приходить від сервера як звичайний SQLException.

                try (CallableStatement call = connection.prepareCall("{call l8_no_such_procedure()}")) {
                    call.execute();
                } catch (SQLException e) {
                    System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());
                }
                // SQLSyntaxErrorException: PROCEDURE w3schools.l8_no_such_procedure does not exist

            } finally {
                dropProcedures(statement);
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    private static void createProcedures(Statement statement) throws SQLException {
        statement.execute("""
                CREATE PROCEDURE l8_customers_by_country(IN p_country VARCHAR(255))
                BEGIN
                    SELECT CustomerName
                    FROM Customers
                    WHERE Country = p_country
                    ORDER BY CustomerName;
                END
                """);

        statement.execute("""
                CREATE PROCEDURE l8_country_stats(IN p_country VARCHAR(255),
                                                  OUT p_customers INT,
                                                  OUT p_orders INT)
                BEGIN
                    SELECT COUNT(*)
                    INTO p_customers
                    FROM Customers
                    WHERE Country = p_country;

                    SELECT COUNT(*)
                    INTO p_orders
                    FROM Orders AS o
                    JOIN Customers AS c ON c.CustomerID = o.CustomerID
                    WHERE c.Country = p_country;
                END
                """);

        statement.execute("""
                CREATE PROCEDURE l8_apply_discount(INOUT p_price DECIMAL(10, 2), IN p_percent INT)
                BEGIN
                    SET p_price = p_price * (100 - p_percent) / 100;
                END
                """);

        statement.execute("""
                CREATE PROCEDURE l8_category_card(IN p_category INT)
                BEGIN
                    SELECT CategoryName, Description
                    FROM Categories
                    WHERE CategoryID = p_category;

                    SELECT ProductName, Price
                    FROM Products
                    WHERE CategoryID = p_category
                    ORDER BY Price DESC
                    LIMIT 3;
                END
                """);
    }

    private static void dropProcedures(Statement statement) throws SQLException {
        statement.execute("DROP PROCEDURE IF EXISTS l8_customers_by_country");
        statement.execute("DROP PROCEDURE IF EXISTS l8_country_stats");
        statement.execute("DROP PROCEDURE IF EXISTS l8_apply_discount");
        statement.execute("DROP PROCEDURE IF EXISTS l8_category_card");
    }
}
