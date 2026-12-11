package ru.finuniversity.travel;

/** Понятная пользователю ошибка, вызванная бизнес-правилом. */
final class BusinessException extends RuntimeException {
    /**
     * Сохраняет объяснение для пользователя.
     * @param message причина отклонения операции
     */
    BusinessException(String message) {
        super(message);
    }
}

