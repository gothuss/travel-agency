package ru.finuniversity.travel;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.persistence.*;

/** Поездка по конкретному направлению на определённую дату. */
@Entity
@Table(name = "tours")
public class Tour {
    /** Идентификатор тура. */
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    /** Коммерческое название. */
    @Column(nullable = false, length = 100)
    public String title;

    /** Страна или регион назначения. */
    @Column(nullable = false, length = 80)
    public String destination;

    /** Название в нижнем регистре для поиска и сортировки. */
    @Column(nullable = false, length = 200)
    String searchTitle;

    /** Направление в нижнем регистре для поиска. */
    @Column(nullable = false, length = 160)
    String searchDestination;

    /** Краткая программа тура. */
    @Column(nullable = false, length = 1000)
    public String description;

    /** Дата выезда. */
    @Column(nullable = false)
    public LocalDate departure;

    /** Продолжительность в ночах. */
    @Column(nullable = false)
    public int nights;

    /** Цена одного места в рублях. */
    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal price;

    /** Вместимость тура. */
    @Column(nullable = false)
    public int capacity;

    /** Конструктор для JPA и создания черновика поездки. */
    protected Tour() {}
}

