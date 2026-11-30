package com.smartcampusopshub.server.ticket.controller;

import com.smartcampusopshub.server.auth.security.CurrentUser;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.common.dto.ApiResponse;
import com.smartcampusopshub.server.common.dto.PagedResponse;
import com.smartcampusopshub.server.ticket.dto.AssignTicketRequestDto;
import com.smartcampusopshub.server.ticket.dto.CreateTicketRequestDto;
import com.smartcampusopshub.server.ticket.dto.DownloadedAttachment;
import com.smartcampusopshub.server.ticket.dto.TicketAttachmentResponseDto;
import com.smartcampusopshub.server.ticket.dto.TicketResponseDto;
import com.smartcampusopshub.server.ticket.dto.TicketSummaryResponseDto;
import com.smartcampusopshub.server.ticket.dto.UpdateTicketRequestDto;
import com.smartcampusopshub.server.ticket.dto.UpdateTicketStatusRequestDto;
import com.smartcampusopshub.server.ticket.service.TicketService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<TicketResponseDto>> createTicket(
            @Valid @RequestPart("ticket") CreateTicketRequestDto request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files,
            @CurrentUser UserPrincipal principal) {
        log.info("Create ticket request from user: {}", principal.getEmail());
        TicketResponseDto response = ticketService.createTicket(request, files, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Ticket created successfully", response));
    }

    @GetMapping("/{uuid}")
    public ResponseEntity<ApiResponse<TicketResponseDto>> getTicket(
            @PathVariable UUID uuid,
            @CurrentUser UserPrincipal principal) {
        TicketResponseDto response = ticketService.getTicket(uuid, principal);
        return ResponseEntity.ok(ApiResponse.success("Ticket retrieved successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<TicketSummaryResponseDto>>> getTickets(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) UUID reporterId,
            @RequestParam(required = false) UUID assigneeId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @CurrentUser UserPrincipal principal) {
        PagedResponse<TicketSummaryResponseDto> response = ticketService.getTickets(
                status, priority, category, reporterId, assigneeId, page, size, principal);
        return ResponseEntity.ok(ApiResponse.success("Tickets retrieved successfully", response));
    }

    @PatchMapping("/{uuid}")
    public ResponseEntity<ApiResponse<TicketResponseDto>> updateTicket(
            @PathVariable UUID uuid,
            @Valid @RequestBody UpdateTicketRequestDto request,
            @CurrentUser UserPrincipal principal) {
        log.info("Update ticket request: id={}", uuid);
        TicketResponseDto response = ticketService.updateTicket(uuid, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Ticket updated successfully", response));
    }

    @PatchMapping("/{uuid}/status")
    public ResponseEntity<ApiResponse<TicketResponseDto>> updateTicketStatus(
            @PathVariable UUID uuid,
            @Valid @RequestBody UpdateTicketStatusRequestDto request,
            @CurrentUser UserPrincipal principal) {
        log.info("Update ticket status: id={}, status={}", uuid, request.getStatus());
        TicketResponseDto response = ticketService.updateTicketStatus(uuid, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Ticket status updated successfully", response));
    }

    @PatchMapping("/{uuid}/assign")
    public ResponseEntity<ApiResponse<TicketResponseDto>> assignTicket(
            @PathVariable UUID uuid,
            @Valid @RequestBody AssignTicketRequestDto request,
            @CurrentUser UserPrincipal principal) {
        log.info("Assign ticket: id={}, assigneeId={}", uuid, request.getAssigneeId());
        TicketResponseDto response = ticketService.assignTicket(uuid, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Ticket assigned successfully", response));
    }

    @PostMapping("/{uuid}/attachments")
    public ResponseEntity<ApiResponse<TicketAttachmentResponseDto>> addAttachment(
            @PathVariable UUID uuid,
            @RequestParam("file") MultipartFile file,
            @CurrentUser UserPrincipal principal) {
        log.info("Add attachment to ticket: id={}", uuid);
        TicketAttachmentResponseDto response = ticketService.addAttachment(uuid, file, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Attachment uploaded successfully", response));
    }

    @GetMapping("/{uuid}/attachments/{attachmentId}")
    public ResponseEntity<Resource> downloadAttachment(
            @PathVariable UUID uuid,
            @PathVariable UUID attachmentId,
            @CurrentUser UserPrincipal principal) {
        DownloadedAttachment downloaded = ticketService.downloadAttachment(uuid, attachmentId, principal);
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(downloaded.contentType());
        } catch (InvalidMediaTypeException e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        ContentDisposition contentDisposition = ContentDisposition.attachment()
                .filename(downloaded.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(downloaded.resource());
    }
}
