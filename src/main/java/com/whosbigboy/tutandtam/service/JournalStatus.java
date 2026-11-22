package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.entity.TourJournal;

import java.time.Instant;

/**
 * Единый словарь статусов мероприятия. Коды хранятся в БД (int),
 * клиенту всегда отдаются стабильные label + color.
 */
public enum JournalStatus {
    PLANNED(0, "В плане", "green"),
    DONE(1, "Пройдено", "blue"),
    MISSED(2, "Просрочено", "red"),
    CANCELLED(3, "Отменено", "gray");

    private final int code;
    private final String label;
    private final String color;

    JournalStatus(int code, String label, String color) {
        this.code = code;
        this.label = label;
        this.color = color;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public String color() {
        return color;
    }

    public static JournalStatus fromCode(Integer code) {
        if (code == null) {
            return PLANNED;
        }
        for (JournalStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        return PLANNED;
    }

    /**
     * Эффективный статус: явно выставленный статус приоритетнее расчётного,
     * запланированное мероприятие с прошедшей датой автоматически считается просроченным.
     */
    public static JournalStatus resolve(TourJournal journal, Instant now) {
        JournalStatus stored = fromCode(journal.getStatus());
        if (stored == PLANNED && journal.getStartDate() != null && journal.getStartDate().isBefore(now)) {
            return MISSED;
        }
        return stored;
    }

    public static String eventTypeLabel(Integer type) {
        if (type == null) {
            return "Другое";
        }
        return switch (type) {
            case 0 -> "Трансфер";
            case 1 -> "Экскурсия";
            case 2 -> "Питание";
            case 3 -> "Проживание";
            case 4 -> "Активность";
            default -> "Другое";
        };
    }
}
