package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.entity.EventEntity;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.repository.EventRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReminderSchedulerTest {

    @Mock
    private TourJournalRepository journalRepository;
    @Mock
    private TourRepository tourRepository;
    @Mock
    private EventRepository eventRepository;
    @Mock
    private GroupSupport groupSupport;
    @Mock
    private NotificationGateway gateway;

    @InjectMocks
    private ReminderScheduler scheduler;

    private Tour tour() {
        Tour tour = new Tour();
        tour.setId("tour-1");
        tour.setName("Алтай");
        tour.setFinishDate(Instant.now().minus(1, ChronoUnit.DAYS));
        return tour;
    }

    @Test
    void reminderGoesToChatsAndEmailsOfTheGroup() {
        Instant start = Instant.now().plus(10, ChronoUnit.MINUTES);
        TourJournal journal = new TourJournal();
        journal.setId("journal-1");
        journal.setTourId("tour-1");
        journal.setEventId("event-1");
        journal.setStartDate(start);
        journal.setStatus(0);
        journal.setReminderSent(false);

        EventEntity event = new EventEntity();
        event.setId("event-1");
        event.setName("Треккинг");
        event.setDatetime(start);

        when(journalRepository.findByStartDateBetween(any(), any())).thenReturn(List.of(journal));
        when(eventRepository.findById("event-1")).thenReturn(Optional.of(event));
        when(tourRepository.findById("tour-1")).thenReturn(Optional.of(tour()));
        when(groupSupport.chatIdsOfTour("tour-1")).thenReturn(List.of("111", "222"));
        when(groupSupport.emailsOfTour("tour-1")).thenReturn(List.of("maria@example.com", "alex@example.com"));

        scheduler.sendUpcomingReminders();

        ArgumentCaptor<NotificationGateway.Notification> captor =
                ArgumentCaptor.forClass(NotificationGateway.Notification.class);
        verify(gateway).send(captor.capture());
        NotificationGateway.Notification notification = captor.getValue();

        assertThat(notification.kind()).isEqualTo("REMINDER");
        assertThat(notification.chatIds()).containsExactly("111", "222");
        assertThat(notification.emails()).containsExactly("maria@example.com", "alex@example.com");
        assertThat(notification.subject()).contains("Алтай");
        assertThat(notification.text()).contains("Треккинг");
        assertThat(journal.getReminderSent()).isTrue();
        verify(journalRepository).save(journal);
    }

    @Test
    void alreadySentReminderIsNotRepeated() {
        TourJournal journal = new TourJournal();
        journal.setId("journal-1");
        journal.setStartDate(Instant.now().plus(5, ChronoUnit.MINUTES));
        journal.setReminderSent(true);

        when(journalRepository.findByStartDateBetween(any(), any())).thenReturn(List.of(journal));

        scheduler.sendUpcomingReminders();

        verify(gateway, never()).send(any());
    }

    @Test
    void feedbackRequestIsSentOnceAndMarked() {
        Tour tour = tour();
        when(tourRepository.findByFinishDateBeforeAndFeedbackRequestedAtIsNull(any())).thenReturn(List.of(tour));
        when(groupSupport.chatIdsOfTour("tour-1")).thenReturn(List.of("777"));

        scheduler.sendFeedbackRequests();

        ArgumentCaptor<NotificationGateway.Notification> captor =
                ArgumentCaptor.forClass(NotificationGateway.Notification.class);
        verify(gateway).send(captor.capture());
        assertThat(captor.getValue().kind()).isEqualTo("FEEDBACK_REQUEST");
        assertThat(captor.getValue().chatIds()).containsExactly("777");
        assertThat(captor.getValue().text()).contains("Обратная связь");
        assertThat(tour.getFeedbackRequestedAt()).isNotNull();
        verify(tourRepository).save(tour);
    }

    @Test
    void feedbackRequestIsSkippedWhenNothingDue() {
        when(tourRepository.findByFinishDateBeforeAndFeedbackRequestedAtIsNull(any())).thenReturn(List.of());

        scheduler.sendFeedbackRequests();

        verify(gateway, never()).send(any());
    }
}
