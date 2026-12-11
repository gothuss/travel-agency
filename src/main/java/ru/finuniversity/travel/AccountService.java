package ru.finuniversity.travel;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Регистрирует пользователей, загружает учётные данные и меняет роли. */
@Service
public class AccountService implements UserDetailsService {
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final String adminLogin;

    /**
     * Подключает хранилище и настройки учётных записей.
     * @param accounts репозиторий учётных записей
     * @param encoder кодировщик пароля
     * @param adminLogin зарезервированный логин первоначального администратора
     */
    AccountService(AccountRepository accounts, PasswordEncoder encoder, @Value("${app.admin.login}") String adminLogin) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.adminLogin = normalize(adminLogin);
    }

    /** {@inheritDoc} */
    @Override
    public UserDetails loadUserByUsername(String login) {
        Account account = accounts.findByLogin(normalize(login))
                .orElseThrow(() -> new UsernameNotFoundException("Учётная запись не найдена"));
        return User.withUsername(account.login).password(account.passwordHash).roles(account.role.name()).build();
    }

    /**
     * Создаёт учётную запись клиента с хешем пароля.
     * @param form данные новой учётной записи клиента
     */
    public void register(RegistrationForm form) {
        String login = normalize(form.login());
        if (login.equals(adminLogin) || accounts.existsByLogin(login)) {
            throw new BusinessException("Это имя пользователя уже занято");
        }
        try {
            accounts.saveAndFlush(new Account(login, form.displayName().strip(), hash(form.password()), Role.CLIENT));
        } catch (DataIntegrityViolationException exception) {
            throw new BusinessException("Это имя пользователя уже занято");
        }
    }

    /**
     * Загружает список для администратора.
     * @return учётные записи в порядке логинов
     */
    public List<Account> list() {
        return accounts.findAll(Sort.by("login"));
    }

    /**
     * Назначает роль и защищает роль действующего и первоначального администратора.
     * @param actor логин администратора
     * @param id идентификатор редактируемой записи
     * @param role новая роль
     */
    @Transactional
    public void changeRole(String actor, long id, Role role) {
        Account account = accounts.findById(id).orElseThrow(() -> new BusinessException("Пользователь не найден"));
        if (account.login.equals(actor) || account.login.equals(adminLogin)) {
            throw new BusinessException("Роль этой учётной записи защищена от изменения");
        }
        account.role = role;
    }

    /**
     * Создаёт первоначального администратора при первом запуске.
     * @param password заданный первоначальный пароль или пустая строка
     */
    void bootstrapAdmin(String password) {
        if (!password.isEmpty() && !accounts.existsByLogin(adminLogin)) {
            if (password.length() < 12) {
                throw new IllegalArgumentException("APP_ADMIN_PASSWORD должен содержать минимум 12 символов");
            }
            accounts.save(new Account(adminLogin, "Администратор", hash(password), Role.ADMIN));
        }
    }

    private String hash(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException("Сократите пароль до 72 байт в кодировке UTF-8");
        }
        return encoder.encode(password);
    }

    private static String normalize(String login) {
        return login.strip().toLowerCase(Locale.ROOT);
    }
}

