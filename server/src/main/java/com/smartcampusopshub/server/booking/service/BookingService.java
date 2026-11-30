package com.smartcampusopshub.server.booking.service;

import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.booking.dto.BookingResponseDto;
import com.smartcampusopshub.server.booking.dto.CreateBookingRequestDto;
import com.smartcampusopshub.server.booking.dto.ReviewBookingRequestDto;
import com.smartcampusopshub.server.booking.entity.Booking;
import com.smartcampusopshub.server.booking.enums.BookingStatus;
import com.smartcampusopshub.server.booking.mapper.BookingMapper;
import com.smartcampusopshub.server.booking.repository.BookingRepository;
import com.smartcampusopshub.server.common.dto.PagedResponse;
import com.smartcampusopshub.server.common.exception.AccessDeniedException;
import com.smartcampusopshub.server.common.exception.BadRequestException;
import com.smartcampusopshub.server.common.exception.ConflictException;
import com.smartcampusopshub.server.common.exception.ResourceNotFoundException;
import com.smartcampusopshub.server.common.util.PaginationUtil;
import com.smartcampusopshub.server.notification.enums.NotificationType;
import com.smartcampusopshub.server.notification.service.NotificationService;
import com.smartcampusopshub.server.resource.entity.BookableResource;
import com.smartcampusopshub.server.resource.enums.ResourceStatus;
import com.smartcampusopshub.server.resource.repository.BookableResourceRepository;
import com.smartcampusopshub.server.resource.util.AvailabilityWindowUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final BookableResourceRepository resourceRepository;
    private final UserRepository userRepository;
    private final BookingMapper bookingMapper;
    private final NotificationService notificationService;

    @Transactional
    public BookingResponseDto createBooking(CreateBookingRequestDto request, UserPrincipal principal) {
        if (request.getStartTime().isAfter(request.getEndTime())
                || request.getStartTime().isEqual(request.getEndTime())) {
            throw new BadRequestException("Start time must be before end time");
        }

        // Acquire pessimistic write lock on the resource to prevent double-booking race conditions
        BookableResource resource = resourceRepository.findByIdForUpdate(request.getResourceId())
                .orElseThrow(() -> new ResourceNotFoundException("BookableResource", "id", request.getResourceId()));

        if (resource.getStatus() != ResourceStatus.ACTIVE) {
            throw new BadRequestException("Cannot book an out-of-service resource");
        }

        if (request.getExpectedAttendees() != null) {
            if (request.getExpectedAttendees() < 1) {
                throw new BadRequestException("Expected attendees must be at least 1");
            }
            if (request.getExpectedAttendees() > resource.getCapacity()) {
                throw new BadRequestException(String.format(
                        "Expected attendees (%d) exceeds resource capacity (%d)",
                        request.getExpectedAttendees(), resource.getCapacity()));
            }
        }

        if (!AvailabilityWindowUtil.isWithinAvailabilityWindows(
                resource.getAvailabilityWindows(), request.getStartTime(), request.getEndTime())) {
            throw new BadRequestException(
                    "Booking time must fall within resource availability windows: "
                            + resource.getAvailabilityWindows());
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));

        boolean hasConflict = bookingRepository.existsConflictingBooking(
                resource.getId(), request.getStartTime(), request.getEndTime());

        if (hasConflict) {
            throw new ConflictException("The resource is already booked for the specified time range");
        }

        Booking booking = Booking.builder()
                .resource(resource)
                .user(user)
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .purpose(request.getPurpose())
                .expectedAttendees(request.getExpectedAttendees())
                .status(BookingStatus.PENDING)
                .build();

        booking = bookingRepository.save(booking);
        log.info("Booking request created: id={}, user={}", booking.getId(), user.getEmail());

        return bookingMapper.toDto(booking);
    }

    public PagedResponse<BookingResponseDto> getBookings(
            UUID resourceId, String status, int page, int size, UserPrincipal principal) {

        Pageable pageable = PaginationUtil.createPageRequest(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        UUID userId = null;
        if (principal.getRole() != Role.ADMIN) {
            userId = principal.getId(); // Non-admins only see their own bookings
        }

        BookingStatus bookingStatus = status != null ? parseBookingStatus(status) : null;

        Page<Booking> bookingPage = bookingRepository.findWithFilters(userId, bookingStatus, resourceId, pageable);

        List<BookingResponseDto> content = bookingPage.getContent().stream()
                .map(bookingMapper::toDto)
                .collect(Collectors.toList());

        return PagedResponse.<BookingResponseDto>builder()
                .content(content)
                .page(bookingPage.getNumber())
                .size(bookingPage.getSize())
                .totalElements(bookingPage.getTotalElements())
                .totalPages(bookingPage.getTotalPages())
                .last(bookingPage.isLast())
                .build();
    }

    public BookingResponseDto getBooking(UUID id, UserPrincipal principal) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", id));

        if (principal.getRole() != Role.ADMIN && !booking.getUser().getId().equals(principal.getId())) {
            throw new AccessDeniedException("You can only view your own bookings");
        }

        return bookingMapper.toDto(booking);
    }

    @Transactional
    public BookingResponseDto reviewBooking(UUID id, ReviewBookingRequestDto request, UserPrincipal principal) {
        if (principal.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only admins can review bookings");
        }

        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", id));

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BadRequestException("Can only review PENDING bookings");
        }

        BookingStatus newStatus = parseBookingStatus(request.getStatus());
        if (newStatus != BookingStatus.APPROVED && newStatus != BookingStatus.REJECTED) {
            throw new BadRequestException("Review status must be APPROVED or REJECTED");
        }

        if (newStatus == BookingStatus.REJECTED
                && (request.getRejectionReason() == null || request.getRejectionReason().isBlank())) {
            throw new BadRequestException("Rejection reason is required when rejecting a booking");
        }

        // Lock resource row and re-check conflict if approving (excluding this booking itself)
        if (newStatus == BookingStatus.APPROVED) {
            UUID resourceId = booking.getResource().getId();
            resourceRepository.findByIdForUpdate(resourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("BookableResource", "id", resourceId));
            boolean hasConflict = bookingRepository.existsApprovedConflictingBookingExcluding(
                    resourceId, booking.getId(), booking.getStartTime(), booking.getEndTime());
            if (hasConflict) {
                throw new ConflictException(
                        "The resource is already booked for the specified time range. Cannot approve.");
            }
        }

        booking.setStatus(newStatus);
        if (newStatus == BookingStatus.REJECTED) {
            booking.setRejectionReason(request.getRejectionReason());
        }

        booking = bookingRepository.save(booking);
        log.info("Booking reviewed: id={}, newStatus={}", id, newStatus);

        notificationService.sendNotification(booking.getUser(), "Booking " + newStatus,
                "Your booking for " + booking.getResource().getName() + " has been " + newStatus,
                NotificationType.BOOKING_STATUS_CHANGE, booking.getId());

        return bookingMapper.toDto(booking);
    }

    @Transactional
    public BookingResponseDto cancelBooking(UUID id, UserPrincipal principal) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", id));

        if (principal.getRole() != Role.ADMIN && !booking.getUser().getId().equals(principal.getId())) {
            throw new AccessDeniedException("You can only cancel your own bookings");
        }

        if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.REJECTED) {
            throw new BadRequestException("Booking is already " + booking.getStatus());
        }

        if (!booking.getEndTime().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Cannot cancel a booking that has already ended");
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking = bookingRepository.save(booking);
        log.info("Booking cancelled: id={}", id);

        return bookingMapper.toDto(booking);
    }

    private BookingStatus parseBookingStatus(String value) {
        try {
            return BookingStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid booking status: " + value);
        }
    }
}
