package com.smartcampusopshub.server.ticket.mapper;

import com.smartcampusopshub.server.auth.mapper.UserMapper;
import com.smartcampusopshub.server.ticket.dto.CreateTicketRequestDto;
import com.smartcampusopshub.server.ticket.dto.TicketAttachmentResponseDto;
import com.smartcampusopshub.server.ticket.dto.TicketResponseDto;
import com.smartcampusopshub.server.ticket.dto.TicketSummaryResponseDto;
import com.smartcampusopshub.server.ticket.entity.Ticket;
import com.smartcampusopshub.server.ticket.enums.TicketCategory;
import com.smartcampusopshub.server.ticket.enums.TicketPriority;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TicketMapper {

    private final UserMapper userMapper;
    private final TicketAttachmentMapper attachmentMapper;

    public Ticket toEntity(CreateTicketRequestDto dto) {
        return Ticket.builder()
                .title(dto.getTitle())
                .description(dto.getDescription())
                .category(TicketCategory.valueOf(dto.getCategory()))
                .priority(TicketPriority.valueOf(dto.getPriority()))
                .location(dto.getLocation())
                .contactPhone(dto.getContactPhone())
                .contactEmail(dto.getContactEmail())
                .build();
    }

    public TicketResponseDto toDto(Ticket ticket) {
        return TicketResponseDto.builder()
                .id(ticket.getId())
                .title(ticket.getTitle())
                .description(ticket.getDescription())
                .category(ticket.getCategory().name())
                .priority(ticket.getPriority().name())
                .status(ticket.getStatus().name())
                .location(ticket.getLocation())
                .contactPhone(ticket.getContactPhone())
                .contactEmail(ticket.getContactEmail())
                .rejectionReason(ticket.getRejectionReason())
                .resolutionNotes(ticket.getResolutionNotes())
                .reporter(userMapper.toDto(ticket.getReporter()))
                .assignee(ticket.getAssignee() != null ? userMapper.toDto(ticket.getAssignee()) : null)
                .slaFirstResponseDeadline(ticket.getSlaFirstResponseDeadline())
                .slaResolutionDeadline(ticket.getSlaResolutionDeadline())
                .firstResponseAt(ticket.getFirstResponseAt())
                .resolvedAt(ticket.getResolvedAt())
                .attachments(ticket.getAttachments() != null
                        ? ticket.getAttachments().stream().map(attachmentMapper::toDto).collect(Collectors.toList())
                        : Collections.emptyList())
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt())
                .build();
    }

    public TicketSummaryResponseDto toSummaryDto(Ticket ticket) {
        return TicketSummaryResponseDto.builder()
                .id(ticket.getId())
                .title(ticket.getTitle())
                .category(ticket.getCategory().name())
                .priority(ticket.getPriority().name())
                .status(ticket.getStatus().name())
                .location(ticket.getLocation())
                .reporterName(ticket.getReporter().getName())
                .assigneeName(ticket.getAssignee() != null ? ticket.getAssignee().getName() : null)
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt())
                .build();
    }
}
