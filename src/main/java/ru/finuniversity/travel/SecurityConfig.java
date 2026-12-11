package ru.finuniversity.travel;

import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** Настраивает вход, CSRF-защиту и проверки доступа на сервере. */
@Configuration
class SecurityConfig {
    /** Создаёт конфигурацию безопасности приложения. */
    SecurityConfig() {}

    /**
     * Настраивает хеширование паролей.
     * @return кодировщик на основе BCrypt
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /**
     * Настраивает правила доступа и завершает сеанс при смене роли.
     * @param http настройки HTTP-безопасности
     * @param accounts источник текущих ролей
     * @return цепочка фильтров
     * @throws Exception при ошибке конфигурации
     */
    @Bean
    SecurityFilterChain security(HttpSecurity http, AccountRepository accounts) throws Exception {
        var logout = new SecurityContextLogoutHandler();
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/register", "/app.css", "/error").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/staff/**").hasAnyRole("MANAGER", "ADMIN")
                .requestMatchers("/my/**", "/tours/*/apply").hasRole("CLIENT")
                .anyRequest().authenticated());
        http.formLogin(login -> login.loginPage("/login").defaultSuccessUrl("/tours"));
        http.logout(options -> options.logoutSuccessUrl("/login?logout"));
        http.addFilterBefore((request, response, chain) -> {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && !(authentication instanceof AnonymousAuthenticationToken)) {
                Optional<Account> account = accounts.findByLogin(authentication.getName());
                if (account.isEmpty() || !authentication.getAuthorities().contains(
                        new SimpleGrantedAuthority("ROLE_" + account.get().role.name()))) {
                    logout.logout((jakarta.servlet.http.HttpServletRequest) request,
                            (jakarta.servlet.http.HttpServletResponse) response, authentication);
                }
            }
            chain.doFilter(request, response);
        }, AuthorizationFilter.class);
        return http.build();
    }
}

