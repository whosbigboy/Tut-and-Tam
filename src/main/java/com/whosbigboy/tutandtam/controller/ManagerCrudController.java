package com.whosbigboy.tutandtam.controller;

import com.whosbigboy.tutandtam.dto.ManagerDtos;
import com.whosbigboy.tutandtam.service.ManagerCrudService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/manager")
@PreAuthorize("hasRole('MANAGER')")
public class ManagerCrudController {

    private final ManagerCrudService service;

    public ManagerCrudController(ManagerCrudService service) {
        this.service = service;
    }

    // ---------- Туристы ----------

    @GetMapping("/tourists")
    public ManagerDtos.PageResponse<ManagerDtos.TouristResponse> tourists(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "fio,asc") String sort) {
        return service.tourists(q, page, size, sort);
    }

    @GetMapping("/tourists/{id}")
    public ManagerDtos.TouristResponse tourist(@PathVariable String id) {
        return service.tourist(id);
    }

    @PostMapping("/tourists")
    @ResponseStatus(HttpStatus.CREATED)
    public ManagerDtos.TouristResponse createTourist(@Valid @RequestBody ManagerDtos.TouristRequest request) {
        return service.createTourist(request);
    }

    @PutMapping("/tourists/{id}")
    public ManagerDtos.TouristResponse updateTourist(@PathVariable String id,
                                                     @Valid @RequestBody ManagerDtos.TouristRequest request) {
        return service.updateTourist(id, request);
    }

    @DeleteMapping("/tourists/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTourist(@PathVariable String id) {
        service.deleteTourist(id);
    }

    // ---------- Туры ----------

    @GetMapping("/tours")
    public ManagerDtos.PageResponse<ManagerDtos.TourResponse> tours(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "startDate,desc") String sort) {
        return service.tours(q, active, page, size, sort);
    }

    @GetMapping("/tours/{id}")
    public ManagerDtos.TourResponse tour(@PathVariable String id) {
        return service.tour(id);
    }

    @PostMapping("/tours")
    @ResponseStatus(HttpStatus.CREATED)
    public ManagerDtos.TourResponse createTour(@Valid @RequestBody ManagerDtos.TourRequest request) {
        return service.createTour(request);
    }

    @PutMapping("/tours/{id}")
    public ManagerDtos.TourResponse updateTour(@PathVariable String id,
                                               @Valid @RequestBody ManagerDtos.TourRequest request) {
        return service.updateTour(id, request);
    }

    @DeleteMapping("/tours/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTour(@PathVariable String id) {
        service.deleteTour(id);
    }

    // ---------- Группы ----------

    @GetMapping("/groups")
    public ManagerDtos.PageResponse<ManagerDtos.GroupResponse> groups(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String tourId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "creationDatetime,desc") String sort) {
        return service.groups(q, tourId, page, size, sort);
    }

    @GetMapping("/groups/{id}")
    public ManagerDtos.GroupResponse group(@PathVariable String id) {
        return service.group(id);
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    public ManagerDtos.GroupResponse createGroup(@Valid @RequestBody ManagerDtos.GroupRequest request) {
        return service.createGroup(request);
    }

    @PutMapping("/groups/{id}")
    public ManagerDtos.GroupResponse updateGroup(@PathVariable String id,
                                                 @Valid @RequestBody ManagerDtos.GroupRequest request) {
        return service.updateGroup(id, request);
    }

    @DeleteMapping("/groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGroup(@PathVariable String id) {
        service.deleteGroup(id);
    }

    @GetMapping("/guides")
    public List<ManagerDtos.GuideOption> guides() {
        return service.guides();
    }

    // ---------- Участники группы ----------

    @GetMapping("/groups/{groupId}/members")
    public ManagerDtos.PageResponse<ManagerDtos.GroupMemberResponse> members(
            @PathVariable String groupId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.members(groupId, page, size);
    }

    @PostMapping("/groups/{groupId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public ManagerDtos.GroupMemberResponse addMember(@PathVariable String groupId,
                                                      @Valid @RequestBody ManagerDtos.GroupMemberRequest request) {
        return service.addMember(groupId, request);
    }

    @PutMapping("/groups/{groupId}/members/{memberId}")
    public ManagerDtos.GroupMemberResponse updateMember(
            @PathVariable String groupId, @PathVariable String memberId,
            @Valid @RequestBody ManagerDtos.GroupMemberRequest request) {
        return service.updateMember(groupId, memberId, request);
    }

    @DeleteMapping("/groups/{groupId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMember(@PathVariable String groupId, @PathVariable String memberId) {
        service.deleteMember(groupId, memberId);
    }

    // ---------- Мероприятия ----------

    @GetMapping("/events")
    public ManagerDtos.PageResponse<ManagerDtos.EventResponse> events(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "datetime,asc") String sort) {
        return service.events(q, from, to, page, size, sort);
    }

    @GetMapping("/events/{id}")
    public ManagerDtos.EventResponse event(@PathVariable String id) {
        return service.event(id);
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public ManagerDtos.EventResponse createEvent(@Valid @RequestBody ManagerDtos.EventRequest request) {
        return service.createEvent(request);
    }

    @PutMapping("/events/{id}")
    public ManagerDtos.EventResponse updateEvent(@PathVariable String id,
                                                 @Valid @RequestBody ManagerDtos.EventRequest request) {
        return service.updateEvent(id, request);
    }

    @DeleteMapping("/events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEvent(@PathVariable String id) {
        service.deleteEvent(id);
    }

    // ---------- Журнал ----------

    @GetMapping("/journal")
    public ManagerDtos.PageResponse<ManagerDtos.JournalResponse> journals(
            @RequestParam(required = false) String tourId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "startDate,asc") String sort) {
        return service.journals(tourId, status, page, size, sort);
    }

    @PostMapping("/journal")
    @ResponseStatus(HttpStatus.CREATED)
    public ManagerDtos.JournalResponse createJournal(@Valid @RequestBody ManagerDtos.JournalRequest request) {
        return service.createJournal(request);
    }

    @PutMapping("/journal/{id}")
    public ManagerDtos.JournalResponse updateJournal(@PathVariable String id,
                                                     @Valid @RequestBody ManagerDtos.JournalRequest request) {
        return service.updateJournal(id, request);
    }

    @DeleteMapping("/journal/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteJournal(@PathVariable String id) {
        service.deleteJournal(id);
    }
}
