package com.smartcampusopshub.server.common;

import com.smartcampusopshub.server.auth.dto.SignupRequestDto;
import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.mapper.UserMapper;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import com.smartcampusopshub.server.auth.security.CustomUserDetailsService;
import com.smartcampusopshub.server.auth.security.JwtTokenProvider;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.auth.service.AuthService;
import com.smartcampusopshub.server.booking.entity.Booking;
import com.smartcampusopshub.server.booking.enums.BookingStatus;
import com.smartcampusopshub.server.booking.mapper.BookingMapper;
import com.smartcampusopshub.server.booking.repository.BookingRepository;
import com.smartcampusopshub.server.booking.service.BookingService;
import com.smartcampusopshub.server.common.exception.AccessDeniedException;
import com.smartcampusopshub.server.common.exception.BadRequestException;
import com.smartcampusopshub.server.common.exception.ConflictException;
import com.smartcampusopshub.server.notification.repository.NotificationRepository;
import com.smartcampusopshub.server.notification.mapper.NotificationMapper;
import com.smartcampusopshub.server.notification.service.NotificationService;
import com.smartcampusopshub.server.resource.entity.BookableResource;
import com.smartcampusopshub.server.resource.enums.ResourceType;
import com.smartcampusopshub.server.resource.mapper.BookableResourceMapper;
import com.smartcampusopshub.server.ticket.dto.AssignTicketRequestDto;
import com.smartcampusopshub.server.ticket.dto.UpdateTicketRequestDto;
import com.smartcampusopshub.server.ticket.dto.UpdateTicketStatusRequestDto;
import com.smartcampusopshub.server.ticket.entity.Ticket;
import com.smartcampusopshub.server.ticket.enums.TicketCategory;
import com.smartcampusopshub.server.ticket.enums.TicketPriority;
import com.smartcampusopshub.server.ticket.enums.TicketStatus;
import com.smartcampusopshub.server.ticket.mapper.TicketAttachmentMapper;
import com.smartcampusopshub.server.ticket.mapper.TicketMapper;
import com.smartcampusopshub.server.ticket.repository.TicketRepository;
import com.smartcampusopshub.server.ticket.service.TicketService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LowSeverityFixesTest {

    private static final String TEST_SECRET = Base64.getEncoder()
            .encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @Test
    void ticketStatusAuthCheckedBeforeTransitionsAndReopenClearsResolutionMetadata() {
        User reporter = user("reporter@campus.edu", Role.USER);
        User otherUser = user("other@campus.edu", Role.USER);
        User technician = user("tech@campus.edu", Role.TECHNICIAN);

        Ticket resolvedTicket = Ticket.builder()
                .title("Projector broken")
                .description("No signal")
                .category(TicketCategory.IT_EQUIPMENT)
                .priority(TicketPriority.HIGH)
                .status(TicketStatus.RESOLVED)
                .location("Room 101")
                .reporter(reporter)
                .resolvedAt(LocalDateTime.now().minusHours(1))
                .resolutionNotes("Replaced HDMI cable")
                .build();
        resolvedTicket.setId(UUID.randomUUID());

        TicketRepository ticketRepo = proxy(TicketRepository.class, (m, args) -> switch (m) {
            case "findById" -> Optional.of(resolvedTicket);
            case "save" -> args[0];
            default -> throw new UnsupportedOperationException(m);
        });
        NotificationRepository notifRepo = proxy(NotificationRepository.class, (m, args) -> args[0]);
        NotificationService notificationService = new NotificationService(notifRepo, new NotificationMapper());

        TicketService ticketService = new TicketService(
                ticketRepo, null, null,
                new TicketMapper(new UserMapper(), new TicketAttachmentMapper()),
                new TicketAttachmentMapper(), null, notificationService);

        // Another USER attempting an invalid transition gets 403 (not 400 leaking status)
        UpdateTicketStatusRequestDto invalidReq = new UpdateTicketStatusRequestDto("OPEN", null, null);
        assertThatThrownBy(() -> ticketService.updateTicketStatus(
                resolvedTicket.getId(), invalidReq, UserPrincipal.create(otherUser)))
                .isInstanceOf(AccessDeniedException.class);

        // Reopening RESOLVED -> IN_PROGRESS clears stale resolvedAt and resolutionNotes
        UpdateTicketStatusRequestDto reopenReq = new UpdateTicketStatusRequestDto("IN_PROGRESS", null, null);
        var reopened = ticketService.updateTicketStatus(
                resolvedTicket.getId(), reopenReq, UserPrincipal.create(technician));

        assertThat(reopened.getStatus()).isEqualTo("IN_PROGRESS");
        assertThat(reopened.getResolvedAt()).isNull();
        assertThat(reopened.getResolutionNotes()).isNull();
    }

    @Test
    void ticketAssignAndUpdateRejectNonStaffAndTerminalTickets() {
        User admin = user("admin@campus.edu", Role.ADMIN);
        User regularUser = user("student@campus.edu", Role.USER);
        User technician = user("tech@campus.edu", Role.TECHNICIAN);

        Ticket openTicket = Ticket.builder()
                .title("Leak")
                .description("Sink dripping")
                .category(TicketCategory.PLUMBING)
                .priority(TicketPriority.MEDIUM)
                .status(TicketStatus.OPEN)
                .location("Bldg B")
                .reporter(regularUser)
                .build();
        openTicket.setId(UUID.randomUUID());

        Ticket closedTicket = Ticket.builder()
                .title("Done")
                .description("Fixed")
                .category(TicketCategory.OTHER)
                .priority(TicketPriority.LOW)
                .status(TicketStatus.CLOSED)
                .location("Bldg B")
                .reporter(regularUser)
                .build();
        closedTicket.setId(UUID.randomUUID());

        Map<UUID, Ticket> tickets = Map.of(openTicket.getId(), openTicket, closedTicket.getId(), closedTicket);
        Map<UUID, User> users = Map.of(regularUser.getId(), regularUser, technician.getId(), technician);

        TicketRepository ticketRepo = proxy(TicketRepository.class, (m, args) -> switch (m) {
            case "findById" -> Optional.ofNullable(tickets.get((UUID) args[0]));
            case "save" -> args[0];
            default -> throw new UnsupportedOperationException(m);
        });
        UserRepository userRepo = proxy(UserRepository.class, (m, args) -> switch (m) {
            case "findById" -> Optional.ofNullable(users.get((UUID) args[0]));
            default -> throw new UnsupportedOperationException(m);
        });

        TicketService ticketService = new TicketService(
                ticketRepo, null, userRepo,
                new TicketMapper(new UserMapper(), new TicketAttachmentMapper()),
                new TicketAttachmentMapper(), null, null);

        // Cannot assign to a regular USER
        assertThatThrownBy(() -> ticketService.assignTicket(
                openTicket.getId(), new AssignTicketRequestDto(regularUser.getId()), UserPrincipal.create(admin)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("TECHNICIAN or ADMIN");

        // Cannot assign a CLOSED ticket
        assertThatThrownBy(() -> ticketService.assignTicket(
                closedTicket.getId(), new AssignTicketRequestDto(technician.getId()), UserPrincipal.create(admin)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("CLOSED");

        // Cannot edit a CLOSED ticket
        UpdateTicketRequestDto editReq = new UpdateTicketRequestDto("New title", null, null, null, null);
        assertThatThrownBy(() -> ticketService.updateTicket(
                closedTicket.getId(), editReq, UserPrincipal.create(regularUser)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("CLOSED");
    }

    @Test
    void emailSignupAndLookupAreCaseInsensitive() {
        Map<String, User> usersByLowerEmail = new HashMap<>();
        UserRepository userRepo = proxy(UserRepository.class, (m, args) -> switch (m) {
            case "existsByEmailIgnoreCase" ->
                    usersByLowerEmail.containsKey(((String) args[0]).toLowerCase(Locale.ROOT));
            case "findByEmailIgnoreCase" ->
                    Optional.ofNullable(usersByLowerEmail.get(((String) args[0]).toLowerCase(Locale.ROOT)));
            case "save" -> {
                User u = (User) args[0];
                if (u.getId() == null) {
                    u.setId(UUID.randomUUID());
                }
                usersByLowerEmail.put(u.getEmail().toLowerCase(Locale.ROOT), u);
                yield u;
            }
            default -> throw new UnsupportedOperationException(m);
        });

        AuthService authService = new AuthService(
                userRepo,
                new BCryptPasswordEncoder(),
                new JwtTokenProvider(TEST_SECRET, 3600000L),
                null,
                new UserMapper());

        SignupRequestDto first = new SignupRequestDto("Jane Doe", "  Jane.Doe@Campus.EDU ", "Password123!");
        var response = authService.signup(first);
        assertThat(response.getUser().getEmail()).isEqualTo("jane.doe@campus.edu");

        SignupRequestDto duplicateMixedCase = new SignupRequestDto("Jane", "JANE.DOE@campus.edu", "Password123!");
        assertThatThrownBy(() -> authService.signup(duplicateMixedCase))
                .isInstanceOf(ConflictException.class);

        CustomUserDetailsService detailsService = new CustomUserDetailsService(userRepo);
        var loaded = detailsService.loadUserByUsername("  Jane.Doe@CAMPUS.edu ");
        assertThat(loaded.getUsername()).isEqualTo("jane.doe@campus.edu");
    }

    @Test
    void bookingServiceRejectsCancellingPastBookings() {
        User owner = user("student@campus.edu", Role.USER);
        BookableResource resource = BookableResource.builder()
                .name("Room 1")
                .type(ResourceType.MEETING_ROOM)
                .capacity(8)
                .location("Hall A")
                .build();
        resource.setId(UUID.randomUUID());

        Booking pastBooking = Booking.builder()
                .resource(resource)
                .user(owner)
                .startTime(LocalDateTime.now().minusHours(3))
                .endTime(LocalDateTime.now().minusHours(1))
                .purpose("Past meeting")
                .status(BookingStatus.APPROVED)
                .build();
        pastBooking.setId(UUID.randomUUID());

        BookingRepository bookingRepo = proxy(BookingRepository.class, (m, args) -> Optional.of(pastBooking));
        BookingService bookingService = new BookingService(
                bookingRepo, null, null,
                new BookingMapper(new BookableResourceMapper(), new UserMapper()), null);

        assertThatThrownBy(() -> bookingService.cancelBooking(pastBooking.getId(), UserPrincipal.create(owner)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already ended");
    }

    private User user(String email, Role role) {
        User u = User.builder().email(email).name(email).role(role).build();
        u.setId(UUID.randomUUID());
        return u;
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
