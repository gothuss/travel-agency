package ru.finuniversity.travel;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

/** Проверяемые параметры редактирования тура.
 * @param title название
 * @param destination направление
 * @param description программа
 * @param departure дата выезда
 * @param nights продолжительность в ночах
 * @param price цена одного места
 * @param capacity вместимость
 */
public record TourForm(
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 80) String destination,
        @NotBlank @Size(max = 1000) String description,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate departure,
        @NotNull @Min(1) @Max(60) Integer nights,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull @Min(1) @Max(500) Integer capacity) {
    /**
     * Заполняет форму данными существующего тура.
     * @param tour редактируемый тур
     * @return начальные значения формы
     */
    static TourForm from(Tour tour) {
        return new TourForm(tour.title, tour.destination, tour.description, tour.departure,
                tour.nights, tour.price, tour.capacity);
    }
}

