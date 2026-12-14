package ua.com.javarush.jsquad.m4.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.SoftDelete;

/**
 * Відгук покупця — для прикладу про м'яке видалення.
 * <p>
 * У w3schools такої таблиці немає, тож {@code Example06_SoftDelete} сам створює
 * {@code l11_reviews} і сам її видаляє.
 * <p>
 * {@code @SoftDelete} — {@code remove()} не стирає рядок, а ставить
 * {@code deleted = true}, а всі запити Hibernate самі додають {@code where deleted = false}.
 * Колонку {@code deleted} в класі описувати не треба — нею керує Hibernate.
 */
@Entity
@Table(name = "l11_reviews")
@SoftDelete   // колонка за замовчуванням — deleted
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String text;

    public Review() {
    }

    public Review(String text) {
        this.text = text;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    @Override
    public String toString() {
        return "Review{id=" + id + ", text='" + text + "'}";
    }
}
