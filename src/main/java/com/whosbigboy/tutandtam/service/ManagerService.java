package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.dto.ManagerDtos;
import com.whosbigboy.tutandtam.entity.EventEntity;
import com.whosbigboy.tutandtam.entity.GroupEntity;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.exception.NotFoundException;
import com.whosbigboy.tutandtam.repository.EventRepository;
import com.whosbigboy.tutandtam.repository.GroupRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import com.whosbigboy.tutandtam.repository.TouristsGroupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ManagerService {

    private final GroupRepository groupRepository;
    private final TourRepository tourRepository;
    private final TouristsGroupRepository touristsGroupRepository;
    private final TourJournalRepository tourJournalRepository;
    private final EventRepository eventRepository;

    public ManagerService(GroupRepository groupRepository,
                          TourRepository tourRepository,
                          TouristsGroupRepository touristsGroupRepository,
                          TourJournalRepository tourJournalRepository,
                          EventRepository eventRepository) {
        this.groupRepository = groupRepository;
        this.tourRepository = tourRepository;
        this.touristsGroupRepository = touristsGroupRepository;
        this.tourJournalRepository = tourJournalRepository;
        this.eventRepository = eventRepository;
    }

    public List<ManagerDtos.CurrentGroupResponse> currentGroups() {
        List<ManagerDtos.CurrentGroupResponse> result = groupRepository.findAll().stream()
                .filter(group -> group.getTourId() != null)
                .filter(group -> tourRepository.findById(group.getTourId())
                        .map(tour -> Boolean.TRUE.equals(tour.getActive()))
                        .orElse(false))
                .map(group -> {
                    Tour tour = tourRepository.findById(group.getTourId()).orElse(null);
                    int participants = touristsGroupRepository.findByGroupId(group.getId()).size();
                    return new ManagerDtos.CurrentGroupResponse(group.getId(), group.getName(),
                            tour != null ? tour.getId() : null, tour != null ? tour.getName() : null, participants);
                })
                .collect(Collectors.toList());
        return result;
    }

    public ManagerDtos.TimelineResponse timeline(String tourId) {
        Tour tour = tourRepository.findById(tourId).orElseThrow(() -> new NotFoundException("Тур не найден"));
        Instant now = Instant.now();
        List<ManagerDtos.TimelinePoint> points = tourJournalRepository.findByTourIdOrderByStartDateAsc(tourId)
                .stream()
                .map(journal -> toPoint(journal, now))
                .toList();
        return new ManagerDtos.TimelineResponse(tour.getId(), tour.getName(), tour.getStartDate(),
                tour.getFinishDate(), points);
    }

    private ManagerDtos.TimelinePoint toPoint(TourJournal journal, Instant now) {
        EventEntity event = eventRepository.findById(journal.getEventId()).orElse(null);
        JournalStatus status = JournalStatus.resolve(journal, now);
        return new ManagerDtos.TimelinePoint(journal.getId(),
                event != null ? event.getId() : journal.getEventId(),
                event != null ? event.getName() : "Мероприятие",
                event != null ? event.getDatetime() : journal.getStartDate(),
                status.label(), status.color());
    }

    GroupEntity findGroup(String id) {
        return groupRepository.findById(id).orElseThrow(() -> new NotFoundException("Группа не найдена"));
    }
}
