package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.dto.ManagerDtos;
import com.whosbigboy.tutandtam.entity.EventEntity;
import com.whosbigboy.tutandtam.entity.GroupEntity;
import com.whosbigboy.tutandtam.entity.Guide;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.entity.Tourist;
import com.whosbigboy.tutandtam.entity.TouristsGroup;
import com.whosbigboy.tutandtam.exception.BadRequestException;
import com.whosbigboy.tutandtam.exception.ConflictException;
import com.whosbigboy.tutandtam.exception.NotFoundException;
import com.whosbigboy.tutandtam.repository.EventRepository;
import com.whosbigboy.tutandtam.repository.GroupRepository;
import com.whosbigboy.tutandtam.repository.GuideRepository;
import com.whosbigboy.tutandtam.repository.ManagerRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import com.whosbigboy.tutandtam.repository.TouristRepository;
import com.whosbigboy.tutandtam.repository.TouristsGroupRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * CRUD менеджера: туристы, туры, группы, участники, мероприятия, журнал.
 * Все списки поддерживают поиск (q), фильтры и сортировку с белым списком полей.
 */
@Service
@Transactional
public class ManagerCrudService {

    private static final int MAX_PAGE_SIZE = 100;

    private static final Map<String, String> TOURIST_SORT = Map.of("fio", "fio", "email", "email",
            "createdAt", "createdAt", "id", "id");
    private static final Map<String, String> TOUR_SORT = Map.of("name", "name", "startDate", "startDate",
            "price", "price", "active", "active", "id", "id");
    private static final Map<String, String> GROUP_SORT = Map.of("name", "name",
            "creationDatetime", "creationDatetime", "id", "id");
    private static final Map<String, String> EVENT_SORT = Map.of("name", "name", "datetime", "datetime",
            "id", "id");
    private static final Map<String, String> JOURNAL_SORT = Map.of("startDate", "startDate",
            "status", "status", "id", "id");

    private final TouristRepository touristRepository;
    private final TourRepository tourRepository;
    private final GroupRepository groupRepository;
    private final EventRepository eventRepository;
    private final TourJournalRepository journalRepository;
    private final TouristsGroupRepository memberRepository;
    private final ManagerRepository managerRepository;
    private final GuideRepository guideRepository;
    private final GroupSupport groupSupport;
    private final NotificationGateway gateway;

    public ManagerCrudService(TouristRepository touristRepository, TourRepository tourRepository,
                              GroupRepository groupRepository, EventRepository eventRepository,
                              TourJournalRepository journalRepository, TouristsGroupRepository memberRepository,
                              ManagerRepository managerRepository, GuideRepository guideRepository,
                              GroupSupport groupSupport, NotificationGateway gateway) {
        this.touristRepository = touristRepository;
        this.tourRepository = tourRepository;
        this.groupRepository = groupRepository;
        this.eventRepository = eventRepository;
        this.journalRepository = journalRepository;
        this.memberRepository = memberRepository;
        this.managerRepository = managerRepository;
        this.guideRepository = guideRepository;
        this.groupSupport = groupSupport;
        this.gateway = gateway;
    }

    // ---------------- Туристы ----------------

    public ManagerDtos.PageResponse<ManagerDtos.TouristResponse> tourists(String q, int page, int size, String sort) {
        return page(touristRepository.search(safe(q), pageRequest(page, size, sort, TOURIST_SORT)),
                this::toTourist, sort);
    }

    public ManagerDtos.TouristResponse tourist(String id) {
        return toTourist(findTourist(id));
    }

    public ManagerDtos.TouristResponse createTourist(ManagerDtos.TouristRequest request) {
        Tourist tourist = new Tourist();
        tourist.setId(UUID.randomUUID().toString());
        apply(request, tourist);
        if (request.createdAt() == null) {
            tourist.setCreatedAt(Instant.now());
        }
        return toTourist(touristRepository.save(tourist));
    }

    public ManagerDtos.TouristResponse updateTourist(String id, ManagerDtos.TouristRequest request) {
        Tourist tourist = findTourist(id);
        apply(request, tourist);
        return toTourist(touristRepository.save(tourist));
    }

