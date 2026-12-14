package ua.com.javarush.jsquad.m4;

/**
 * Лекція #10 «HQL, Запити до бази даних» — зміст модуля.
 * <p>
 * Перед запуском прикладів підніміть навчальну базу:
 * <pre>{@code
 * cd w3 && docker compose up -d
 * }</pre>
 * Параметри підключення — {@code src/main/resources/hibernate.properties},
 * реєстрація Entity — {@link HibernateUtil#newSessionFactory()}.
 * Кожен приклад має власний {@code main} і запускається окремо.
 * <p>
 * Порядок вивчення повторює план лекції:
 * <ol>
 *     <li>{@link Example01_HqlBasics} — from, select, distinct, аліаси, list(), uniqueResult();</li>
 *     <li>{@link Example02_QueryMethods} — stream(), scroll(), executeUpdate();</li>
 *     <li>{@link Example03_JoinHql} — @ManyToOne, неявний і явний join, update з об'єктом;</li>
 *     <li>{@link Example04_Parameters} — :param, setParameterList(), SQL-ін'єкція;</li>
 *     <li>{@link Example05_PagingSorting} — order by, setFirstResult(), setMaxResults();</li>
 *     <li>{@link Example06_Functions} — count, sum, min, max, avg, group by, having;</li>
 *     <li>{@link Example07_NamedQueries} — @NamedQuery і createNamedQuery();</li>
 *     <li>{@link Example08_NativeQuery} — createNativeQuery(): SQL усередині Hibernate.</li>
 * </ol>
 * Entity-класи — у пакеті {@code entity}: {@code Employee}, {@code Customer},
 * {@code Order} (з {@code @ManyToOne} на Customer і Employee), {@code Product}.
 * Hibernate працює з w3schools у режимі {@code validate}; приклади, що змінюють
 * дані (2 і 3), відкочують зміни через {@code rollback()}.
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("Лекція #10. HQL, Запити до бази даних");
        System.out.println();
        System.out.println("Перед запуском: cd w3 && docker compose up -d");
        System.out.println();
        System.out.println("Приклади (запускайте по одному, у такому порядку):");
        System.out.println("  Example01_HqlBasics      — from, select, distinct, аліаси, list(), uniqueResult()");
        System.out.println("  Example02_QueryMethods   — stream(), scroll(), executeUpdate()");
        System.out.println("  Example03_JoinHql        — @ManyToOne, неявний і явний join, update з об'єктом");
        System.out.println("  Example04_Parameters     — :param, setParameterList(), SQL-ін'єкція");
        System.out.println("  Example05_PagingSorting  — order by, setFirstResult(), setMaxResults()");
        System.out.println("  Example06_Functions      — count, sum, min, max, avg, group by, having");
        System.out.println("  Example07_NamedQueries   — @NamedQuery і createNamedQuery()");
        System.out.println("  Example08_NativeQuery    — createNativeQuery(): SQL усередині Hibernate");
    }
}
