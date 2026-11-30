package ua.com.javarush.jsquad.m4;

/**
 * Лекція #7 «JDBC» — зміст модуля.
 * <p>
 * Перед запуском прикладів підніміть навчальну базу:
 * <pre>{@code
 * cd w3 && docker compose up -d
 * }</pre>
 * Параметри підключення лежать в одному місці — {@link DbConfig}.
 * Кожен приклад має власний {@code main} і запускається окремо.
 * Якщо база не запущена, приклад не впаде, а підкаже, що зробити.
 * <p>
 * Порядок вивчення повторює план лекції:
 * <ol>
 *     <li>{@link Example01_Connection} — DriverManager, Connection, JDBC URL;</li>
 *     <li>{@link Example02_StatementResultSet} — перший запит: Statement, executeQuery(), ResultSet;</li>
 *     <li>{@link Example03_ResultSetNavigation} — поточний рядок: next(), previous(), absolute(), relative();</li>
 *     <li>{@link Example04_ResultSetMetaData} — дані про результат: колонки, типи, універсальний друк таблиці;</li>
 *     <li>{@link Example05_TypeMapping} — типи SQL і Java: getXxx(), NULL, getObject();</li>
 *     <li>{@link Example06_DateTime} — дата і час: LocalDate, LocalDateTime, часовий пояс з'єднання;</li>
 *     <li>{@link Example07_StatementExecute} — executeQuery(), executeUpdate(), execute();</li>
 *     <li>{@link Example08_ConnectionErrors} — чотири помилки підключення;</li>
 *     <li>{@link Example09_SqlException} — SQLException і його нащадки.</li>
 * </ol>
 * Приклади 1–6 і 8 тільки читають дані. Приклади 7 і 9 працюють на власних
 * таблицях ({@code l7_task}, {@code l7_user}), які самі створюють і видаляють, —
 * таблиці w3schools ніхто не змінює.
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("Лекція #7. JDBC");
        System.out.println();
        System.out.println("Перед запуском: cd w3 && docker compose up -d");
        System.out.println();
        System.out.println("Приклади (запускайте по одному, у такому порядку):");
        System.out.println("  Example01_Connection          — DriverManager, Connection, JDBC URL");
        System.out.println("  Example02_StatementResultSet  — перший запит: Statement, executeQuery(), ResultSet");
        System.out.println("  Example03_ResultSetNavigation — поточний рядок: next(), previous(), absolute(), relative()");
        System.out.println("  Example04_ResultSetMetaData   — дані про результат: колонки, типи, друк таблиці");
        System.out.println("  Example05_TypeMapping         — типи SQL і Java: getXxx(), NULL, getObject()");
        System.out.println("  Example06_DateTime            — дата і час: LocalDate, LocalDateTime, часовий пояс");
        System.out.println("  Example07_StatementExecute    — executeQuery(), executeUpdate(), execute()");
        System.out.println("  Example08_ConnectionErrors    — чотири помилки підключення");
        System.out.println("  Example09_SqlException        — SQLException і його нащадки");
    }
}
