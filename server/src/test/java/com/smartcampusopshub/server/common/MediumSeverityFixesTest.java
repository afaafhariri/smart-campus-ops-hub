package com.smartcampusopshub.server.common;

import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.mapper.UserMapper;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.booking.dto.CreateBookingRequestDto;
import com.smartcampusopshub.server.booking.dto.ReviewBookingRequestDto;
import com.smartcampusopshub.server.booking.entity.Booking;
import com.smartcampusopshub.server.booking.enums.BookingStatus;
import com.smartcampusopshub.server.booking.mapper.BookingMapper;
import com.smartcampusopshub.server.booking.repository.BookingRepository;
import com.smartcampusopshub.server.booking.service.BookingService;
import com.smartcampusopshub.server.common.exception.BadRequestException;
import com.smartcampusopshub.server.common.exception.ConflictException;
import com.smartcampusopshub.server.common.exception.GlobalExceptionHandler;
import com.smartcampusopshub.server.common.util.PaginationUtil;
import com.smartcampusopshub.server.resource.dto.UpdateResourceRequestDto;
import com.smartcampusopshub.server.resource.entity.BookableResource;
import com.smartcampusopshub.server.resource.enums.ResourceStatus;
import com.smartcampusopshub.server.resource.enums.ResourceType;
import com.smartcampusopshub.server.resource.mapper.BookableResourceMapper;
import com.smartcampusopshub.server.resource.repository.BookableResourceRepository;
import com.smartcampusopshub.server.resource.service.ResourceService;
import com.smartcampusopshub.server.ticket.dto.DownloadedAttachment;
import com.smartcampusopshub.server.ticket.dto.UpdateTicketRequestDto;
import com.smartcampusopshub.server.ticket.entity.Ticket;
import com.smartcampusopshub.server.ticket.entity.TicketAttachment;
import com.smartcampusopshub.server.ticket.enums.TicketCategory;
import com.smartcampusopshub.server.ticket.enums.TicketPriority;
import com.smartcampusopshub.server.ticket.enums.TicketStatus;
import com.smartcampusopshub.server.ticket.mapper.TicketAttachmentMapper;
import com.smartcampusopshub.server.ticket.mapper.TicketMapper;
import com.smartcampusopshub.server.ticket.repository.TicketAttachmentRepository;
import com.smartcampusopshub.server.ticket.repository.TicketRepository;
import com.smartcampusopshub.server.ticket.service.FileStorageService;
import com.smartcampusopshub.server.ticket.service.TicketService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MediumSeverityFixesTest {

    @TempDir
    Path tempDir;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void dtoValidationCatchesInvalidStatusesBlanksAndCapacities() {
        ReviewBookingRequestDto reviewDto = new ReviewBookingRequestDto();
        reviewDto.setStatus("CANCELLED");
        assertThat(validator.validate(reviewDto)).isNotEmpty();

        UpdateResourceRequestDto updateResourceDto = new UpdateResourceRequestDto();
        updateResourceDto.setName("   ");
        updateResourceDto.setCapacity(0);
        updateResourceDto.setType("INVALID_TYPE");
        updateResourceDto.setStatus("BROKEN");
        assertThat(validator.validate(updateResourceDto)).hasSize(4);

        UpdateTicketRequestDto updateTicketDto = new UpdateTicketRequestDto();
        updateTicketDto.setTitle("   ");
        updateTicketDto.setLocation("a".repeat(256));
        assertThat(validator.validate(updateTicketDto)).hasSize(2);
    }

    @Test
    void globalExceptionHandlerReturnsClientStatusCodesForClientErrors() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        assertThat(handler.handleIllegalArgument(new IllegalArgumentException("bad")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(handler.handleDataIntegrityViolation(new DataIntegrityViolationException("fk")).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThatThrownBy(() -> PaginationUtil.validate(-1, 10))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PaginationUtil.validate(0, 0))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PaginationUtil.validate(0, 101))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void bookingServiceEnforcesLockCapacityAvailabilityAndReviewStatuses() {
        UUID resourceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID bookingId = UUID.randomUUID();

        BookableResource resource = BookableResource.builder()
                .name("Lab A")
                .type(ResourceType.LAB)
                .capacity(10)
                .location("Bldg 1")
                .availabilityWindows("08:00-18:00")
                .status(ResourceStatus.ACTIVE)
                .build();
        resource.setId(resourceId);

        User adminUser = User.builder().email("admin@campus.edu").name("Admin").role(Role.ADMIN).build();
        adminUser.setId(userId);
        UserPrincipal adminPrincipal = UserPrincipal.create(adminUser);

        Booking pendingBooking = Booking.builder()
                .resource(resource)
                .user(adminUser)
                .startTime(LocalDateTime.of(2026, 12, 2, 10, 0))
                .endTime(LocalDateTime.of(2026, 12, 2, 11, 0))
                .purpose("Class")
                .status(BookingStatus.PENDING)
                .build();
        pendingBooking.setId(bookingId);

        AtomicBoolean lockCalled = new AtomicBoolean(false);
        BookableResourceRepository resourceRepo = proxy(BookableResourceRepository.class, (m, args) -> switch (m) {
            case "findByIdForUpdate" -> {
                lockCalled.set(true);
                yield Optional.of(resource);
            }
            default -> throw new UnsupportedOperationException(m);
        });
        BookingRepository bookingRepo = proxy(BookingRepository.class, (m, args) -> switch (m) {
            case "findById" -> Optional.of(pendingBooking);
            case "existsConflictingBooking" -> false;
            default -> throw new UnsupportedOperationException(m);
        });
        UserRepository userRepo = proxy(UserRepository.class, (m, args) -> Optional.of(adminUser));

        BookingService bookingService = new BookingService(
                bookingRepo, resourceRepo, userRepo,
                new BookingMapper(new BookableResourceMapper(), new UserMapper()), null);

        // Exceeds capacity
        CreateBookingRequestDto overCapacity = new CreateBookingRequestDto();
        overCapacity.setResourceId(resourceId);
        overCapacity.setStartTime(LocalDateTime.of(2026, 12, 2, 10, 0));
        overCapacity.setEndTime(LocalDateTime.of(2026, 12, 2, 11, 0));
        overCapacity.setPurpose("Lecture");
        overCapacity.setExpectedAttendees(25);

        assertThatThrownBy(() -> bookingService.createBooking(overCapacity, adminPrincipal))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("exceeds resource capacity");
        assertThat(lockCalled.get()).isTrue();

        // Outside availability window
        CreateBookingRequestDto outsideWindow = new CreateBookingRequestDto();
        outsideWindow.setResourceId(resourceId);
        outsideWindow.setStartTime(LocalDateTime.of(2026, 12, 2, 19, 0));
        outsideWindow.setEndTime(LocalDateTime.of(2026, 12, 2, 20, 0));
        outsideWindow.setPurpose("Late event");
        outsideWindow.setExpectedAttendees(5);

        assertThatThrownBy(() -> bookingService.createBooking(outsideWindow, adminPrincipal))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("availability windows");

        // Invalid review status
        ReviewBookingRequestDto invalidReview = new ReviewBookingRequestDto();
        invalidReview.setStatus("PENDING");
        assertThatThrownBy(() -> bookingService.reviewBooking(bookingId, invalidReview, adminPrincipal))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("APPROVED or REJECTED");
    }

    @Test
    void resourceServicePreventsDeletingResourceWithExistingBookings() {
        UUID resourceId = UUID.randomUUID();
        BookableResource resource = BookableResource.builder().name("Hall 1").build();
        resource.setId(resourceId);

        User admin = User.builder().email("admin@campus.edu").name("Admin").role(Role.ADMIN).build();
        admin.setId(UUID.randomUUID());

        BookableResourceRepository resourceRepo = proxy(BookableResourceRepository.class, (m, args) -> switch (m) {
            case "findByIdForUpdate" -> Optional.of(resource);
            default -> throw new UnsupportedOperationException(m);
        });
        BookingRepository bookingRepo = proxy(BookingRepository.class, (m, args) -> switch (m) {
            case "existsByResourceId" -> true;
            default -> throw new UnsupportedOperationException(m);
        });

        ResourceService resourceService = new ResourceService(resourceRepo, bookingRepo, new BookableResourceMapper());

        assertThatThrownBy(() -> resourceService.deleteResource(resourceId, UserPrincipal.create(admin)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("existing bookings");
    }

    @Test
    void ticketAttachmentHandlesEmptyFileDefaultsDownloadMetadataAndCleansUpOnFailure() throws Exception {
        UUID ticketId = UUID.randomUUID();
        UUID reporterId = UUID.randomUUID();
        UUID attachmentId = UUID.randomUUID();

        User reporter = User.builder().email("user@campus.edu").name("Reporter").role(Role.USER).build();
        reporter.setId(reporterId);
        UserPrincipal reporterPrincipal = UserPrincipal.create(reporter);

        Ticket ticket = Ticket.builder()
                .title("Broken AC")
                .description("Warm")
                .category(TicketCategory.HVAC)
                .priority(TicketPriority.HIGH)
                .status(TicketStatus.OPEN)
                .location("Room 1")
                .reporter(reporter)
                .build();
        ticket.setId(ticketId);

        FileStorageService storageService = new FileStorageService(tempDir.toString());
        AtomicBoolean failSave = new AtomicBoolean(false);
        final TicketAttachment[] savedRef = new TicketAttachment[1];

        TicketRepository ticketRepo = proxy(TicketRepository.class, (m, args) -> Optional.of(ticket));
        TicketAttachmentRepository attachmentRepo = proxy(TicketAttachmentRepository.class, (m, args) -> switch (m) {
            case "countByTicketId" -> 0L;
            case "save" -> {
                if (failSave.get()) {
                    throw new RuntimeException("Simulated DB failure");
                }
                TicketAttachment a = (TicketAttachment) args[0];
                a.setId(attachmentId);
                savedRef[0] = a;
                yield a;
            }
            case "findById" -> Optional.ofNullable(savedRef[0]);
            default -> throw new UnsupportedOperationException(m);
        });

        TicketService ticketService = new TicketService(
                ticketRepo, attachmentRepo, null,
                new TicketMapper(new UserMapper(), new TicketAttachmentMapper()),
                new TicketAttachmentMapper(), storageService, null);

        // Empty file rejected
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);
        assertThatThrownBy(() -> ticketService.addAttachment(ticketId, emptyFile, reporterPrincipal))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("must not be empty");

        // Null filename & contentType succeed with safe defaults, and download returns original filename
        MockMultipartFile minimalFile = new MockMultipartFile(
                "file", null, null, "payload".getBytes(StandardCharsets.UTF_8));
        var uploadedDto = ticketService.addAttachment(ticketId, minimalFile, reporterPrincipal);
        assertThat(uploadedDto.getFileName()).isEqualTo("file");
        assertThat(uploadedDto.getFileType()).isEqualTo("application/octet-stream");

        DownloadedAttachment downloaded = ticketService.downloadAttachment(ticketId, attachmentId, reporterPrincipal);
        assertThat(downloaded.fileName()).isEqualTo("file");
        assertThat(downloaded.contentType()).isEqualTo("application/octet-stream");
        assertThat(downloaded.resource().exists()).isTrue();

        // Failure during DB save cleans up stored file on disk (no orphan)
        failSave.set(true);
        long filesBefore = Files.list(tempDir.resolve(ticketId.toString())).count();
        MockMultipartFile failingFile = new MockMultipartFile(
                "file", "crash.txt", "text/plain", "orphan-test".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> ticketService.addAttachment(ticketId, failingFile, reporterPrincipal))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Simulated DB failure");
        long filesAfter = Files.list(tempDir.resolve(ticketId.toString())).count();
        assertThat(filesAfter).isEqualTo(filesBefore);
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> iface, InvocationHandlerWithName handler) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[] { iface },
                (p, method, args) -> handler.handle(method.getName(), args));
    }

    @FunctionalInterface
    private interface InvocationHandlerWithName {
        Object handle(String methodName, Object[] args);
    }
}