    public void deleteTourist(String id) {
        Tourist tourist = findTourist(id);
        if (memberRepository.existsByTouristId(id)) {
            throw new ConflictException("Нельзя удалить туриста, пока он состоит в группе");
        }
        touristRepository.delete(tourist);
    }

    // ---------------- Туры ----------------

    public ManagerDtos.PageResponse<ManagerDtos.TourResponse> tours(String q, Boolean active, int page, int size,
                                                                    String sort) {
        return page(tourRepository.search(safe(q), active, pageRequest(page, size, sort, TOUR_SORT)),
                this::toTour, sort);
    }

    public ManagerDtos.TourResponse tour(String id) {
        return toTour(findTour(id));
    }

    public ManagerDtos.TourResponse createTour(ManagerDtos.TourRequest request) {
        Tour tour = new Tour();
        tour.setId(UUID.randomUUID().toString());
        apply(request, tour);
        return toTour(tourRepository.save(tour));
    }

    public ManagerDtos.TourResponse updateTour(String id, ManagerDtos.TourRequest request) {
        Tour tour = findTour(id);
        String before = tourSignature(tour);
        apply(request, tour);
        Tour saved = tourRepository.save(tour);
        if (!before.equals(tourSignature(saved))) {
            notifyTourChanged(saved);
        }
        return toTour(saved);
    }

    public void deleteTour(String id) {
        Tour tour = findTour(id);
        if (!groupRepository.findByTourId(id).isEmpty()) {
            throw new ConflictException("Нельзя удалить тур, пока существуют связанные группы");
        }
        if (!journalRepository.findByTourIdOrderByStartDateAsc(id).isEmpty()) {
            throw new ConflictException("Нельзя удалить тур, пока существуют записи журнала");
        }
        tourRepository.delete(tour);
    }

    // ---------------- Группы ----------------

    public ManagerDtos.PageResponse<ManagerDtos.GroupResponse> groups(String q, String tourId, int page, int size,
                                                                      String sort) {
        return page(groupRepository.search(safe(q), safe(tourId), pageRequest(page, size, sort, GROUP_SORT)),
                this::toGroup, sort);
    }

    public ManagerDtos.GroupResponse group(String id) {
        return toGroup(findGroup(id));
    }

    public ManagerDtos.GroupResponse createGroup(ManagerDtos.GroupRequest request) {
        validateGroupLinks(request);
        GroupEntity group = new GroupEntity();
        group.setId(UUID.randomUUID().toString());
        apply(request, group);
        if (request.creationDatetime() == null) {
            group.setCreationDatetime(Instant.now());
        }
        return toGroup(groupRepository.save(group));
    }

    public ManagerDtos.GroupResponse updateGroup(String id, ManagerDtos.GroupRequest request) {
        validateGroupLinks(request);
        GroupEntity group = findGroup(id);
        apply(request, group);
        return toGroup(groupRepository.save(group));
    }

    public void deleteGroup(String id) {
        GroupEntity group = findGroup(id);
        if (memberRepository.existsByGroupId(id)) {
            throw new ConflictException("Нельзя удалить группу, пока в ней есть туристы");
        }
        groupRepository.delete(group);
    }

    public List<ManagerDtos.GuideOption> guides() {
        return guideRepository.findAll(Sort.by("fio")).stream()
                .map(guide -> new ManagerDtos.GuideOption(guide.getId(), guide.getFio(), guide.getEmail(),
                        guide.getSocialId()))
                .toList();
    }

    // ---------------- Мероприятия ----------------

    public ManagerDtos.PageResponse<ManagerDtos.EventResponse> events(String q, Instant from, Instant to,
                                                                      int page, int size, String sort) {
        return page(eventRepository.search(safe(q), from, to, pageRequest(page, size, sort, EVENT_SORT)),
                this::toEvent, sort);
    }

    public ManagerDtos.EventResponse event(String id) {
        return toEvent(findEvent(id));
    }

