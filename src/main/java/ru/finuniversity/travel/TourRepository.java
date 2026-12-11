package ru.finuniversity.travel;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

/** Хранение и поиск туров. */
interface TourRepository extends JpaRepository<Tour, Long>, JpaSpecificationExecutor<Tour> {
    /**
     * Блокирует тур до окончания транзакции, которая меняет доступность мест.
     * @param id идентификатор тура
     * @return заблокированный тур при наличии записи
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Tour t where t.id = :id")
    Optional<Tour> lock(@Param("id") long id);
}

