package com.whosbigboy.tutandtam.controller;

import com.whosbigboy.tutandtam.dto.ManagerDtos;
import com.whosbigboy.tutandtam.service.DashboardService;
import com.whosbigboy.tutandtam.service.ManagerService;
import com.whosbigboy.tutandtam.service.ReportService;
import com.whosbigboy.tutandtam.service.SupportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/manager")
@PreAuthorize("hasRole('MANAGER')")
public class ManagerController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ManagerService managerService;
    private final DashboardService dashboardService;
    private final ReportService reportService;
    private final SupportService supportService;

    public ManagerController(ManagerService managerService,
                             DashboardService dashboardService,
                             ReportService reportService,
                             SupportService supportService) {
        this.managerService = managerService;
        this.dashboardService = dashboardService;
        this.reportService = reportService;
        this.supportService = supportService;
    }

    @GetMapping("/dashboard")
    public ManagerDtos.DashboardResponse dashboard() {
        return dashboardService.dashboard();
    }

    @GetMapping("/groups/current")
    public List<ManagerDtos.CurrentGroupResponse> currentGroups() {
        return managerService.currentGroups();
    }

    @GetMapping("/tours/{tourId}/timeline")
    public ManagerDtos.TimelineResponse timeline(@PathVariable String tourId) {
        return managerService.timeline(tourId);
    }

    @GetMapping("/reports/tour/{tourId}")
    public ResponseEntity<byte[]> tourReport(@PathVariable String tourId) {
        byte[] body = reportService.tourReport(tourId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tour-report-" + tourId + ".xlsx\"")
                .contentType(XLSX)
                .body(body);
    }

    @GetMapping("/reports/period")
    public ResponseEntity<byte[]> periodReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam List<String> tourIds
    ) {
        byte[] body = reportService.periodReport(from, to, tourIds);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"period-report.xlsx\"")
                .contentType(XLSX)
                .body(body);
    }

    @GetMapping("/support-tickets")
    public ManagerDtos.PageResponse<ManagerDtos.SupportTicketResponse> supportTickets(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return supportService.list(status, page, size);
    }

    @PatchMapping("/support-tickets/{id}/resolve")
    public ManagerDtos.SupportTicketResponse resolve(@PathVariable String id) {
        return supportService.resolve(id);
    }
}
