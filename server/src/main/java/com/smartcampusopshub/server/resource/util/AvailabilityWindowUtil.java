package com.smartcampusopshub.server.resource.util;

import com.smartcampusopshub.server.common.exception.BadRequestException;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses and validates resource availability windows expressed as comma-separated
 * {@code HH:mm-HH:mm} intervals (e.g., {@code "08:00-18:00"} or {@code "08:00-12:00,13:00-18:00"}).
 */
public final class AvailabilityWindowUtil {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    public record TimeWindow(LocalTime start, LocalTime end) {
    }

    private AvailabilityWindowUtil() {
    }

    public static List<TimeWindow> parseWindows(String availabilityWindows) {
        if (!StringUtils.hasText(availabilityWindows)) {
            return List.of();
        }

        String[] rawWindows = availabilityWindows.split(",", -1);
        List<TimeWindow> windows = new ArrayList<>();

        for (String rawWindow : rawWindows) {
            String trimmed = rawWindow.trim();
            if (trimmed.isEmpty()) {
                throw new BadRequestException(
                        "Invalid availability window format. Expected 'HH:mm-HH:mm' (comma-separated).");
            }
            String[] bounds = trimmed.split("-");
            if (bounds.length != 2) {
                throw new BadRequestException(
                        "Invalid availability window '" + trimmed + "'. Expected 'HH:mm-HH:mm'.");
            }

            LocalTime start;
            LocalTime end;
            try {
                start = LocalTime.parse(bounds[0].trim(), TIME_FORMATTER);
                end = LocalTime.parse(bounds[1].trim(), TIME_FORMATTER);
            } catch (DateTimeParseException e) {
                throw new BadRequestException(
                        "Invalid time in availability window '" + trimmed + "'. Expected 24-hour 'HH:mm-HH:mm'.");
            }

            if (!start.isBefore(end)) {
                throw new BadRequestException(
                        "Availability window start time must be before end time: '" + trimmed + "'");
            }

            windows.add(new TimeWindow(start, end));
        }

        return windows;
    }

    public static void validateFormat(String availabilityWindows) {
        if (StringUtils.hasText(availabilityWindows)) {
            parseWindows(availabilityWindows);
        }
    }

    public static boolean isWithinAvailabilityWindows(
            String availabilityWindows, LocalDateTime startTime, LocalDateTime endTime) {
        if (!StringUtils.hasText(availabilityWindows)) {
            return true;
        }

        if (!startTime.toLocalDate().equals(endTime.toLocalDate())) {
            return false;
        }

        List<TimeWindow> windows = parseWindows(availabilityWindows);
        LocalTime bookingStart = startTime.toLocalTime();
        LocalTime bookingEnd = endTime.toLocalTime();

        return windows.stream().anyMatch(
                window -> !bookingStart.isBefore(window.start()) && !bookingEnd.isAfter(window.end()));
    }
}
