package ru.finuniversity.travel;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Доступ к учётным записям через JPA. */
interface AccountRepository extends JpaRepository<Account, Long> {
    /**
     * Ищет учётную запись по нормализованному логину.
     * @param login нормализованный логин
     * @return учётная запись при наличии
     */
    Optional<Account> findByLogin(String login);
    /**
     * Проверяет занятость логина.
     * @param login нормализованный логин
     * @return признак существования записи
     */
    boolean existsByLogin(String login);
}

