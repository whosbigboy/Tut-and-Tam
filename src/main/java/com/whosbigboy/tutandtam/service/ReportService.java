package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.entity.EventEntity;
import com.whosbigboy.tutandtam.entity.Feedback;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.exception.BadRequestException;
import com.whosbigboy.tutandtam.exception.NotFoundException;
import com.whosbigboy.tutandtam.repository.EventRepository;
import com.whosbigboy.tutandtam.repository.FeedbackRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Отчёты в формате .xlsx (Apache POI).
 * Один тур: название, даты, столбцы «мероприятие / дата / статус».
 * За период: название тура, количество мероприятий, средняя оценка.
 */
@Service
public class ReportService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("ru"));
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru"));

    private final TourRepository tourRepository;
    private final TourJournalRepository journalRepository;
    private final EventRepository eventRepository;
    private final FeedbackRepository feedbackRepository;

    public ReportService(TourRepository tourRepository,
                         TourJournalRepository journalRepository,
                         EventRepository eventRepository,
                         FeedbackRepository feedbackRepository) {
        this.tourRepository = tourRepository;
        this.journalRepository = journalRepository;
        this.eventRepository = eventRepository;
        this.feedbackRepository = feedbackRepository;
    }

    public byte[] tourReport(String tourId) {
        Tour tour = tourRepository.findById(tourId).orElseThrow(() -> new NotFoundException("Тур не найден"));
        List<TourJournal> journal = journalRepository.findByTourIdOrderByStartDateAsc(tourId);
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Отчёт по туру");
            Styles styles = new Styles(workbook);

            title(sheet, styles, 0, "Тур: " + tour.getName(), 3);
            subtitle(sheet, styles, 1, "Даты проведения: " + formatPeriod(tour.getStartDate(), tour.getFinishDate())
                    + (tour.getDirection() != null ? " · Направление: " + tour.getDirection() : ""), 3);

            Row header = sheet.createRow(3);
            writeHeader(header, styles, 0, "Мероприятие");
            writeHeader(header, styles, 1, "Дата");
            writeHeader(header, styles, 2, "Статус");

            int rowIndex = 4;
            Instant now = Instant.now();
            for (TourJournal item : journal) {
                EventEntity event = eventRepository.findById(item.getEventId()).orElse(null);
                JournalStatus status = JournalStatus.resolve(item, now);
                Row row = sheet.createRow(rowIndex++);
                cell(row, 0, event != null ? event.getName() : item.getEventId(), styles.body);
                cell(row, 1, formatDateTime(event != null ? event.getDatetime() : item.getStartDate()), styles.body);
                cell(row, 2, status.label(), styles.status(status.color()));
            }
            if (journal.isEmpty()) {
                cell(sheet.createRow(rowIndex), 0, "Мероприятия не запланированы", styles.muted);
            }
            sheet.setColumnWidth(0, 42 * 256);
            sheet.setColumnWidth(1, 20 * 256);
            sheet.setColumnWidth(2, 16 * 256);
            sheet.createFreezePane(0, 4);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public byte[] periodReport(LocalDate from, LocalDate to, List<String> tourIds) {
        if (from == null || to == null) {
            throw new BadRequestException("Укажите начало и конец периода");
        }
        if (from.isAfter(to)) {
            throw new BadRequestException("Начало периода не может быть позже конца периода");
        }
        if (tourIds == null || tourIds.isEmpty()) {
            throw new BadRequestException("Выберите хотя бы один тур");
        }
        List<Tour> tours = tourIds.stream()
                .distinct()
                .map(id -> tourRepository.findById(id).orElseThrow(() -> new NotFoundException("Тур не найден: " + id)))
                .toList();
        Instant periodStart = from.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant periodEnd = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Туры за период");
            Styles styles = new Styles(workbook);
            title(sheet, styles, 0, "Туры: " + String.join(", ", tours.stream().map(Tour::getName).toList()), 3);
            subtitle(sheet, styles, 1, "Период: " + from.format(DATE) + " — " + to.format(DATE), 3);

            Row header = sheet.createRow(3);
            writeHeader(header, styles, 0, "Название тура");
            writeHeader(header, styles, 1, "Кол-во мероприятий");
            writeHeader(header, styles, 2, "Оценка тура");

            int rowIndex = 4;
            for (Tour tour : tours) {
                long eventsCount = journalRepository.findByTourIdOrderByStartDateAsc(tour.getId()).stream()
                        .filter(item -> isWithinPeriod(item.getStartDate(), periodStart, periodEnd))
                        .count();
                List<Feedback> feedback = feedbackRepository.findByTourIdAndSubmittedAtBetween(
                        tour.getId(), periodStart, periodEnd);
                double avg = feedback.stream().mapToInt(Feedback::getRating).average().orElse(0.0);
                Row row = sheet.createRow(rowIndex++);
                cell(row, 0, tour.getName(), styles.body);
                cell(row, 1, String.valueOf(eventsCount), styles.body);
                cell(row, 2, String.format(Locale.US, "%.2f", avg), styles.body);
            }
            sheet.setColumnWidth(0, 40 * 256);
            sheet.setColumnWidth(1, 22 * 256);
            sheet.setColumnWidth(2, 18 * 256);
            sheet.createFreezePane(0, 4);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private boolean isWithinPeriod(Instant value, Instant from, Instant to) {
        return value != null && !value.isBefore(from) && value.isBefore(to);
    }

    private String formatPeriod(Instant start, Instant finish) {
        ZoneId zone = ZoneId.systemDefault();
        String left = start == null ? "—" : start.atZone(zone).toLocalDate().format(DATE);
        String right = finish == null ? "—" : finish.atZone(zone).toLocalDate().format(DATE);
        return left + " — " + right;
    }

    private String formatDateTime(Instant value) {
        return value == null ? "" : value.atZone(ZoneId.systemDefault()).format(DATE_TIME);
    }

    private void title(Sheet sheet, Styles styles, int rowIndex, String text, int lastColumn) {
        Row row = sheet.createRow(rowIndex);
        cell(row, 0, text, styles.title);
        sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex, 0, lastColumn));
    }

    private void subtitle(Sheet sheet, Styles styles, int rowIndex, String text, int lastColumn) {
        Row row = sheet.createRow(rowIndex);
        cell(row, 0, text, styles.subtitle);
        sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex, 0, lastColumn));
    }

    private void writeHeader(Row row, Styles styles, int index, String text) {
        cell(row, index, text, styles.header);
    }

    private void cell(Row row, int index, String value, CellStyle style) {
        var cell = row.createCell(index);
        cell.setCellValue(value == null ? "" : value);
        cell.setCellStyle(style);
    }

    private static final class Styles {
        private final CellStyle title;
        private final CellStyle subtitle;
        private final CellStyle header;
        private final CellStyle body;
        private final CellStyle muted;
        private final CellStyle green;
        private final CellStyle red;
        private final CellStyle blue;
        private final CellStyle gray;

        private Styles(Workbook workbook) {
            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 16);
            title = workbook.createCellStyle();
            title.setFont(titleFont);

            Font subtitleFont = workbook.createFont();
            subtitleFont.setItalic(true);
            subtitleFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
            subtitle = workbook.createCellStyle();
            subtitle.setFont(subtitleFont);

            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            header = workbook.createCellStyle();
            header.setFont(headerFont);
            header.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            header.setAlignment(HorizontalAlignment.CENTER);
            border(header);

            body = workbook.createCellStyle();
            border(body);

            muted = workbook.createCellStyle();
            Font mutedFont = workbook.createFont();
            mutedFont.setItalic(true);
            muted.setFont(mutedFont);

            green = statusStyle(workbook, IndexedColors.LIGHT_GREEN);
            red = statusStyle(workbook, IndexedColors.ROSE);
            blue = statusStyle(workbook, IndexedColors.PALE_BLUE);
            gray = statusStyle(workbook, IndexedColors.GREY_25_PERCENT);
        }

        private static CellStyle statusStyle(Workbook workbook, IndexedColors color) {
            CellStyle style = workbook.createCellStyle();
            style.setFillForegroundColor(color.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            border(style);
            return style;
        }

        private static void border(CellStyle style) {
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
        }

        private CellStyle status(String color) {
            return switch (color) {
                case "blue" -> blue;
                case "red" -> red;
                case "gray" -> gray;
                default -> green;
            };
        }
    }
}