    public ManagerDtos.EventResponse createEvent(ManagerDtos.EventRequest request) {
        EventEntity event = new EventEntity();
        event.setId(UUID.randomUUID().toString());
        apply(request, event);
        return toEvent(eventRepository.save(event));
    }

    public ManagerDtos.EventResponse updateEvent(String id, ManagerDtos.EventRequest request) {
        EventEntity event = findEvent(id);
        apply(request, event);
        return toEvent(eventRepository.save(event));
    }

    public void deleteEvent(String id) {
        EventEntity event = findEvent(id);
        if (journalRepository.existsByEventId(id)) {
            throw new ConflictException("Нельзя удалить мероприятие, пока оно есть в журнале тура");
        }
        eventRepository.delete(event);
    }

    // ---------------- Журнал ----------------

    public ManagerDtos.PageResponse<ManagerDtos.JournalResponse> journals(String tourId, Integer status, int page,
                                                                          int size, String sort) {
        return page(journalRepository.search(safe(tourId), status, pageRequest(page, size, sort, JOURNAL_SORT)),
                this::toJournal, sort);
    }

    public ManagerDtos.JournalResponse createJournal(ManagerDtos.JournalRequest request) {
        validateJournal(request, null);
        TourJournal journal = new TourJournal();
        journal.setId(UUID.randomUUID().toString());
        apply(request, journal);
        return toJournal(journalRepository.save(journal));
    }

    public ManagerDtos.JournalResponse updateJournal(String id, ManagerDtos.JournalRequest request) {
        TourJournal journal = journalRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Запись журнала не найдена"));
        validateJournal(request, id);
        apply(request, journal);
        journal.setReminderSent(false);
        return toJournal(journalRepository.save(journal));
    }

    public void deleteJournal(String id) {
        TourJournal journal = journalRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Запись журнала не найдена"));
        journalRepository.delete(journal);
    }

    // ---------------- Участники группы ----------------

    public ManagerDtos.GroupMemberResponse addMember(String groupId, ManagerDtos.GroupMemberRequest request) {
        findGroup(groupId);
        findTourist(request.touristId());
        if (memberRepository.existsByGroupIdAndTouristId(groupId, request.touristId())) {
            throw new ConflictException("Турист уже состоит в этой группе");
        }
        TouristsGroup member = new TouristsGroup();
        member.setId(UUID.randomUUID().toString());
        member.setGroupId(groupId);
        member.setTouristId(request.touristId());
        member.setNumberOfParticipants(request.numberOfParticipants());
        return toMember(memberRepository.save(member));
    }

    public ManagerDtos.PageResponse<ManagerDtos.GroupMemberResponse> members(String groupId, int page, int size) {
        findGroup(groupId);
        Page<TouristsGroup> result = memberRepository.findByGroupId(groupId,
                PageRequest.of(page, size, Sort.by("id").ascending()));
        return page(result, this::toMember, "id,asc");
    }

    public ManagerDtos.GroupMemberResponse updateMember(String groupId, String memberId,
                                                         ManagerDtos.GroupMemberRequest request) {
        findGroup(groupId);
        findTourist(request.touristId());
        TouristsGroup member = memberRepository.findById(memberId)
                .orElseThrow(() -> new NotFoundException("Участник группы не найден"));
        if (!groupId.equals(member.getGroupId())) {
            throw new BadRequestException("Участник не относится к указанной группе");
        }
        member.setTouristId(request.touristId());
        member.setNumberOfParticipants(request.numberOfParticipants());
        return toMember(memberRepository.save(member));
    }

    public void deleteMember(String groupId, String memberId) {
        TouristsGroup member = memberRepository.findById(memberId)
                .orElseThrow(() -> new NotFoundException("Участник группы не найден"));
        if (!groupId.equals(member.getGroupId())) {
            throw new BadRequestException("Участник не относится к указанной группе");
        }
        memberRepository.delete(member);
    }

    // ---------------- Внутреннее ----------------

