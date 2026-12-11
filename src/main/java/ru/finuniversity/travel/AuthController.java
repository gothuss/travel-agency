package ru.finuniversity.travel;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Показывает формы входа и регистрации клиента. */
@Controller
class AuthController {
    private final AccountService accounts;

    /**
     * Подключает сервис регистрации.
     * @param accounts операции с учётными записями
     */
    AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    /**
     * Открывает страницу входа.
     * @return шаблон входа
     */
    @GetMapping("/login")
    String login() {
        return "login";
    }

    /**
     * Открывает пустую форму регистрации.
     * @param model данные формы
     * @return шаблон регистрации
     */
    @GetMapping("/register")
    String registration(Model model) {
        model.addAttribute("form", new RegistrationForm("", "", ""));
        return "register";
    }

    /**
     * Обрабатывает регистрацию с проверкой полей.
     * @param form введённые данные
     * @param errors ошибки валидации
     * @param redirect одноразовое уведомление
     * @return форма с ошибками или перенаправление на вход
     */
    @PostMapping("/register")
    String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult errors,
            RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            return "register";
        }
        try {
            accounts.register(form);
        } catch (BusinessException exception) {
            errors.reject("registration.failed", exception.getMessage());
            return "register";
        }
        redirect.addFlashAttribute("notice", "Учётная запись создана. Теперь можно войти.");
        return "redirect:/login";
    }
}

