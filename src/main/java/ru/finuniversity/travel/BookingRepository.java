package ru.finuniversity.travel;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

/** Запросы к истории заявок и подсчёт занятых мест. */
interface BookingRepository extends JpaRepository<Booking, Long> {
    /**
     * Загружает историю клиента от новых заявок к старым.
     * @param login логин клиента
     * @return список его заявок
     */
    List<Booking> findByAccountLoginOrderByCreatedAtDescIdDesc(String login);
    /**
     * Загружает общую очередь от новых заявок к старым.
     * @return список заявок
     */
    List<Booking> findAllByOrderByCreatedAtDescIdDesc();
    /**
     * Загружает очередь для одного статуса.
     * @param status требуемый статус
     * @return список подходящих заявок
     */
    List<Booking> findByStatusOrderByCreatedAtDescIdDesc(BookingStatus status);

    /**
     * Находит идентификатор тура по заявке перед получением блокировки тура.
     * @param id идентификатор заявки
     * @return идентификатор тура при наличии заявки
     */
    @Query("select b.tour.id from Booking b where b.id = :id")
    Optional<Long> findTourId(@Param("id") long id);

    /**
     * Суммирует число путешественников по заявкам заданного статуса.
     * @param id идентификатор тура
     * @param status статус заявок
     * @return число путешественников
     */
    @Query("select coalesce(sum(b.travelers), 0) from Booking b where b.tour.id = :id and b.status = :status")
    long travelersWithStatus(@Param("id") long id, @Param("status") BookingStatus status);

    /**
     * Проверяет, есть ли у тура история заявок.
     * @param id идентификатор тура
     * @return признак наличия заявок
     */
    boolean existsByTourId(long id);
    /**
     * Проверяет наличие заявки клиента в заданных статусах.
     * @param tourId идентификатор тура
     * @param accountId идентификатор клиента
     * @param statuses учитываемые статусы
     * @return признак наличия заявки
     */
    boolean existsByTourIdAndAccountIdAndStatusIn(long tourId, long accountId, List<BookingStatus> statuses);
    /**
     * Считает заявки с одним статусом.
     * @param status статус заявок
     * @return количество заявок
     */
    long countByStatus(BookingStatus status);
    /**
     * Загружает заявки, по которым сотрудник принял решение.
     * @return заявки с датой обработки
     */
    List<Booking> findByProcessedAtIsNotNull();
}

