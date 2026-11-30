package com.smartcampusopshub.server.resource.util;

import com.smartcampusopshub.server.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvailabilityWindowUtilTest {

    @Test
    void acceptsBookingWithinSingleOrMultipleWindows() {
        assertThat(AvailabilityWindowUtil.isWithinAvailabilityWindows(
                "08:00-18:00",
                LocalDateTime.of(2026, 12, 1, 9, 0),
                LocalDateTime.of(2026, 12, 1, 11, 30))).isTrue();

        assertThat(AvailabilityWindowUtil.isWithinAvailabilityWindows(
                "08:00-12:00, 13:00-18:00",
                LocalDateTime.of(2026, 12, 1, 13, 0),
                LocalDateTime.of(2026, 12, 1, 18, 0))).isTrue();
    }

    @Test
    void rejectsBookingOutsideWindowOrSpanningDays() {
        assertThat(AvailabilityWindowUtil.isWithinAvailabilityWindows(
                "08:00-18:00",
                LocalDateTime.of(2026, 12, 1, 7, 30),
                LocalDateTime.of(2026, 12, 1, 9, 0))).isFalse();

        assertThat(AvailabilityWindowUtil.isWithinAvailabilityWindows(
                "08:00-12:00, 13:00-18:00",
                LocalDateTime.of(2026, 12, 1, 11, 0),
                LocalDateTime.of(2026, 12, 1, 14, 0))).isFalse();

        assertThat(AvailabilityWindowUtil.isWithinAvailabilityWindows(
                "08:00-18:00",
                LocalDateTime.of(2026, 12, 1, 10, 0),
                LocalDateTime.of(2026, 12, 2, 11, 0))).isFalse();
    }

    @Test
    void rejectsMalformedAvailabilityWindowStrings() {
        assertThatThrownBy(() -> AvailabilityWindowUtil.validateFormat("not-a-window"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> AvailabilityWindowUtil.validateFormat("18:00-08:00"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> AvailabilityWindowUtil.validateFormat("08:00-12:00,"))
                .isInstanceOf(BadRequestException.class);
    }
}
