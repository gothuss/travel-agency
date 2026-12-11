package ru.finuniversity.travel;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Готовит первоначального администратора и демонстрационные туры по запросу. */
@Configuration
class SampleData {
    /** Создаёт конфигурацию первоначального заполнения. */
    SampleData() {}

    /**
     * Создаёт задачу инициализации при запуске приложения.
     * @param accounts сервис первоначального администратора
     * @param agency сервис сохранения туров
     * @param tours репозиторий для проверки наличия записей
     * @param clock часы для расчёта будущих дат
     * @param password первоначальный пароль администратора
     * @param demo признак заполнения каталога примерами
     * @return задача начального заполнения
     */
    @Bean
    ApplicationRunner prepareData(AccountService accounts, AgencyService agency, TourRepository tours, Clock clock,
            @Value("${app.admin.password}") String password, @Value("${APP_DEMO_DATA:false}") boolean demo) {
        return args -> {
            accounts.bootstrapAdmin(password);
            if (demo && tours.count() == 0) {
                LocalDate today = LocalDate.now(clock);
                agency.saveTour(null, new TourForm("Выходные в Казани", "Россия · Казань",
                        "Пешеходная экскурсия по центру, посещение Кремля и свободный вечер у набережной.",
                        today.plusDays(20), 2, new BigDecimal("18400"), 14));
                agency.saveTour(null, new TourForm("Тропы Ликийского побережья", "Турция · Анталья",
                        "Маршрут по прибрежным тропам, размещение в небольших отелях и трансферы между стоянками.",
                        today.plusDays(55), 7, new BigDecimal("68900"), 12));
                agency.saveTour(null, new TourForm("Весна в Ереване", "Армения · Ереван",
                        "Экскурсии по городу, поездка к озеру Севан и время для самостоятельных прогулок.",
                        today.plusDays(100), 4, new BigDecimal("42500"), 18));
                agency.saveTour(null, new TourForm("Поезда и горы", "Россия · Карелия",
                        "Выезд к Ладожским шхерам, горный парк и вечер в Сортавале.",
                        today.plusDays(32), 3, new BigDecimal("29750"), 16));
            }
        };
    }
}

