package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.dto.ManagerDtos;
import com.whosbigboy.tutandtam.entity.GroupEntity;
import com.whosbigboy.tutandtam.entity.Manager;
import com.whosbigboy.tutandtam.entity.SupportTicket;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.Tourist;
import com.whosbigboy.tutandtam.exception.NotFoundException;
import com.whosbigboy.tutandtam.repository.GroupRepository;
import com.whosbigboy.tutandtam.repository.ManagerRepository;
import com.whosbigboy.tutandtam.repository.SupportTicketRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import com.whosbigboy.tutandtam.repository.TouristRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class SupportService {

    private static final Logger log = LoggerFactory.getLogger(SupportService.class);

    public static final String NEW = "NEW";
    public static final String RESOLVED = "RESOLVED";

    private final SupportTicketRepository ticketRepository;
    private final TouristRepository touristRepository;
    private final GroupRepository groupRepository;
    private final TourRepository tourRepository;
    private final ManagerRepository managerRepository;
    private final NotificationGateway gateway;

    public SupportService(SupportTicketRepository ticketRepository,
                          TouristRepository touristRepository,
                          GroupRepository groupRepository,
                          TourRepository tourRepository,
                          ManagerRepository managerRepository,
                          NotificationGateway gateway) {
        this.ticketRepository = ticketRepository;
        this.touristRepository = touristRepository;
        this.groupRepository = groupRepository;
        this.tourRepository = tourRepository;
        this.managerRepository = managerRepository;
        this.gateway = gateway;
    }

    public SupportTicket create(Tourist tourist, GroupEntity group, String message) {
        Manager manager = resolveManager(group);
        SupportTicket ticket = new SupportTicket();
        ticket.setId(UUID.randomUUID().toString());
        ticket.setTouristId(tourist.getId());
        ticket.setGroupId(group != null ? group.getId() : null);
        ticket.setTourId(group != null ? group.getTourId() : null);
        ticket.setManagerId(manager != null ? manager.getId() : null);
        ticket.setMessage(message);
        ticket.setStatus(NEW);
        ticket.setCreatedAt(Instant.now());
        SupportTicket saved = ticketRepository.save(ticket);

        String tourName = group != null && group.getTourId() != null
                ? tourRepository.findById(group.getTourId()).map(Tour::getName).orElse("-")
                : "-";
        String text = "Обращение в поддержку\nТурист: " + tourist.getFio()
                + "\nТелефон: " + (tourist.getPhoneNumber() == null ? "-" : tourist.getPhoneNumber())
                + "\nТур: " + tourName
                + "\nГруппа: " + (group != null ? group.getName() : "-")
                + "\nСообщение: " + message;
        gateway.send(new NotificationGateway.Notification("SUPPORT", text, List.of(),
                manager != null && manager.getEmail() != null ? List.of(manager.getEmail()) : List.of(),
                "Обращение туриста: " + tourist.getFio()));
        log.info("Support ticket {} created for tourist {}", saved.getId(), tourist.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public ManagerDtos.PageResponse<ManagerDtos.SupportTicketResponse> list(String status, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new com.whosbigboy.tutandtam.exception.BadRequestException(
                    "Параметры page и size некорректны: page >= 0, 1 <= size <= 100");
        }
        PageRequest pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<SupportTicket> result = status == null || status.isBlank()
                ? ticketRepository.findAllByOrderByCreatedAtDesc(pageable)
                : ticketRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase(), pageable);
        return new ManagerDtos.PageResponse<>(result.getContent().stream().map(this::toResponse).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages(),
                "createdAt,desc");
    }

    @Transactional(readOnly = true)
    public long openCount() {
        return ticketRepository.countByStatus(NEW);
    }

    public ManagerDtos.SupportTicketResponse resolve(String id) {
        SupportTicket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Обращение не найдено"));
        ticket.setStatus(RESOLVED);
        ticket.setResolvedAt(Instant.now());
        return toResponse(ticketRepository.save(ticket));
    }

    @Transactional(readOnly = true)
    public ManagerDtos.SupportTicketResponse toResponse(SupportTicket ticket) {
        Tourist tourist = ticket.getTouristId() == null ? null
                : touristRepository.findById(ticket.getTouristId()).orElse(null);
        GroupEntity group = ticket.getGroupId() == null ? null
                : groupRepository.findById(ticket.getGroupId()).orElse(null);
        Tour tour = ticket.getTourId() == null ? null
                : tourRepository.findById(ticket.getTourId()).orElse(null);
        Manager manager = ticket.getManagerId() == null ? null
                : managerRepository.findById(ticket.getManagerId()).orElse(null);
        return new ManagerDtos.SupportTicketResponse(
                ticket.getId(),
                ticket.getTouristId(), tourist != null ? tourist.getFio() : null,
                ticket.getGroupId(), group != null ? group.getName() : null,
                ticket.getTourId(), tour != null ? tour.getName() : null,
                ticket.getManagerId(), manager != null ? manager.getEmail() : null,
                ticket.getMessage(), ticket.getStatus(), ticket.getCreatedAt(), ticket.getResolvedAt());
    }

    private Manager resolveManager(GroupEntity group) {
        if (group != null && group.getManagerId() != null) {
            Manager manager = managerRepository.findById(group.getManagerId()).orElse(null);
            if (manager != null) {
                return manager;
            }
        }
        return managerRepository.findAll().stream().findFirst().orElse(null);
    }
}
