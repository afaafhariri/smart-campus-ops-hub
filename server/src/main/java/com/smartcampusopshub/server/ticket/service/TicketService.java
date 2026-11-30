package com.smartcampusopshub.server.ticket.service;

import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.common.dto.PagedResponse;
import com.smartcampusopshub.server.common.exception.AccessDeniedException;
import com.smartcampusopshub.server.common.exception.BadRequestException;
import com.smartcampusopshub.server.common.exception.ResourceNotFoundException;
import com.smartcampusopshub.server.common.util.PaginationUtil;
import com.smartcampusopshub.server.ticket.dto.AssignTicketRequestDto;
import com.smartcampusopshub.server.ticket.dto.CreateTicketRequestDto;
import com.smartcampusopshub.server.ticket.dto.DownloadedAttachment;
import com.smartcampusopshub.server.ticket.dto.TicketAttachmentResponseDto;
import com.smartcampusopshub.server.ticket.dto.TicketResponseDto;
import com.smartcampusopshub.server.ticket.dto.TicketSummaryResponseDto;
import com.smartcampusopshub.server.ticket.dto.UpdateTicketRequestDto;
import com.smartcampusopshub.server.ticket.dto.UpdateTicketStatusRequestDto;
import com.smartcampusopshub.server.ticket.entity.Ticket;
import com.smartcampusopshub.server.ticket.entity.TicketAttachment;
import com.smartcampusopshub.server.ticket.enums.TicketCategory;
import com.smartcampusopshub.server.ticket.enums.TicketPriority;
import com.smartcampusopshub.server.ticket.enums.TicketStatus;
import com.smartcampusopshub.server.ticket.mapper.TicketAttachmentMapper;
import com.smartcampusopshub.server.ticket.mapper.TicketMapper;
import com.smartcampusopshub.server.ticket.repository.TicketAttachmentRepository;
import com.smartcampusopshub.server.ticket.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.smartcampusopshub.server.notification.service.NotificationService;
import com.smartcampusopshub.server.notification.enums.NotificationType;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketAttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final TicketMapper ticketMapper;
    private final TicketAttachmentMapper attachmentMapper;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    private static final int MAX_ATTACHMENTS = 3;

    // SLA deadlines by priority (in hours)
    private static final Map<TicketPriority, Long> SLA_FIRST_RESPONSE_HOURS = new EnumMap<>(TicketPriority.class);
    private static final Map<TicketPriority, Long> SLA_RESOLUTION_HOURS = new EnumMap<>(TicketPriority.class);

    static {
        SLA_FIRST_RESPONSE_HOURS.put(TicketPriority.CRITICAL, 1L);
        SLA_FIRST_RESPONSE_HOURS.put(TicketPriority.HIGH, 4L);
        SLA_FIRST_RESPONSE_HOURS.put(TicketPriority.MEDIUM, 8L);
        SLA_FIRST_RESPONSE_HOURS.put(TicketPriority.LOW, 24L);

        SLA_RESOLUTION_HOURS.put(TicketPriority.CRITICAL, 4L);
        SLA_RESOLUTION_HOURS.put(TicketPriority.HIGH, 24L);
        SLA_RESOLUTION_HOURS.put(TicketPriority.MEDIUM, 48L);
        SLA_RESOLUTION_HOURS.put(TicketPriority.LOW, 72L);
    }

    // Valid status transitions
    private static final Map<TicketStatus, Set<TicketStatus>> VALID_TRANSITIONS = new EnumMap<>(TicketStatus.class);

    static {
        VALID_TRANSITIONS.put(TicketStatus.OPEN, Set.of(TicketStatus.IN_PROGRESS, TicketStatus.REJECTED));
        VALID_TRANSITIONS.put(TicketStatus.IN_PROGRESS, Set.of(TicketStatus.RESOLVED, TicketStatus.REJECTED));
        VALID_TRANSITIONS.put(TicketStatus.RESOLVED, Set.of(TicketStatus.CLOSED, TicketStatus.IN_PROGRESS));
        VALID_TRANSITIONS.put(TicketStatus.CLOSED, Set.of());
        VALID_TRANSITIONS.put(TicketStatus.REJECTED, Set.of());
    }

    @Transactional
    public TicketResponseDto createTicket(CreateTicketRequestDto request, List<MultipartFile> files,
            UserPrincipal principal) {
        User reporter = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));

        Ticket ticket = ticketMapper.toEntity(request);
        ticket.setReporter(reporter);

        // Set SLA deadlines based on priority
        TicketPriority priority = ticket.getPriority();
        LocalDateTime now = LocalDateTime.now();
        ticket.setSlaFirstResponseDeadline(now.plusHours(SLA_FIRST_RESPONSE_HOURS.get(priority)));
        ticket.setSlaResolutionDeadline(now.plusHours(SLA_RESOLUTION_HOURS.get(priority)));

        ticket = ticketRepository.save(ticket);
        log.info("Ticket created: id={}, reporter={}", ticket.getId(), reporter.getEmail());

        // Handle attachments
        if (files != null && !files.isEmpty()) {
            if (files.size() > MAX_ATTACHMENTS) {
                throw new BadRequestException("Maximum " + MAX_ATTACHMENTS + " attachments allowed per ticket");
            }
            for (MultipartFile file : files) {
                if (file != null && !file.isEmpty()) {
                    saveAttachment(ticket, file);
                }
            }
        }

        return ticketMapper.toDto(ticket);
    }

    public TicketResponseDto getTicket(UUID ticketId, UserPrincipal principal) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));

        // Users can only view their own tickets; ADMIN and TECHNICIAN can view all
        if (principal.getRole() == Role.USER && !ticket.getReporter().getId().equals(principal.getId())) {
            throw new AccessDeniedException("You can only view your own tickets");
        }

        return ticketMapper.toDto(ticket);
    }

    public PagedResponse<TicketSummaryResponseDto> getTickets(
            String status, String priority, String category,
            UUID reporterId, UUID assigneeId,
            int page, int size, UserPrincipal principal) {

        Pageable pageable = PaginationUtil.createPageRequest(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        // Regular users can only see their own tickets
        if (principal.getRole() == Role.USER) {
            reporterId = principal.getId();
        }

        TicketStatus ticketStatus = status != null ? parseTicketStatus(status) : null;
        TicketPriority ticketPriority = priority != null ? parseTicketPriority(priority) : null;
        TicketCategory ticketCategory = category != null ? parseTicketCategory(category) : null;

        Page<Ticket> ticketPage = ticketRepository.findWithFilters(
                ticketStatus, ticketPriority, ticketCategory, reporterId, assigneeId, pageable);

        List<TicketSummaryResponseDto> content = ticketPage.getContent().stream()
                .map(ticketMapper::toSummaryDto)
                .collect(Collectors.toList());

        return PagedResponse.<TicketSummaryResponseDto>builder()
                .content(content)
                .page(ticketPage.getNumber())
                .size(ticketPage.getSize())
                .totalElements(ticketPage.getTotalElements())
                .totalPages(ticketPage.getTotalPages())
                .last(ticketPage.isLast())
                .build();
    }

    @Transactional
    public TicketResponseDto updateTicket(UUID ticketId, UpdateTicketRequestDto request, UserPrincipal principal) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));

        // Only reporter or admin can update
        if (principal.getRole() != Role.ADMIN && !ticket.getReporter().getId().equals(principal.getId())) {
            throw new AccessDeniedException("You can only update your own tickets");
        }

        if (ticket.getStatus() == TicketStatus.CLOSED || ticket.getStatus() == TicketStatus.REJECTED) {
            throw new BadRequestException("Cannot update a " + ticket.getStatus() + " ticket");
        }

        if (request.getTitle() != null)
            ticket.setTitle(request.getTitle());
        if (request.getDescription() != null)
            ticket.setDescription(request.getDescription());
        if (request.getLocation() != null)
            ticket.setLocation(request.getLocation());
        if (request.getContactPhone() != null)
            ticket.setContactPhone(request.getContactPhone());
        if (request.getContactEmail() != null)
            ticket.setContactEmail(request.getContactEmail());

        ticket = ticketRepository.save(ticket);
        log.info("Ticket updated: id={}", ticketId);

        return ticketMapper.toDto(ticket);
    }

    @Transactional
    public TicketResponseDto updateTicketStatus(UUID ticketId, UpdateTicketStatusRequestDto request,
            UserPrincipal principal) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));

        TicketStatus newStatus = parseTicketStatus(request.getStatus());
        TicketStatus currentStatus = ticket.getStatus();

        // Check authorization BEFORE validating transitions so unauthorized users cannot probe ticket status
        if (principal.getRole() == Role.USER) {
            if (!ticket.getReporter().getId().equals(principal.getId())
                    || newStatus != TicketStatus.CLOSED
                    || currentStatus != TicketStatus.RESOLVED) {
                throw new AccessDeniedException("Users can only close their own resolved tickets");
            }
        }

        // Validate transition
        Set<TicketStatus> allowedTransitions = VALID_TRANSITIONS.get(currentStatus);
        if (allowedTransitions == null || !allowedTransitions.contains(newStatus)) {
            throw new BadRequestException(
                    String.format("Invalid status transition from %s to %s", currentStatus, newStatus));
        }

        // Handle REJECTED status — reason required
        if (newStatus == TicketStatus.REJECTED) {
            if (request.getReason() == null || request.getReason().isBlank()) {
                throw new BadRequestException("Rejection reason is required");
            }
            ticket.setRejectionReason(request.getReason());
        }

        // Handle RESOLVED status — resolution notes
        if (newStatus == TicketStatus.RESOLVED) {
            ticket.setResolutionNotes(request.getResolutionNotes());
            ticket.setResolvedAt(LocalDateTime.now());
        }

        // Clear stale resolution metadata when reopening a RESOLVED ticket
        if (currentStatus == TicketStatus.RESOLVED && newStatus == TicketStatus.IN_PROGRESS) {
            ticket.setResolvedAt(null);
            ticket.setResolutionNotes(null);
        }

        // Track first response (when moving from OPEN to IN_PROGRESS)
        if (currentStatus == TicketStatus.OPEN && newStatus == TicketStatus.IN_PROGRESS) {
            ticket.setFirstResponseAt(LocalDateTime.now());
        }

        ticket.setStatus(newStatus);
        ticket = ticketRepository.save(ticket);
        log.info("Ticket status updated: id={}, {} -> {}", ticketId, currentStatus, newStatus);

        notificationService.sendNotification(ticket.getReporter(), "Ticket Status Updated",
                "Your ticket '" + ticket.getTitle() + "' status changed to " + newStatus,
                NotificationType.TICKET_STATUS_CHANGE, ticket.getId());

        return ticketMapper.toDto(ticket);
    }

    @Transactional
    public TicketResponseDto assignTicket(UUID ticketId, AssignTicketRequestDto request, UserPrincipal principal) {
        // Only ADMIN can assign
        if (principal.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only admins can assign tickets");
        }

        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));

        if (ticket.getStatus() == TicketStatus.CLOSED || ticket.getStatus() == TicketStatus.REJECTED) {
            throw new BadRequestException("Cannot assign a " + ticket.getStatus() + " ticket");
        }

        User assignee = userRepository.findById(request.getAssigneeId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.getAssigneeId()));

        if (assignee.getRole() == Role.USER) {
            throw new BadRequestException("Tickets can only be assigned to TECHNICIAN or ADMIN users");
        }

        ticket.setAssignee(assignee);
        ticket = ticketRepository.save(ticket);
        log.info("Ticket assigned: id={}, assignee={}", ticketId, assignee.getEmail());

        return ticketMapper.toDto(ticket);
    }

    @Transactional
    public TicketAttachmentResponseDto addAttachment(UUID ticketId, MultipartFile file, UserPrincipal principal) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Attachment file must not be empty");
        }

        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));

        // Only admin, reporter, or the assigned technician can add attachments
        boolean isAdmin = principal.getRole() == Role.ADMIN;
        boolean isReporter = ticket.getReporter().getId().equals(principal.getId());
        boolean isAssignedTechnician = principal.getRole() == Role.TECHNICIAN
                && ticket.getAssignee() != null
                && ticket.getAssignee().getId().equals(principal.getId());
        if (!isAdmin && !isReporter && !isAssignedTechnician) {
            throw new AccessDeniedException("You do not have permission to add attachments to this ticket");
        }

        // Check max attachments
        long currentCount = attachmentRepository.countByTicketId(ticketId);
        if (currentCount >= MAX_ATTACHMENTS) {
            throw new BadRequestException("Maximum " + MAX_ATTACHMENTS + " attachments allowed per ticket");
        }

        TicketAttachment attachment = saveAttachment(ticket, file);
        return attachmentMapper.toDto(attachment);
    }

    @Transactional(readOnly = true)
    public DownloadedAttachment downloadAttachment(UUID ticketId, UUID attachmentId, UserPrincipal principal) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));

        if (principal.getRole() == Role.USER && !ticket.getReporter().getId().equals(principal.getId())) {
            throw new AccessDeniedException("You can only download attachments from your own tickets");
        }

        TicketAttachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment", "id", attachmentId));

        if (!attachment.getTicket().getId().equals(ticketId)) {
            throw new BadRequestException("Attachment does not belong to this ticket");
        }

        Resource resource = fileStorageService.loadFileAsResource(attachment.getFilePath());
        String downloadFileName = fileStorageService.sanitizeOriginalFileName(attachment.getFileName());
        String contentType = StringUtils.hasText(attachment.getFileType())
                ? attachment.getFileType()
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        return new DownloadedAttachment(resource, downloadFileName, contentType);
    }

    private TicketAttachment saveAttachment(Ticket ticket, MultipartFile file) {
        String safeFileName = fileStorageService.sanitizeOriginalFileName(file.getOriginalFilename());
        String rawContentType = file.getContentType();
        String safeContentType = StringUtils.hasText(rawContentType)
                ? (rawContentType.length() > 100 ? rawContentType.substring(0, 100) : rawContentType)
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        String filePath = fileStorageService.storeFile(file, ticket.getId());
        registerRollbackCleanup(filePath);

        try {
            TicketAttachment attachment = TicketAttachment.builder()
                    .ticket(ticket)
                    .fileName(safeFileName)
                    .filePath(filePath)
                    .fileType(safeContentType)
                    .fileSize(file.getSize())
                    .build();

            attachment = attachmentRepository.save(attachment);
            ticket.getAttachments().add(attachment);
            log.info("Attachment saved: ticketId={}, fileName={}", ticket.getId(), safeFileName);

            return attachment;
        } catch (RuntimeException e) {
            if (!TransactionSynchronizationManager.isSynchronizationActive()) {
                fileStorageService.deleteFile(filePath);
            }
            throw e;
        }
    }

    private void registerRollbackCleanup(String filePath) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        fileStorageService.deleteFile(filePath);
                    }
                }
            });
        }
    }

    private TicketStatus parseTicketStatus(String value) {
        try {
            return TicketStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid ticket status: " + value);
        }
    }

    private TicketPriority parseTicketPriority(String value) {
        try {
            return TicketPriority.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid ticket priority: " + value);
        }
    }

    private TicketCategory parseTicketCategory(String value) {
        try {
            return TicketCategory.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid ticket category: " + value);
        }
    }
}
