package com.smartcampusopshub.server.booking.controller;

import com.smartcampusopshub.server.auth.security.CurrentUser;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.booking.dto.BookingResponseDto;
import com.smartcampusopshub.server.booking.dto.CreateBookingRequestDto;
import com.smartcampusopshub.server.booking.dto.ReviewBookingRequestDto;
import com.smartcampusopshub.server.booking.service.BookingService;
import com.smartcampusopshub.server.common.dto.ApiResponse;
import com.smartcampusopshub.server.common.dto.PagedResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    public ResponseEntity<ApiResponse<BookingResponseDto>> createBooking(
            @Valid @RequestBody CreateBookingRequestDto request,
            @CurrentUser UserPrincipal principal) {
        log.info("Create booking request from user: {}", principal.getEmail());
        BookingResponseDto response = bookingService.createBooking(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Booking created successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<BookingResponseDto>>> getBookings(
            @RequestParam(required = false) UUID resourceId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @CurrentUser UserPrincipal principal) {
        PagedResponse<BookingResponseDto> response = bookingService.getBookings(resourceId, status, page, size,
                principal);
        return ResponseEntity.ok(ApiResponse.success("Bookings retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BookingResponseDto>> getBooking(
            @PathVariable UUID id,
            @CurrentUser UserPrincipal principal) {
        BookingResponseDto response = bookingService.getBooking(id, principal);
        return ResponseEntity.ok(ApiResponse.success("Booking retrieved successfully", response));
    }

    @PatchMapping("/{id}/review")
    public ResponseEntity<ApiResponse<BookingResponseDto>> reviewBooking(
            @PathVariable UUID id,
            @Valid @RequestBody ReviewBookingRequestDto request,
            @CurrentUser UserPrincipal principal) {
        log.info("Review booking request: id={}", id);
        BookingResponseDto response = bookingService.reviewBooking(id, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Booking reviewed successfully", response));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<BookingResponseDto>> cancelBooking(
            @PathVariable UUID id,
            @CurrentUser UserPrincipal principal) {
        log.info("Cancel booking request: id={}", id);
        BookingResponseDto response = bookingService.cancelBooking(id, principal);
        return ResponseEntity.ok(ApiResponse.success("Booking cancelled successfully", response));
    }
}
