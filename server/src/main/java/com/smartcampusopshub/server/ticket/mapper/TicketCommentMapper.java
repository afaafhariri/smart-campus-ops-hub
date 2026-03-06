package com.smartcampusopshub.server.ticket.mapper;

import com.smartcampusopshub.server.ticket.dto.CommentResponseDto;
import com.smartcampusopshub.server.ticket.entity.TicketComment;
import org.springframework.stereotype.Component;

@Component
public class TicketCommentMapper {

    public CommentResponseDto toDto(TicketComment comment) {
        return CommentResponseDto.builder()
                .id(comment.getId())
                .ticketId(comment.getTicket().getId())
                .authorId(comment.getAuthor().getId())
                .authorName(comment.getAuthor().getName())
                .content(comment.getContent())
                .createdAt(comment.getCreatedAt())
                .updatedAt(comment.getUpdatedAt())
                .build();
    }
}
