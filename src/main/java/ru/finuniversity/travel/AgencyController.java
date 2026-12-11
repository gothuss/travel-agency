package ru.finuniversity.travel;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Обрабатывает страницы каталога, заявок и рабочих разделов агентства. */
@Controller
class AgencyController {
    private final AgencyService agency;
    private final AccountService accounts;

    /**
     * Подключает прикладные сервисы.
     * @param agency операции с турами и заявками
     * @param accounts операции с пользователями
     */
    AgencyController(AgencyService agency, AccountService accounts) {
        this.agency = agency;
        this.accounts = accounts;
    }

    /**
     * Направляет пользователя в каталог.
     * @return перенаправление на каталог
     */
    @GetMapping("/")
    String home() {
        return "redirect:/tours";
    }

    /**
     * Показывает каталог с выбранными параметрами поиска.
     * @param q запрос по названию или направлению
     * @param from минимальная дата выезда
     * @param budget максимальная цена места
     * @param sort порядок сортировки
     * @param request запрос для проверки роли
     * @param model данные страницы
     * @return шаблон каталога
     */
    @GetMapping("/tours")
    String catalog(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) BigDecimal budget, @RequestParam(defaultValue = "date") String sort,
            HttpServletRequest request, Model model) {
        if (q.length() > 100) {
            throw new BusinessException("Сократите поисковый запрос до 100 символов");
        }
        if (budget != null && budget.signum() < 0) {
            throw new BusinessException("Бюджет должен быть положительным");
        }
        boolean staff = request.isUserInRole("ADMIN") || request.isUserInRole("MANAGER");
        model.addAttribute("tours", agency.catalog(q, from, budget, sort, staff));
        model.addAttribute("q", q);
        model.addAttribute("from", from);
        model.addAttribute("budget", budget);
        model.addAttribute("sort", sort);
        return "catalog";
    }

    /**
     * Показывает карточку тура и доступность подачи заявки.
     * @param id идентификатор тура
     * @param model данные карточки
     * @return шаблон карточки
     */
    @GetMapping("/tours/{id}")
    String tour(@PathVariable long id, Model model) {
        Tour tour = agency.tour(id);
        model.addAttribute("tour", tour);
        model.addAttribute("seats", agency.seats(tour));
        model.addAttribute("departed", agency.hasDeparted(tour));
        return "tour";
    }

    /**
     * Принимает заявку или показывает причину отказа.
     * @param id идентификатор тура
     * @param travelers размер группы
     * @param user текущий клиент
     * @param redirect одноразовое уведомление
     * @return перенаправление к заявкам или обратно к туру
     */
    @PostMapping("/tours/{id}/apply")
    String apply(@PathVariable long id, @RequestParam int travelers, Principal user, RedirectAttributes redirect) {
        try {
            Booking booking = agency.apply(id, user.getName(), travelers);
            redirect.addFlashAttribute("notice", "Заявка № " + booking.id + " отправлена менеджеру");
            return "redirect:/my/bookings";
        } catch (BusinessException exception) {
            redirect.addFlashAttribute("problem", exception.getMessage());
            return "redirect:/tours/" + id;
        }
    }

    /**
     * Показывает историю заявок клиента.
     * @param user текущий клиент
     * @param model данные страницы
     * @return шаблон личных заявок
     */
    @GetMapping("/my/bookings")
    String myBookings(Principal user, Model model) {
        model.addAttribute("bookings", agency.clientBookings(user.getName()));
        return "my-bookings";
    }

    /**
     * Отзывает заявку текущего клиента.
     * @param id идентификатор заявки
     * @param user текущий клиент
     * @param redirect одноразовое уведомление
     * @return перенаправление к личным заявкам
     */
    @PostMapping("/my/bookings/{id}/cancel")
    String cancel(@PathVariable long id, Principal user, RedirectAttributes redirect) {
        agency.cancel(id, user.getName());
        redirect.addFlashAttribute("notice", "Заявка отменена");
        return "redirect:/my/bookings";
    }

    /**
     * Загружает рабочий список заявок.
     * @param status необязательный фильтр
     * @param model данные страницы
     * @return шаблон заявок сотрудника
     */
    @GetMapping("/staff/bookings")
    String staffBookings(@RequestParam(required = false) BookingStatus status, Model model) {
        model.addAttribute("bookings", agency.staffBookings(status));
        model.addAttribute("statuses", BookingStatus.values());
        model.addAttribute("status", status);
        return "staff-bookings";
    }

    /**
     * Сохраняет решение сотрудника и подготавливает уведомление.
     * @param id идентификатор заявки
     * @param decision решение по заявке
     * @param redirect одноразовое уведомление
     * @return перенаправление к списку заявок
     */
    @PostMapping("/staff/bookings/{id}/decision")
    String decide(@PathVariable long id, @RequestParam BookingStatus decision, RedirectAttributes redirect) {
        try {
            agency.decide(id, decision);
            redirect.addFlashAttribute("notice", "Решение по заявке сохранено");
        } catch (BusinessException exception) {
            redirect.addFlashAttribute("problem", exception.getMessage());
        }
        return "redirect:/staff/bookings";
    }

    /**
     * Подготавливает форму создания тура.
     * @param model данные формы
     * @return шаблон редактора тура
     */
    @GetMapping("/staff/tours/new")
    String newTour(Model model) {
        model.addAttribute("form", new TourForm("", "", "", null, 1, null, 1));
        return "tour-form";
    }

    /**
     * Заполняет форму параметрами существующего тура.
     * @param id идентификатор тура
     * @param model данные формы
     * @return шаблон редактора тура
     */
    @GetMapping("/staff/tours/{id}/edit")
    String edit(@PathVariable long id, Model model) {
        model.addAttribute("id", id);
        model.addAttribute("form", TourForm.from(agency.tour(id)));
        return "tour-form";
    }

    /**
     * Сохраняет параметры тура после проверки формы.
     * @param id идентификатор тура или null при создании
     * @param form введённые данные
     * @param errors ошибки проверки
     * @param model данные формы
     * @param redirect одноразовое уведомление
     * @return шаблон формы при ошибке или перенаправление в каталог
     */
    @PostMapping({"/staff/tours", "/staff/tours/{id}"})
    String save(@PathVariable(required = false) Long id, @Valid @ModelAttribute("form") TourForm form,
            BindingResult errors, Model model, RedirectAttributes redirect) {
        model.addAttribute("id", id);
        if (errors.hasErrors()) {
            return "tour-form";
        }
        try {
            agency.saveTour(id, form);
        } catch (BusinessException exception) {
            errors.reject("tour.save", exception.getMessage());
            return "tour-form";
        }
        redirect.addFlashAttribute("notice", "Данные тура сохранены");
        return "redirect:/tours";
    }

    /**
     * Удаляет тур, если у него нет заявок.
     * @param id идентификатор тура
     * @param redirect одноразовое уведомление
     * @return перенаправление в каталог
     */
    @PostMapping("/staff/tours/{id}/delete")
    String delete(@PathVariable long id, RedirectAttributes redirect) {
        try {
            agency.deleteTour(id);
            redirect.addFlashAttribute("notice", "Тур удалён");
        } catch (BusinessException exception) {
            redirect.addFlashAttribute("problem", exception.getMessage());
        }
        return "redirect:/tours";
    }

    /**
     * Показывает сводные показатели агентства.
     * @param model показатели для страницы
     * @return шаблон статистики
     */
    @GetMapping("/staff/statistics")
    String statistics(Model model) {
        model.addAttribute("summary", agency.statistics());
        return "statistics";
    }

    /**
     * Показывает список пользователей и доступных ролей.
     * @param model данные страницы
     * @return шаблон управления пользователями
     */
    @GetMapping("/admin/users")
    String users(Model model) {
        model.addAttribute("users", accounts.list());
        model.addAttribute("roles", Role.values());
        return "users";
    }

    /**
     * Применяет изменение роли пользователя.
     * @param id идентификатор учётной записи
     * @param role новая роль
     * @param user текущий администратор
     * @param redirect одноразовое уведомление
     * @return перенаправление к списку пользователей
     */
    @PostMapping("/admin/users/{id}/role")
    String updateRole(@PathVariable long id, @RequestParam Role role, Principal user, RedirectAttributes redirect) {
        try {
            accounts.changeRole(user.getName(), id, role);
            redirect.addFlashAttribute("notice", "Роль пользователя обновлена");
        } catch (BusinessException exception) {
            redirect.addFlashAttribute("problem", exception.getMessage());
        }
        return "redirect:/admin/users";
    }

    /**
     * Передаёт в шаблон настроенные сведения об авторе.
     * @param contact выбранный автором контакт
     * @param finished фактическая дата завершения
     * @param experience описание опыта автора
     * @param model данные страницы
     * @return шаблон сведений об авторе
     */
    @GetMapping("/about")
    String about(@Value("${app.author.contact}") String contact, @Value("${app.author.finished}") String finished,
            @Value("${app.author.experience}") String experience,
            Model model) {
        model.addAttribute("contact", contact);
        model.addAttribute("finished", finished);
        model.addAttribute("experience", experience);
        return "about";
    }
}

