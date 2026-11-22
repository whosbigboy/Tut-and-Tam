package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.dto.AuthDtos;
import com.whosbigboy.tutandtam.dto.TouristDtos;
import com.whosbigboy.tutandtam.entity.EventEntity;
import com.whosbigboy.tutandtam.entity.GroupEntity;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.entity.Tourist;
import com.whosbigboy.tutandtam.entity.TouristsGroup;
import com.whosbigboy.tutandtam.exception.NotFoundException;
import com.whosbigboy.tutandtam.repository.EventRepository;
import com.whosbigboy.tutandtam.repository.GroupRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import com.whosbigboy.tutandtam.repository.TouristRepository;
import com.whosbigboy.tutandtam.repository.TouristsGroupRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Общая логика «моя группа / мой тур» для туриста и гида,
 * чтобы бот, веб-клиент и отчёты видели одинаковые данные.
 */
@Component
public class GroupSupport {

    private final GroupRepository groupRepository;
    private final TouristRepository touristRepository;
    private final TouristsGroupRepository touristsGroupRepository;
    private final TourRepository tourRepository;
    private final TourJournalRepository journalRepository;
    private final EventRepository eventRepository;

    public GroupSupport(GroupRepository groupRepository,
                        TouristRepository touristRepository,
                        TouristsGroupRepository touristsGroupRepository,
                        TourRepository tourRepository,
                        TourJournalRepository journalRepository,
                        EventRepository eventRepository) {
        this.groupRepository = groupRepository;
        this.touristRepository = touristRepository;
        this.touristsGroupRepository = touristsGroupRepository;
        this.tourRepository = tourRepository;
        this.journalRepository = journalRepository;
        this.eventRepository = eventRepository;
    }

    public GroupEntity activeGroupForTourist(String touristId) {
        List<GroupEntity> groups = touristsGroupRepository.findByTouristId(touristId).stream()
                .map(TouristsGroup::getGroupId)
                .map(groupRepository::findById)
                .flatMap(java.util.Optional::stream)
                .toList();
        return groups.stream()
                .filter(group -> group.getTourId() != null && isActiveTour(group.getTourId()))
                .findFirst()
                .orElseGet(() -> groups.stream().findFirst()
                        .orElseThrow(() -> new NotFoundException("Группа для туриста не найдена")));
    }

    public GroupEntity activeGroupForGuide(String guideId) {
        List<GroupEntity> groups = groupRepository.findByGuideIdOrderByCreationDatetimeDesc(guideId);
        return groups.stream()
                .filter(group -> group.getTourId() != null && isActiveTour(group.getTourId()))
                .findFirst()
                .orElseGet(() -> groups.stream().findFirst()
                        .orElseThrow(() -> new NotFoundException("Группа гида не найдена")));
    }

    public boolean isActiveTour(String tourId) {
        return tourRepository.findById(tourId).map(tour -> Boolean.TRUE.equals(tour.getActive())).orElse(false);
    }

    public List<TouristsGroup> memberships(GroupEntity group) {
        return touristsGroupRepository.findByGroupId(group.getId());
    }

    public List<Tourist> touristsOf(GroupEntity group) {
        return memberships(group).stream()
                .map(TouristsGroup::getTouristId)
                .map(touristRepository::findById)
                .flatMap(java.util.Optional::stream)
                .toList();
    }

    public List<String> chatIdsOf(GroupEntity group) {
        return touristsOf(group).stream()
                .map(Tourist::getSocialId)
                .filter(Objects::nonNull)
                .filter(id -> !id.isBlank())
                .distinct()
                .toList();
    }

    public List<String> emailsOf(GroupEntity group) {
        return touristsOf(group).stream()
                .map(Tourist::getEmail)
                .filter(Objects::nonNull)
                .filter(email -> !email.isBlank())
                .distinct()
                .toList();
    }

    public List<String> emailsOfTour(String tourId) {
        return groupRepository.findByTourId(tourId).stream()
                .flatMap(group -> emailsOf(group).stream())
                .distinct()
                .toList();
    }

    public List<String> chatIdsOfTour(String tourId) {
        return groupRepository.findByTourId(tourId).stream()
                .flatMap(group -> chatIdsOf(group).stream())
                .distinct()
                .toList();
    }

    public TouristDtos.GroupInfoResponse groupInfo(GroupEntity group) {
        List<AuthDtos.TouristIdentity> members = touristsOf(group).stream()
                .map(tourist -> new AuthDtos.TouristIdentity(tourist.getId(), tourist.getFio()))
                .toList();
        Tour tour = group.getTourId() == null ? null : tourRepository.findById(group.getTourId()).orElse(null);
        return new TouristDtos.GroupInfoResponse(group.getId(), group.getName(), members.size(),
                tour != null ? tour.getId() : null, tour != null ? tour.getName() : null, members);
    }

    public TouristDtos.TourInfoResponse tourInfo(GroupEntity group) {
        if (group.getTourId() == null) {
            throw new NotFoundException("К группе не привязан тур");
        }
        Tour tour = tourRepository.findById(group.getTourId())
                .orElseThrow(() -> new NotFoundException("Тур не найден"));
        Instant now = Instant.now();
        List<TouristDtos.TourEventStatus> events = journalRepository
                .findByTourIdOrderByStartDateAsc(tour.getId()).stream()
                .map(journal -> toEventStatus(journal, now))
                .toList();
        TouristDtos.TourEventStatus next = events.stream()
                .filter(event -> event.eventDate() != null && event.eventDate().isAfter(now))
                .min(Comparator.comparing(TouristDtos.TourEventStatus::eventDate))
                .orElse(null);
        long done = events.stream().filter(event -> "blue".equals(event.colorStatus())).count();
        int progress = events.isEmpty() ? 0 : (int) Math.round(done * 100.0 / events.size());
        return new TouristDtos.TourInfoResponse(tour.getId(), tour.getName(), tour.getDescription(),
                tour.getDirection(), tour.getActive(), tour.getStartDate(), tour.getFinishDate(),
                next, progress, events);
    }

    public TouristDtos.TourEventStatus toEventStatus(TourJournal journal, Instant now) {
        EventEntity event = eventRepository.findById(journal.getEventId()).orElse(null);
        JournalStatus status = JournalStatus.resolve(journal, now);
        return new TouristDtos.TourEventStatus(
                event != null ? event.getName() : "Мероприятие",
                event != null ? event.getDatetime() : journal.getStartDate(),
                status.code(), status.label(), status.color());
    }
}
