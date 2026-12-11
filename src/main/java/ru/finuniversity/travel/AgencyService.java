package ru.finuniversity.travel;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Ведёт каталог, обрабатывает заявки и рассчитывает показатели агентства. */
@Service
public class AgencyService {
    private static final List<BookingStatus> ACTIVE = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);
    private final TourRepository tours;
    private final BookingRepository bookings;
    private final AccountRepository accounts;
    private final Clock clock;

    /**
     * Подключает доступ к данным агентства.
     * @param tours репозиторий туров
     * @param bookings репозиторий заявок
     * @param accounts репозиторий клиентов
     * @param clock источник даты выезда и времени операций
     */
    AgencyService(TourRepository tours, BookingRepository bookings, AccountRepository accounts, Clock clock) {
        this.tours = tours;
        this.bookings = bookings;
        this.accounts = accounts;
        this.clock = clock;
    }

    /**
     * Ищет туры по названию или направлению, дате и бюджету.
     * @param query фрагмент названия или направления
     * @param from самая ранняя дата выезда
     * @param budget верхняя граница цены за человека
     * @param order способ сортировки
     * @param staff признак сотрудника, которому доступны прошедшие поездки
     * @return подходящие туры
     */
    public List<Tour> catalog(String query, LocalDate from, BigDecimal budget, String order, boolean staff) {
        String term = query.strip().toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now(clock);
        LocalDate earliest = staff || (from != null && from.isAfter(today)) ? from : today;
        Specification<Tour> criteria = Specification.unrestricted();
        if (!term.isEmpty()) {
            criteria = criteria.and((root, ignored, cb) -> cb.or(
                    cb.greaterThan(cb.locate(root.get("searchTitle"), term), 0),
                    cb.greaterThan(cb.locate(root.get("searchDestination"), term), 0)));
        }
        if (earliest != null) {
            criteria = criteria.and((root, ignored, cb) -> cb.greaterThanOrEqualTo(root.get("departure"), earliest));
        }
        if (budget != null) {
            criteria = criteria.and((root, ignored, cb) -> cb.lessThanOrEqualTo(root.get("price"), budget));
        }
        Sort sort = switch (order) {
            case "price" -> Sort.by("price", "departure", "id");
            case "title" -> Sort.by("searchTitle", "departure", "id");
            default -> Sort.by("departure", "id");
        };
        return tours.findAll(criteria, sort);
    }

    /**
     * Загружает сведения о поездке для карточки тура.
     * @param id идентификатор тура
     * @return найденный тур
     */
    public Tour tour(long id) {
        return tours.findById(id).orElseThrow(() -> missing("Тур не найден"));
    }

    /**
     * Вычитает подтверждённые места из полной вместимости.
     * @param tour поездка
     * @return число мест, ещё не подтверждённых по заявкам
     */
    public long seats(Tour tour) {
        return tour.capacity - bookings.travelersWithStatus(tour.id, BookingStatus.CONFIRMED);
    }

    /**
     * Проверяет доступность подачи заявки по дате выезда.
     * @param tour поездка
     * @return true, если день выезда уже прошёл
     */
    boolean hasDeparted(Tour tour) {
        return tour.departure.isBefore(LocalDate.now(clock));
    }

    /**
     * Сохраняет поездку и проверяет ограничения, связанные с существующими заявками.
     * @param id идентификатор тура при изменении или null при создании
     * @param form проверенные параметры тура
     */
    @Transactional
    public void saveTour(Long id, TourForm form) {
        Tour tour = id == null ? new Tour() : lockedTour(id);
        boolean departureChanged = id == null || !form.departure().equals(tour.departure);
        if (departureChanged && form.departure().isBefore(LocalDate.now(clock))) {
            throw new BusinessException("Дата выезда не может быть в прошлом");
        }
        if (id != null) {
            if (departureChanged && bookings.existsByTourId(id)) {
                throw new BusinessException("По туру уже есть заявки. Для другой даты создайте новый тур");
            }
            if (form.capacity() < bookings.travelersWithStatus(id, BookingStatus.CONFIRMED)) {
                throw new BusinessException("Вместимость меньше числа подтверждённых мест");
            }
        }
        tour.title = form.title().strip();
        tour.destination = form.destination().strip();
        tour.searchTitle = tour.title.toLowerCase(Locale.ROOT);
        tour.searchDestination = tour.destination.toLowerCase(Locale.ROOT);
        tour.description = form.description().strip();
        tour.departure = form.departure();
        tour.nights = form.nights();
        tour.price = form.price();
        tour.capacity = form.capacity();
        tours.save(tour);
    }

    /**
     * Удаляет поездку, для которой нет истории заявок.
     * @param id идентификатор тура
     */
    @Transactional
    public void deleteTour(long id) {
        Tour tour = lockedTour(id);
        if (bookings.existsByTourId(id)) {
            throw new BusinessException("Тур с заявками нельзя удалить");
        }
        tours.delete(tour);
    }

    /**
     * Подаёт заявку с числом путешественников и фиксирует текущую цену.
     * @param id идентификатор тура
     * @param login логин клиента
     * @param travelers размер группы
     * @return сохранённая заявка
     */
    @Transactional
    public Booking apply(long id, String login, int travelers) {
        Tour tour = lockedTour(id);
        Account account = accounts.findByLogin(login).orElseThrow(() -> missing("Пользователь не найден"));
        checkDeparture(tour);
        if (travelers < 1 || travelers > 12 || travelers > seats(tour)) {
            throw new BusinessException("Укажите от 1 до 12 путешественников в пределах доступных мест");
        }
        if (bookings.existsByTourIdAndAccountIdAndStatusIn(id, account.id, ACTIVE)) {
            throw new BusinessException("У вас уже есть активная заявка на этот тур");
        }
        return bookings.save(new Booking(tour, account, travelers, clock.instant()));
    }

    /**
     * Загружает личную историю заявок.
     * @param login логин клиента
     * @return его заявки от новых к старым
     */
    public List<Booking> clientBookings(String login) {
        return bookings.findByAccountLoginOrderByCreatedAtDescIdDesc(login);
    }

    /**
     * Загружает рабочий список заявок для сотрудника.
     * @param status фильтр по статусу, допускается null
     * @return заявки для обработки
     */
    public List<Booking> staffBookings(BookingStatus status) {
        return status == null ? bookings.findAllByOrderByCreatedAtDescIdDesc()
                : bookings.findByStatusOrderByCreatedAtDescIdDesc(status);
    }

    /**
     * Отзывает заявку владельца до выезда и освобождает подтверждённые места.
     * @param id идентификатор заявки
     * @param login логин заявителя
     */
    @Transactional
    public void cancel(long id, String login) {
        Booking booking = lockedBooking(id);
        if (!booking.account.login.equals(login)) {
            throw missing("Заявка не найдена");
        }
        if (!ACTIVE.contains(booking.status)) {
            throw new BusinessException("Заявка уже закрыта");
        }
        checkDeparture(booking.tour);
        booking.status = BookingStatus.CANCELLED;
    }

    /**
     * Сохраняет решение менеджера, проверяя вместимость при подтверждении.
     * @param id идентификатор заявки
     * @param decision подтверждение или отказ
     */
    @Transactional
    public void decide(long id, BookingStatus decision) {
        Booking booking = lockedBooking(id);
        if (booking.status != BookingStatus.PENDING) {
            throw new BusinessException("Решение по этой заявке уже принято");
        }
        if (decision != BookingStatus.CONFIRMED && decision != BookingStatus.REJECTED) {
            throw new BusinessException("Выберите подтверждение или отказ");
        }
        if (decision == BookingStatus.CONFIRMED) {
            checkDeparture(booking.tour);
            if (booking.travelers > seats(booking.tour)) {
                throw new BusinessException("Для подтверждения не хватает свободных мест");
            }
        }
        booking.status = decision;
        booking.processedAt = clock.instant();
    }

    /**
     * Собирает данные для страницы статистики.
     * @return счётчики агентства и среднее время до решения
     */
    @Transactional(readOnly = true)
    public Summary statistics() {
        long minutes = Math.round(bookings.findByProcessedAtIsNotNull().stream()
                .mapToLong(b -> Duration.between(b.createdAt, b.processedAt).toMinutes())
                .average().orElse(0));
        return new Summary(accounts.count(), tours.count(), bookings.count(),
                bookings.countByStatus(BookingStatus.PENDING), bookings.countByStatus(BookingStatus.CONFIRMED), minutes);
    }

    /**
     * Сводка за весь период работы агентства.
     * @param users зарегистрированные пользователи
     * @param tours туры
     * @param bookings все заявки
     * @param pending ожидающие заявки
     * @param confirmed подтверждённые заявки
     * @param minutes среднее время обработки в минутах
     */
    public record Summary(long users, long tours, long bookings, long pending, long confirmed, long minutes) {}

    private Tour lockedTour(long id) {
        return tours.lock(id).orElseThrow(() -> missing("Тур не найден"));
    }

    private Booking lockedBooking(long id) {
        long tourId = bookings.findTourId(id).orElseThrow(() -> missing("Заявка не найдена"));
        lockedTour(tourId);
        return bookings.findById(id).orElseThrow(() -> missing("Заявка не найдена"));
    }

    private void checkDeparture(Tour tour) {
        if (hasDeparted(tour)) {
            throw new BusinessException("Дата выезда уже прошла");
        }
    }

    private static ResponseStatusException missing(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}

