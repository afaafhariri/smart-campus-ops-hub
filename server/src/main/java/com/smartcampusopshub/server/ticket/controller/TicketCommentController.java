package com.smartcampusopshub.server.ticket.controller;

import com.smartcampusopshub.server.auth.security.CurrentUser;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.common.dto.ApiResponse;
import com.smartcampusopshub.server.common.dto.PagedResponse;
import com.smartcampusopshub.server.ticket.dto.CommentResponseDto;
import com.smartcampusopshub.server.ticket.dto.CreateCommentRequestDto;
import com.smartcampusopshub.server.ticket.dto.UpdateCommentRequestDto;
import com.smartcampusopshub.server.ticket.service.TicketCommentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/v1/tickets/{ticketId}/comments")
@RequiredArgsConstructor
public class TicketCommentController {

    private final TicketCommentService commentService;

    @PostMapping
    public ResponseEntity<ApiResponse<CommentResponseDto>> addComment(
            @PathVariable UUID ticketId,
            @Valid @RequestBody CreateCommentRequestDto request,
            @CurrentUser UserPrincipal principal) {
        log.info("Add comment to ticket: ticketId={}, userId={}", ticketId, principal.getId());
        CommentResponseDto response = commentService.addComment(ticketId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Comment added successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<CommentResponseDto>>> getComments(
            @PathVariable UUID ticketId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserPrincipal principal) {
        PagedResponse<CommentResponseDto> response = commentService.getComments(ticketId, page, size, principal);
        return ResponseEntity.ok(ApiResponse.success("Comments retrieved successfully", response));
    }

    @PatchMapping("/{commentId}")
    public ResponseEntity<ApiResponse<CommentResponseDto>> updateComment(
            @PathVariable UUID ticketId,
            @PathVariable UUID commentId,
            @Valid @RequestBody UpdateCommentRequestDto request,
            @CurrentUser UserPrincipal principal) {
        log.info("Update comment: ticketId={}, commentId={}", ticketId, commentId);
        CommentResponseDto response = commentService.updateComment(ticketId, commentId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Comment updated successfully", response));
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<ApiResponse<Void>> deleteComment(
            @PathVariable UUID ticketId,
            @PathVariable UUID commentId,
            @CurrentUser UserPrincipal principal) {
        log.info("Delete comment: ticketId={}, commentId={}", ticketId, commentId);
        commentService.deleteComment(ticketId, commentId, principal);
        return ResponseEntity.ok(ApiResponse.success("Comment deleted successfully"));
    }
}
