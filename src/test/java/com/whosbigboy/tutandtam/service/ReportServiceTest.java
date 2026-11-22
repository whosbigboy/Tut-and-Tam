package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.entity.EventEntity;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.repository.EventRepository;
import com.whosbigboy.tutandtam.repository.FeedbackRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private TourRepository tourRepository;
    @Mock
    private TourJournalRepository journalRepository;
    @Mock
    private EventRepository eventRepository;
    @Mock
    private FeedbackRepository feedbackRepository;

    @InjectMocks
    private ReportService reportService;

    @Test
    void tourReportContainsTitleAndStatusColumn() throws Exception {
        Tour tour = new Tour();
        tour.setId("tour-1");
        tour.setName("Алтай");
        tour.setDirection("Горы");
        tour.setStartDate(Instant.parse("2026-05-01T00:00:00Z"));
        tour.setFinishDate(Instant.parse("2026-05-05T00:00:00Z"));

        EventEntity event = new EventEntity();
        event.setId("event-1");
        event.setName("Треккинг");
        event.setDatetime(Instant.parse("2026-05-02T08:00:00Z"));

        TourJournal journal = new TourJournal();
        journal.setId("j-1");
        journal.setTourId("tour-1");
        journal.setEventId("event-1");
        journal.setStatus(1);
        journal.setStartDate(Instant.parse("2026-05-02T08:00:00Z"));
        journal.setFinishDate(Instant.parse("2026-05-02T12:00:00Z"));

        when(tourRepository.findById("tour-1")).thenReturn(Optional.of(tour));
        when(journalRepository.findByTourIdOrderByStartDateAsc("tour-1")).thenReturn(List.of(journal));
        when(eventRepository.findById("event-1")).thenReturn(Optional.of(event));

        byte[] bytes = reportService.tourReport("tour-1");

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo("Отчёт по туру");
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).contains("Алтай");
            Row header = sheet.getRow(3);
            assertThat(header.getCell(0).getStringCellValue()).isEqualTo("Мероприятие");
            assertThat(header.getCell(2).getStringCellValue()).isEqualTo("Статус");
            assertThat(sheet.getRow(4).getCell(0).getStringCellValue()).isEqualTo("Треккинг");
            assertThat(sheet.getRow(4).getCell(2).getStringCellValue()).isEqualTo("Пройдено");
        }
    }

    @Test
    void periodReportAggregatesEventsAndRating() throws Exception {
        Tour tour = new Tour();
        tour.setId("tour-1");
        tour.setName("Алтай");

        TourJournal journal = new TourJournal();
        journal.setTourId("tour-1");
        journal.setStartDate(Instant.parse("2026-05-02T08:00:00Z"));

        when(tourRepository.findById("tour-1")).thenReturn(Optional.of(tour));
        when(journalRepository.findByTourIdOrderByStartDateAsc("tour-1")).thenReturn(List.of(journal));
        when(feedbackRepository.findByTourIdAndSubmittedAtBetween(anyString(), any(), any()))
                .thenReturn(List.of());

        byte[] bytes = reportService.periodReport(java.time.LocalDate.parse("2026-05-01"),
                java.time.LocalDate.parse("2026-05-31"), List.of("tour-1"));

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo("Туры за период");
            assertThat(sheet.getRow(3).getCell(1).getStringCellValue()).isEqualTo("Кол-во мероприятий");
            assertThat(sheet.getRow(4).getCell(0).getStringCellValue()).isEqualTo("Алтай");
            assertThat(sheet.getRow(4).getCell(1).getStringCellValue()).isEqualTo("1");
            assertThat(sheet.getRow(4).getCell(2).getStringCellValue()).isEqualTo("0.00");
        }
    }
}
