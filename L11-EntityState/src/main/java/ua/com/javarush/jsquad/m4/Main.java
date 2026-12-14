package ua.com.javarush.jsquad.m4;

/**
 * Лекція #11 «Hibernate: стан об'єкта, save, update, delete» — зміст модуля.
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
 *     <li>{@link Example01_EntityStates} — Transient, Persistent, Detached, Removed; dirty checking;</li>
 *     <li>{@link Example02_PersistMerge} — persist(), merge() (замість save/update/saveOrUpdate);</li>
 *     <li>{@link Example03_FindReferenceRefresh} — find(), getReference() (замість get/load), refresh();</li>
 *     <li>{@link Example04_Remove} — remove(), delete через HQL і нативний SQL;</li>
 *     <li>{@link Example05_CascadeOrphan} — cascade = ALL, orphanRemoval = true;</li>
 *     <li>{@link Example06_SoftDelete} — @SoftDelete: м'яке видалення.</li>
 * </ol>
 * Приклади 1–5 працюють з w3schools у режимі {@code validate} і відкочують усі
 * зміни через {@code rollback()}. Приклад 6 створює власну таблицю і видаляє її.
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("Лекція #11. Hibernate: стан об'єкта, save, update, delete");
        System.out.println();
        System.out.println("Перед запуском: cd w3 && docker compose up -d");
        System.out.println();
        System.out.println("Приклади (запускайте по одному, у такому порядку):");
        System.out.println("  Example01_EntityStates         — Transient, Persistent, Detached, Removed");
        System.out.println("  Example02_PersistMerge         — persist(), merge()");
        System.out.println("  Example03_FindReferenceRefresh — find(), getReference(), refresh()");
        System.out.println("  Example04_Remove               — remove(), delete через HQL і SQL");
        System.out.println("  Example05_CascadeOrphan        — каскадне видалення і orphanRemoval");
        System.out.println("  Example06_SoftDelete           — @SoftDelete: м'яке видалення");
    }
}
