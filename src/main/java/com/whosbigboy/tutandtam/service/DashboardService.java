package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.dto.ManagerDtos;
import com.whosbigboy.tutandtam.entity.EventEntity;
import com.whosbigboy.tutandtam.entity.Feedback;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.repository.EventRepository;
import com.whosbigboy.tutandtam.repository.FeedbackRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final TourRepository tourRepository;
    private final TourJournalRepository journalRepository;
    private final EventRepository eventRepository;
    private final FeedbackRepository feedbackRepository;
    private final ManagerService managerService;
    private final SupportService supportService;
    private final com.whosbigboy.tutandtam.repository.TouristRepository touristRepository;

    public DashboardService(TourRepository tourRepository,
                            TourJournalRepository journalRepository,
                            EventRepository eventRepository,
                            FeedbackRepository feedbackRepository,
                            ManagerService managerService,
                            SupportService supportService,
                            com.whosbigboy.tutandtam.repository.TouristRepository touristRepository) {
        this.tourRepository = tourRepository;
        this.journalRepository = journalRepository;
        this.eventRepository = eventRepository;
        this.feedbackRepository = feedbackRepository;
        this.managerService = managerService;
        this.supportService = supportService;
        this.touristRepository = touristRepository;
    }

    public ManagerDtos.DashboardResponse dashboard() {
        Instant now = Instant.now();
        ZoneId zone = ZoneId.systemDefault();
        Instant dayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant();
        Instant dayEnd = dayStart.plusSeconds(24 * 3600);

        long activeTours = tourRepository.findAll().stream()
                .filter(tour -> Boolean.TRUE.equals(tour.getActive()))
                .count();
        List<ManagerDtos.CurrentGroupResponse> groups = managerService.currentGroups();
        long eventsToday = journalRepository.findByStartDateBetween(dayStart, dayEnd).size();

        List<Feedback> feedback = feedbackRepository.findAll();
        double avgRating = feedback.stream().mapToInt(Feedback::getRating).average().orElse(0.0);

        List<ManagerDtos.UpcomingEvent> upcoming = journalRepository.findAll().stream()
                .filter(item -> item.getStartDate() != null && item.getStartDate().isAfter(now))
                .sorted(Comparator.comparing(TourJournal::getStartDate))
                .limit(5)
                .map(item -> {
                    Tour tour = tourRepository.findById(item.getTourId()).orElse(null);
                    EventEntity event = eventRepository.findById(item.getEventId()).orElse(null);
                    JournalStatus status = JournalStatus.resolve(item, now);
                    return new ManagerDtos.UpcomingEvent(item.getId(), item.getTourId(),
                            tour != null ? tour.getName() : null,
                            event != null ? event.getName() : null,
                            event != null ? event.getDatetime() : item.getStartDate(),
                            status.color());
                })
                .toList();

        List<ManagerDtos.SupportTicketResponse> tickets = supportService.list(null, 0, 5).content();

        return new ManagerDtos.DashboardResponse(activeTours, groups.size(), touristRepository.count(),
                eventsToday, Math.round(avgRating * 100.0) / 100.0, supportService.openCount(),
                upcoming, tickets, groups);
    }
}
