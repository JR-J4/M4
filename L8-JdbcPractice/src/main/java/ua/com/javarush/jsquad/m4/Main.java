package ua.com.javarush.jsquad.m4;

/**
 * Лекція #8 «JDBC на практиці» — зміст модуля.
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
 *     <li>{@link Example01_Transactions} — AutoCommit, commit(), rollback();</li>
 *     <li>{@link Example02_Savepoint} — точки збереження: часткове скасування транзакції;</li>
 *     <li>{@link Example03_PreparedStatement} — запити з параметрами ?, setXxx(), згенеровані ключі;</li>
 *     <li>{@link Example04_SqlInjection} — чому не можна склеювати SQL з рядків;</li>
 *     <li>{@link Example05_CallableStatement} — збережені процедури: IN, OUT, INOUT;</li>
 *     <li>{@link Example06_Batch} — addBatch(), executeBatch(), rewriteBatchedStatements;</li>
 *     <li>{@link Example07_Blob} — двійкові дані: setBytes(), setBinaryStream(), Blob;</li>
 *     <li>{@link Example08_ResultSetTypes} — тип, concurrency, holdability, updatable ResultSet;</li>
 *     <li>{@link Example09_RowSet} — CachedRowSet, FilteredRowSet, JoinRowSet, JdbcRowSet, WebRowSet;</li>
 *     <li>{@link Example10_ConnectionPool} — пул з'єднань і DataSource.</li>
 * </ol>
 * Приклади 3, 9 і 10 читають таблиці w3schools. Приклади, що змінюють дані,
 * працюють на власних таблицях і процедурах з префіксом {@code l8_}: самі
 * створюють їх і самі видаляють — таблиці w3schools ніхто не змінює.
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("Лекція #8. JDBC на практиці");
        System.out.println();
        System.out.println("Перед запуском: cd w3 && docker compose up -d");
        System.out.println();
        System.out.println("Приклади (запускайте по одному, у такому порядку):");
        System.out.println("  Example01_Transactions      — AutoCommit, commit(), rollback()");
        System.out.println("  Example02_Savepoint         — точки збереження: часткове скасування транзакції");
        System.out.println("  Example03_PreparedStatement — запити з параметрами ?, setXxx(), згенеровані ключі");
        System.out.println("  Example04_SqlInjection      — чому не можна склеювати SQL з рядків");
        System.out.println("  Example05_CallableStatement — збережені процедури: IN, OUT, INOUT");
        System.out.println("  Example06_Batch             — addBatch(), executeBatch(), rewriteBatchedStatements");
        System.out.println("  Example07_Blob              — двійкові дані: setBytes(), setBinaryStream(), Blob");
        System.out.println("  Example08_ResultSetTypes    — тип, concurrency, holdability, updatable ResultSet");
        System.out.println("  Example09_RowSet            — CachedRowSet, FilteredRowSet, JoinRowSet та інші");
        System.out.println("  Example10_ConnectionPool    — пул з'єднань і DataSource");
    }
}
