package ua.com.javarush.jsquad.m4;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Лекція #7 «JDBC».
 * <p>
 * Тема: <b>Узгодження типів SQL і Java</b> — методи {@code getXxx()}, {@code NULL}
 * і {@code getObject()}.
 * <p>
 * У SQL свої типи, у Java — свої. JDBC стандартизує, який метод яким типом читати:
 * <pre>{@code
 * INT                     getInt()
 * BIGINT                  getLong()
 * FLOAT, DOUBLE           getDouble()
 * DECIMAL                 getBigDecimal()
 * CHAR, VARCHAR, TEXT     getString()
 * DATE                    getDate()
 * TIME                    getTime()
 * TIMESTAMP, DATETIME     getTimestamp()
 * }</pre>
 * Синтаксис: усі методи побудовані за одним шаблоном і приймають або номер
 * колонки, або її ім'я:
 * <pre>{@code
 * results.getInt(1);
 * results.getInt("ProductID");
 * results.getObject("ProductID", Integer.class);   // значення або null
 * }</pre>
 * Аналогія з життя: обмін валют. Долари (SQL-тип) міняють на гривні (Java-тип)
 * за таблицею курсів. Попросиш видати долари «монетами по 1 копійці»
 * ({@code getInt()} для тексту) — касир відмовить.
 * <p>
 * Реальне застосування: будь-яке читання з БД. Найдорожчі помилки тут — гроші:
 * ціну, прочитану як {@code int}, обрізає до цілого, а {@code NULL}, прочитаний
 * як {@code int}, мовчки стає нулем.
 * <p>
 * Дати й час винесені в окремий приклад — {@link Example06_DateTime}.
 */
public class Example05_TypeMapping {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

            // === БЛОК 1. Кожному типу колонки — свій метод ===
            // Сценарій: картка товару на сайті. ProductID — INT, ProductName і Unit —
            // VARCHAR, Price — DOUBLE.

            String productSql = """
                    SELECT ProductID, ProductName, Unit, Price
                    FROM Products
                    WHERE ProductID = 1
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(productSql)) {

                if (results.next()) {
                    int id = results.getInt("ProductID");
                    String name = results.getString("ProductName");
                    String unit = results.getString("Unit");
                    double price = results.getDouble("Price");

                    System.out.println("#" + id + " " + name + " (" + unit + ") — " + price);
                }
            }
            // #1 Chais (10 boxes x 20 bags) — 18.0

            System.out.println();

            // === БЛОК 2. Одна колонка — різні методи ===
            // Сценарій: програміст прочитав ціну через getInt(), бо «і так працює».
            // Працює, але копійки зникли: 21.35 стало 21. Драйвер перетворює типи
            // мовчки, якщо перетворення можливе, — стежити за цим мусиш ти.

            String priceSql = """
                    SELECT ProductName, Price
                    FROM Products
                    WHERE ProductID = 5
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(priceSql)) {

                if (results.next()) {
                    double asDouble = results.getDouble("Price");
                    int asInt = results.getInt("Price");
                    String asString = results.getString("Price");
                    BigDecimal asBigDecimal = results.getBigDecimal("Price");

                    System.out.println("getDouble():     " + asDouble);
                    System.out.println("getInt():        " + asInt + "   <- дробова частина зникла");
                    System.out.println("getString():     \"" + asString + "\"");
                    System.out.println("getBigDecimal(): " + asBigDecimal);
                }
            }
            // getDouble():     21.35
            // getInt():        21   <- дробова частина зникла
            // getString():     "21.35"
            // getBigDecimal(): 21.35

            System.out.println();

            // === БЛОК 3. NULL: getInt() повертає 0 ===
            // Сценарій: звіт «номер останнього замовлення клієнта». У клієнтів без
            // замовлень там NULL. Примітив int не вміє зберігати null, тому getInt()
            // повертає 0 — і в звіті з'являється неіснуюче замовлення №0.
            // Два способи відрізнити NULL від нуля:
            //   wasNull()                      — питаємо одразу після getInt()
            //   getObject(колонка, Integer.class) — отримуємо Integer або null

            String lastOrderSql = """
                    SELECT c.CustomerName, MAX(o.OrderID) AS last_order_id
                    FROM Customers c
                    LEFT JOIN Orders o ON o.CustomerID = c.CustomerID
                    GROUP BY c.CustomerID, c.CustomerName
                    ORDER BY c.CustomerID
                    LIMIT 3
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(lastOrderSql)) {

                while (results.next()) {
                    String customer = results.getString("CustomerName");

                    int asInt = results.getInt("last_order_id");
                    boolean wasNull = results.wasNull();

                    Integer asObject = results.getObject("last_order_id", Integer.class);

                    System.out.printf("%-35s getInt = %-6d wasNull = %-6b getObject = %s%n",
                            customer, asInt, wasNull, asObject);
                }
            }
            // Alfreds Futterkiste                 getInt = 0      wasNull = true   getObject = null
            // Ana Trujillo Emparedados y helados  getInt = 10308  wasNull = false  getObject = 10308
            // Antonio Moreno Taquería             getInt = 10365  wasNull = false  getObject = 10365

            System.out.println();

            // === БЛОК 4. Перетворення неможливе — виняток ===
            // Сценарій: переплутали колонки й читаємо назву товару як число.
            // Текст «Chais» числом не стане — драйвер кидає SQLDataException.

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(productSql)) {

                if (results.next()) {
                    int broken = results.getInt("ProductName");
                    System.out.println("Сюди не дійдемо: " + broken);
                }

            } catch (SQLException e) {
                System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());
            }
            // SQLDataException: Cannot determine value type from string 'Chais'

            System.out.println();

            // === БЛОК 5. getObject() без типу: що обере сам драйвер ===
            // Сценарій: універсальний код (експорт, друк таблиці) не знає типів
            // наперед. getObject(i) повертає значення в «рідному» Java-класі колонки.

            String employeeSql = """
                    SELECT EmployeeID, LastName, BirthDate, Notes
                    FROM Employees
                    WHERE EmployeeID = 1
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(employeeSql)) {

                ResultSetMetaData metaData = results.getMetaData();

                if (results.next()) {
                    for (int i = 1; i <= metaData.getColumnCount(); i++) {
                        Object value = results.getObject(i);

                        System.out.printf("%-11s %-8s -> %s%n",
                                metaData.getColumnName(i),
                                metaData.getColumnTypeName(i),
                                value.getClass().getName());
                    }
                }
            }
            // EmployeeID  INT      -> java.lang.Integer
            // LastName    VARCHAR  -> java.lang.String
            // BirthDate   DATE     -> java.sql.Date
            // Notes       TEXT     -> java.lang.String

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }
}
