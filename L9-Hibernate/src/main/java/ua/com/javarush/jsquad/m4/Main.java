package ua.com.javarush.jsquad.m4;

/**
 * Лекція #9 «ORM анотації, Entity, Hibernate» — зміст модуля.
 * <p>
 * Перед запуском прикладів підніміть навчальну базу:
 * <pre>{@code
 * cd w3 && docker compose up -d
 * }</pre>
 * Параметри підключення лежать в одному місці — {@code src/main/resources/hibernate.properties}.
 * Кожен приклад має власний {@code main} і запускається окремо.
 * Якщо база не запущена, приклад не впаде, а підкаже, що зробити.
 * <p>
 * Порядок вивчення повторює план лекції (≈ 80 хв):
 * <ol>
 *     <li>{@link Example01_JdbcVsHibernate} — навіщо ORM: та сама задача через JDBC і Hibernate (10 хв);</li>
 *     <li>{@link Example02_EntityAnnotations} — @Entity, @Table, @Id, @GeneratedValue, @Column, validate (20 хв);</li>
 *     <li>{@link Example03_Configuration} — hibernate.properties, hibernate.cfg.xml, налаштування в коді (15 хв);</li>
 *     <li>{@link Example04_Crud} — find(), persist(), remove() і транзакції (20 хв);</li>
 *     <li>{@link Example05_SchemaGeneration} — hbm2ddl.auto: create, update, create-drop (15 хв).</li>
 * </ol>
 * Entity-класи для таблиць w3schools — у пакеті {@code entity}: {@code Shipper} (Shippers)
 * і {@code Product} (Products). Hibernate працює з w3schools у режимі {@code validate}
 * і схему не змінює; приклад 4 відкочує свої зміни. Приклад 5 створює таблиці,
 * тому працює з окремою БД {@code l9_hibernate} і прибирає за собою.
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("Лекція #9. ORM анотації, Entity, Hibernate");
        System.out.println();
        System.out.println("Перед запуском: cd w3 && docker compose up -d");
        System.out.println();
        System.out.println("Приклади (запускайте по одному, у такому порядку):");
        System.out.println("  Example01_JdbcVsHibernate   — навіщо ORM: та сама задача через JDBC і Hibernate");
        System.out.println("  Example02_EntityAnnotations — @Entity, @Table, @Id, @GeneratedValue, @Column, validate");
        System.out.println("  Example03_Configuration     — hibernate.properties, hibernate.cfg.xml, налаштування в коді");
        System.out.println("  Example04_Crud              — find(), persist(), remove() і транзакції");
        System.out.println("  Example05_SchemaGeneration  — hbm2ddl.auto: create, update, create-drop");
    }
}
