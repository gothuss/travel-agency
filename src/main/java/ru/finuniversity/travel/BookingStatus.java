package ru.finuniversity.travel;

/** Этапы обработки заявки на тур. */
public enum BookingStatus {
    /** Ожидает решения менеджера. */
    PENDING("На рассмотрении"),
    /** Менеджер подтвердил бронирование. */
    CONFIRMED("Подтверждена"),
    /** Менеджер отклонил запрос. */
    REJECTED("Отклонена"),
    /** Клиент отозвал заявку. */
    CANCELLED("Отменена");

    private final String label;

    BookingStatus(String label) {
        this.label = label;
    }

    /**
     * Возвращает название этапа для интерфейса.
     * @return статус на русском языке
     */
    public String getLabel() {
        return label;
    }
}

