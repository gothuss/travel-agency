package ru.finuniversity.travel;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.*;

/** Заявка клиента, сохраняющая цену на момент подачи. */
@Entity
@Table(name = "bookings")
public class Booking {
    /** Номер заявки. */
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    /** Выбранная поездка. */
    @ManyToOne(optional = false)
    public Tour tour;

    /** Учетная запись заявителя. */
    @ManyToOne(optional = false)
    public Account account;

    /** Число путешественников. */
    @Column(nullable = false)
    public int travelers;

    /** Итоговая цена в рублях. */
    @Column(nullable = false, precision = 14, scale = 2)
    public BigDecimal total;

    /** Текущее состояние заявки. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    public BookingStatus status;

    /** Момент подачи. */
    @Column(nullable = false)
    public Instant createdAt;

    /** Момент обработки менеджером. */
    public Instant processedAt;

    /** Конструктор для JPA. */
    protected Booking() {}

    /**
     * Формирует заявку, сохраняя цену тура на момент подачи.
     * @param tour выбранный тур
     * @param account учётная запись заявителя
     * @param travelers число путешественников
     * @param createdAt момент подачи
     */
    Booking(Tour tour, Account account, int travelers, Instant createdAt) {
        this.tour = tour;
        this.account = account;
        this.travelers = travelers;
        this.createdAt = createdAt;
        total = tour.price.multiply(BigDecimal.valueOf(travelers));
        status = BookingStatus.PENDING;
    }
}

