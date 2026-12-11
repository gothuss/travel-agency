package ru.finuniversity.travel;

import jakarta.persistence.*;

/** Учётная запись пользователя агентства. */
@Entity
@Table(name = "accounts")
public class Account {
    /** Идентификатор пользователя. */
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    /** Уникальное имя для входа. */
    @Column(nullable = false, unique = true, length = 40)
    public String login;

    /** Имя для отображения в интерфейсе. */
    @Column(nullable = false, length = 100)
    public String displayName;

    /** Хеш пароля для проверки при входе. */
    @Column(nullable = false, length = 100)
    String passwordHash;

    /** Назначенная роль. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    public Role role;

    /** Конструктор для JPA. */
    protected Account() {}

    /**
     * Создаёт новую учётную запись.
     * @param login уникальное имя для входа
     * @param displayName имя для интерфейса
     * @param passwordHash хеш пароля
     * @param role начальная роль
     */
    Account(String login, String displayName, String passwordHash, Role role) {
        this.login = login;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.role = role;
    }
}

