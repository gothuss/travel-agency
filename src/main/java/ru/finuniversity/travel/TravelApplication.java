package ru.finuniversity.travel;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/** Запускает информационно-справочную систему туристического агентства. */
@SpringBootApplication
public class TravelApplication {
    /** Создаёт экземпляр конфигурации Spring Boot. */
    public TravelApplication() {}

    /**
     * Запускает веб-сервер и создаёт контекст приложения.
     * @param args аргументы запуска Spring Boot
     */
    public static void main(String[] args) {
        SpringApplication.run(TravelApplication.class, args);
    }

    /**
     * Предоставляет единый источник текущей даты и времени.
     * @return часы для проверки дат поездок и фиксации времени обработки
     */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}

