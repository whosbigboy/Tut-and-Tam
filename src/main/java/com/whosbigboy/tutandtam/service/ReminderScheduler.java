package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.entity.EventEntity;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.repository.EventRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Планировщик напоминаний: за 30 минут до мероприятия всем туристам групп тура
 * уходит уведомление через бота. Флаг reminderSent защищает от повторной отправки.
 */
@Component
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ru"));

    private final TourJournalRepository journalRepository;
    private final TourRepository tourRepository;
    private final EventRepository eventRepository;
    private final GroupSupport groupSupport;
    private final NotificationGateway gateway;

    public ReminderScheduler(TourJournalRepository journalRepository,
                             TourRepository tourRepository,
                             EventRepository eventRepository,
                             GroupSupport groupSupport,
                             NotificationGateway gateway) {
        this.journalRepository = journalRepository;
        this.tourRepository = tourRepository;
        this.eventRepository = eventRepository;
        this.groupSupport = groupSupport;
        this.gateway = gateway;
    }

    @Scheduled(fixedDelayString = "${app.reminders.interval-ms:60000}", initialDelayString = "30000")
    @Transactional
    public void sendUpcomingReminders() {
        Instant now = Instant.now();
        Instant until = now.plus(Duration.ofMinutes(30));
        List<TourJournal> due = journalRepository.findByStartDateBetween(now, until).stream()
                .filter(item -> !Boolean.TRUE.equals(item.getReminderSent()))
                .toList();
        for (TourJournal item : due) {
            EventEntity event = eventRepository.findById(item.getEventId()).orElse(null);
            Tour tour = tourRepository.findById(item.getTourId()).orElse(null);
            if (event == null || tour == null) {
                item.setReminderSent(true);
                journalRepository.save(item);
                continue;
            }
            List<String> chatIds = groupSupport.chatIdsOfTour(tour.getId());
            List<String> emails = groupSupport.emailsOfTour(tour.getId());
            String text = "Напоминание: через 30 минут начнётся мероприятие «" + event.getName() + "» ("
                    + event.getDatetime().atZone(ZoneId.systemDefault()).format(TIME) + "). Тур: " + tour.getName();
            gateway.send(new NotificationGateway.Notification("REMINDER", text, chatIds, emails,
                    "Напоминание о мероприятии тура «" + tour.getName() + "»"));
            item.setReminderSent(true);
            journalRepository.save(item);
            log.info("Reminder for journal {} sent to {} chats and {} emails", item.getId(), chatIds.size(),
                    emails.size());
        }
    }

    /**
     * Приглашение оставить отзыв после окончания тура (ТЗ: сервер сам проверяет даты окончания).
     * Флаг feedbackRequestedAt защищает от повторной рассылки.
     */
    @Scheduled(fixedDelayString = "${app.feedback.interval-ms:600000}",
            initialDelayString = "${app.feedback.initial-delay-ms:45000}")
    @Transactional
    public void sendFeedbackRequests() {
        Instant now = Instant.now();
        List<Tour> due = tourRepository.findByFinishDateBeforeAndFeedbackRequestedAtIsNull(now);
        for (Tour tour : due) {
            List<String> chatIds = groupSupport.chatIdsOfTour(tour.getId());
            String text = "Тур «" + tour.getName() + "» завершён. Расскажите, как всё прошло: "
                    + "меню → «Обратная связь». Оценка от 1 до 5 и пара слов — это поможет нам стать лучше.";
            gateway.send(new NotificationGateway.Notification("FEEDBACK_REQUEST", text, chatIds, List.of(),
                    "Отзыв о туре «" + tour.getName() + "»"));
            tour.setFeedbackRequestedAt(now);
            tourRepository.save(tour);
            log.info("Feedback request for tour {} sent to {} chats", tour.getId(), chatIds.size());
        }
    }
}
