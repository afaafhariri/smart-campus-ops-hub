package com.smartcampusopshub.server.ticket.service;

import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.common.dto.PagedResponse;
import com.smartcampusopshub.server.common.exception.AccessDeniedException;
import com.smartcampusopshub.server.common.exception.ResourceNotFoundException;
import com.smartcampusopshub.server.common.util.PaginationUtil;
import com.smartcampusopshub.server.ticket.dto.CommentResponseDto;
import com.smartcampusopshub.server.ticket.dto.CreateCommentRequestDto;
import com.smartcampusopshub.server.ticket.dto.UpdateCommentRequestDto;
import com.smartcampusopshub.server.ticket.entity.Ticket;
import com.smartcampusopshub.server.ticket.entity.TicketComment;
import com.smartcampusopshub.server.ticket.mapper.TicketCommentMapper;
import com.smartcampusopshub.server.ticket.repository.TicketCommentRepository;
import com.smartcampusopshub.server.ticket.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampusopshub.server.notification.service.NotificationService;
import com.smartcampusopshub.server.notification.enums.NotificationType;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketCommentService {

    private final TicketCommentRepository commentRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final TicketCommentMapper commentMapper;
    private final NotificationService notificationService;

    @Transactional
    public CommentResponseDto addComment(UUID ticketId, CreateCommentRequestDto request, UserPrincipal principal) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));

        if (principal.getRole() == Role.USER && !ticket.getReporter().getId().equals(principal.getId())) {
            throw new AccessDeniedException("You can only comment on your own tickets");
        }

        User author = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));

        TicketComment comment = TicketComment.builder()
                .ticket(ticket)
                .author(author)
                .content(request.getContent())
                .build();

        comment = commentRepository.save(comment);
        log.info("Comment added: ticketId={}, authorId={}", ticketId, principal.getId());

        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.TECHNICIAN) {
            if (!ticket.getReporter().getId().equals(principal.getId())) {
                notificationService.sendNotification(ticket.getReporter(), "New Comment on Ticket",
                        "A staff member has commented on your ticket: " + ticket.getTitle(),
                        NotificationType.TICKET_NEW_COMMENT, ticket.getId());
            }
        } else if (principal.getRole() == Role.USER && ticket.getAssignee() != null) {
            notificationService.sendNotification(ticket.getAssignee(), "New Comment on Assigned Ticket",
                    "User has commented on ticket: " + ticket.getTitle(),
                    NotificationType.TICKET_NEW_COMMENT, ticket.getId());
        }

        return commentMapper.toDto(comment);
    }

    @Transactional
    public CommentResponseDto updateComment(UUID ticketId, UUID commentId, UpdateCommentRequestDto request,
            UserPrincipal principal) {
        TicketComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", "id", commentId));

        if (!comment.getTicket().getId().equals(ticketId)) {
            throw new ResourceNotFoundException("Comment", "id", commentId);
        }

        // Only the author can edit their comment
        if (!comment.getAuthor().getId().equals(principal.getId())) {
            throw new AccessDeniedException("You can only edit your own comments");
        }

        comment.setContent(request.getContent());
        comment = commentRepository.save(comment);
        log.info("Comment updated: commentId={}, authorId={}", commentId, principal.getId());

        return commentMapper.toDto(comment);
    }

    @Transactional
    public void deleteComment(UUID ticketId, UUID commentId, UserPrincipal principal) {
        TicketComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", "id", commentId));

        if (!comment.getTicket().getId().equals(ticketId)) {
            throw new ResourceNotFoundException("Comment", "id", commentId);
        }

        // Author or ADMIN can delete
        boolean isAuthor = comment.getAuthor().getId().equals(principal.getId());
        boolean isAdmin = principal.getRole() == Role.ADMIN;

        if (!isAuthor && !isAdmin) {
            throw new AccessDeniedException("You can only delete your own comments");
        }

        commentRepository.delete(comment);
        log.info("Comment deleted: commentId={}, by userId={}", commentId, principal.getId());
    }

    @Transactional(readOnly = true)
    public PagedResponse<CommentResponseDto> getComments(UUID ticketId, int page, int size, UserPrincipal principal) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));

        if (principal.getRole() == Role.USER && !ticket.getReporter().getId().equals(principal.getId())) {
            throw new AccessDeniedException("You can only view comments on your own tickets");
        }

        Pageable pageable = PaginationUtil.createPageRequest(page, size);
        Page<TicketComment> commentPage = commentRepository.findByTicketIdOrderByCreatedAtAsc(ticketId, pageable);

        List<CommentResponseDto> content = commentPage.getContent().stream()
                .map(commentMapper::toDto)
                .collect(Collectors.toList());

        return PagedResponse.<CommentResponseDto>builder()
                .content(content)
                .page(commentPage.getNumber())
                .size(commentPage.getSize())
                .totalElements(commentPage.getTotalElements())
                .totalPages(commentPage.getTotalPages())
                .last(commentPage.isLast())
                .build();
    }
}
