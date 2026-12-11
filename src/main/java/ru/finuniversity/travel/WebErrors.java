package ru.finuniversity.travel;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

/** Преобразует ошибки пользовательского ввода в понятные страницы. */
@ControllerAdvice
class WebErrors {
    /** Создаёт обработчик ошибок веб-интерфейса. */
    WebErrors() {}

    /**
     * Показывает объяснение нарушения прикладного правила.
     * @param exception причина отклонения операции
     * @return страница ошибки с кодом 400
     */
    @ExceptionHandler(BusinessException.class)
    ModelAndView business(BusinessException exception) {
        return new ModelAndView("error", java.util.Map.of("message", exception.getMessage()),
                HttpStatus.BAD_REQUEST);
    }

    /**
     * Показывает сообщение о неверном формате параметра.
     * @return страница ошибки с кодом 400
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ModelAndView invalidParameter() {
        return new ModelAndView("error", java.util.Map.of("message",
                "Некорректный параметр запроса. Вернитесь в предыдущий раздел и проверьте значения."),
                HttpStatus.BAD_REQUEST);
    }
}