    private void validateGroupLinks(ManagerDtos.GroupRequest request) {
        if (request.tourId() != null) {
            findTour(request.tourId());
        }
        if (request.managerId() != null) {
            managerRepository.findById(request.managerId())
                    .orElseThrow(() -> new NotFoundException("Менеджер не найден"));
        }
        if (request.guideId() != null) {
            guideRepository.findById(request.guideId())
                    .orElseThrow(() -> new NotFoundException("Гид не найден"));
        }
    }

    private void validateJournal(ManagerDtos.JournalRequest request, String journalId) {
        findTour(request.tourId());
        findEvent(request.eventId());
        if (request.finishDate() != null && request.finishDate().isBefore(request.startDate())) {
            throw new BadRequestException("Дата окончания не может быть раньше даты начала");
        }
        if (journalRepository.existsByTourIdAndEventId(request.tourId(), request.eventId())) {
            boolean own = journalId != null && journalRepository.findById(journalId)
                    .map(item -> request.eventId().equals(item.getEventId())
                            && request.tourId().equals(item.getTourId()))
                    .orElse(false);
            if (!own) {
                throw new ConflictException("Это мероприятие уже добавлено в журнал этого тура");
            }
        }
    }

    private void notifyTourChanged(Tour tour) {
        List<String> chatIds = groupSupport.chatIdsOfTour(tour.getId());
        String text = "Изменения в программе тура «" + tour.getName() + "».\n"
                + "Даты: " + (tour.getStartDate() == null ? "—" : tour.getStartDate())
                + " — " + (tour.getFinishDate() == null ? "—" : tour.getFinishDate()) + ".\n"
                + "Проверьте расписание мероприятий в боте.";
        gateway.send(new NotificationGateway.Notification("TOUR_CHANGED", text, chatIds, List.of(), null));
    }

    private String tourSignature(Tour tour) {
        return Objects.toString(tour.getName(), "") + "|" + Objects.toString(tour.getDescription(), "") + "|"
                + Objects.toString(tour.getStartDate(), "") + "|" + Objects.toString(tour.getFinishDate(), "")
                + "|" + Objects.toString(tour.getDirection(), "") + "|" + Objects.toString(tour.getPrice(), "")
                + "|" + Objects.toString(tour.getActive(), "");
    }

    private Tourist findTourist(String id) {
        return touristRepository.findById(id).orElseThrow(() -> new NotFoundException("Турист не найден"));
    }

    private Tour findTour(String id) {
        return tourRepository.findById(id).orElseThrow(() -> new NotFoundException("Тур не найден"));
    }

    private GroupEntity findGroup(String id) {
        return groupRepository.findById(id).orElseThrow(() -> new NotFoundException("Группа не найдена"));
    }

