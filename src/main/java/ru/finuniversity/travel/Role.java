package ru.finuniversity.travel;

/** Доступные уровни доступа. */
public enum Role {
    /** Просмотр каталога и управление собственными заявками. */
    CLIENT("Клиент"),
    /** Ведение каталога и обработка заявок. */
    MANAGER("Менеджер"),
    /** Управление каталогом, заявками и ролями пользователей. */
    ADMIN("Администратор");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    /**
     * Возвращает название для таблиц и форм.
     * @return отображаемое название роли
     */
    public String getLabel() {
        return label;
    }
}

