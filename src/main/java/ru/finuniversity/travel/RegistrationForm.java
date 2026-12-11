package ru.finuniversity.travel;

import jakarta.validation.constraints.*;

/** Данные регистрации клиента.
 * @param displayName отображаемое имя
 * @param login имя для входа
 * @param password пароль
 */
public record RegistrationForm(
        @NotBlank @Size(max = 100) String displayName,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,40}", message = "{registration.login}") String login,
        @NotBlank @Size(min = 8, max = 64) String password) {}