    private EventEntity findEvent(String id) {
        return eventRepository.findById(id).orElseThrow(() -> new NotFoundException("Мероприятие не найдено"));
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private <E, D> ManagerDtos.PageResponse<D> page(Page<E> result, Function<E, D> mapper, String sort) {
        return new ManagerDtos.PageResponse<>(result.getContent().stream().map(mapper).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages(),
                sort == null || sort.isBlank() ? "id,asc" : sort);
    }

    private PageRequest pageRequest(int page, int size, String sort, Map<String, String> allowed) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Параметры page и size некорректны: page >= 0, 1 <= size <= 100");
        }
        String[] parts = (sort == null || sort.isBlank() ? "id,asc" : sort).split(",");
        String field = allowed.getOrDefault(parts[0].trim(), "id");
        Sort.Direction direction = parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim())
                ? Sort.Direction.DESC : Sort.Direction.ASC;
        return PageRequest.of(page, size, Sort.by(direction, field));
    }

    private void apply(ManagerDtos.TouristRequest request, Tourist value) {
        value.setFio(request.fio());
        value.setBirthdate(request.birthdate());
        value.setPhoneNumber(request.phoneNumber());
        value.setEmail(request.email() == null ? null : request.email().trim().toLowerCase());
        value.setCreatedAt(request.createdAt());
        value.setSocialId(request.socialId());
        value.setMedicalType(request.medicalType());
    }

    private void apply(ManagerDtos.TourRequest request, Tour value) {
        value.setName(request.name());
        value.setDescription(request.description());
        value.setActive(request.active());
        value.setDirection(request.direction());
        value.setPrice(request.price());
        value.setStartDate(request.startDate());
        value.setFinishDate(request.finishDate());
        value.setCapacity(request.capacity());
        if (value.getStartDate() != null && value.getFinishDate() != null
                && value.getFinishDate().isBefore(value.getStartDate())) {
            throw new BadRequestException("Дата окончания тура не может быть раньше даты начала");
        }
    }

    private void apply(ManagerDtos.GroupRequest request, GroupEntity value) {
        value.setName(request.name());
        value.setCreationDatetime(request.creationDatetime());
        value.setManagerId(request.managerId());
        value.setGuideId(request.guideId());
        value.setTourId(request.tourId());
    }

    private void apply(ManagerDtos.EventRequest request, EventEntity value) {
        value.setName(request.name());
        value.setDatetime(request.datetime());
        value.setDuration(request.duration());
        value.setType(request.type());
    }

    private void apply(ManagerDtos.JournalRequest request, TourJournal value) {
        value.setTourId(request.tourId());
        value.setEventId(request.eventId());
        value.setStatus(request.status());
        value.setStartDate(request.startDate());
        value.setFinishDate(request.finishDate());
        if (value.getReminderSent() == null) {
            value.setReminderSent(false);
        }
    }

    private ManagerDtos.TouristResponse toTourist(Tourist value) {
        return new ManagerDtos.TouristResponse(value.getId(), value.getFio(), value.getBirthdate(),
                value.getPhoneNumber(), value.getEmail(), value.getCreatedAt(), value.getSocialId(),
                value.getMedicalType());
    }

    private ManagerDtos.TourResponse toTour(Tour value) {
        long groups = groupRepository.findByTourId(value.getId()).size();
        long events = journalRepository.findByTourIdOrderByStartDateAsc(value.getId()).size();
        return new ManagerDtos.TourResponse(value.getId(), value.getName(), value.getDescription(),
                value.getActive(), value.getDirection(), value.getPrice(), value.getStartDate(),
                value.getFinishDate(), value.getCapacity(), groups, events);
    }

    private ManagerDtos.GroupResponse toGroup(GroupEntity value) {
        Tour tour = value.getTourId() == null ? null : tourRepository.findById(value.getTourId()).orElse(null);
        Guide guide = value.getGuideId() == null ? null : guideRepository.findById(value.getGuideId()).orElse(null);
        int participants = memberRepository.findByGroupId(value.getId()).size();
        return new ManagerDtos.GroupResponse(value.getId(), value.getName(), value.getCreationDatetime(),
                value.getManagerId(), value.getGuideId(), guide != null ? guide.getFio() : null,
                value.getTourId(), tour != null ? tour.getName() : null, participants);
    }

    private ManagerDtos.EventResponse toEvent(EventEntity value) {
        return new ManagerDtos.EventResponse(value.getId(), value.getName(), value.getDatetime(),
                value.getDuration(), value.getType(), JournalStatus.eventTypeLabel(value.getType()));
    }

    private ManagerDtos.JournalResponse toJournal(TourJournal value) {
        Tour tour = tourRepository.findById(value.getTourId()).orElse(null);
        EventEntity event = eventRepository.findById(value.getEventId()).orElse(null);
        JournalStatus status = JournalStatus.resolve(value, Instant.now());
        return new ManagerDtos.JournalResponse(value.getId(), value.getTourId(),
                tour != null ? tour.getName() : null, value.getEventId(),
                event != null ? event.getName() : null, event != null ? event.getDatetime() : null,
                status.code(), status.label(), status.color(), value.getStartDate(), value.getFinishDate(),
                value.getReminderSent());
    }

    private ManagerDtos.GroupMemberResponse toMember(TouristsGroup value) {
        Tourist tourist = touristRepository.findById(value.getTouristId()).orElse(null);
        return new ManagerDtos.GroupMemberResponse(value.getId(), value.getTouristId(),
                tourist != null ? tourist.getFio() : null, value.getGroupId(), value.getNumberOfParticipants());
    }
}
