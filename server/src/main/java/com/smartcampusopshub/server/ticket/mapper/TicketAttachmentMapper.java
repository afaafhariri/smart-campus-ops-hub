package com.smartcampusopshub.server.ticket.mapper;

import com.smartcampusopshub.server.ticket.dto.TicketAttachmentResponseDto;
import com.smartcampusopshub.server.ticket.entity.TicketAttachment;
import org.springframework.stereotype.Component;

@Component
public class TicketAttachmentMapper {

    public TicketAttachmentResponseDto toDto(TicketAttachment attachment) {
        return TicketAttachmentResponseDto.builder()
                .id(attachment.getId())
                .fileName(attachment.getFileName())
                .fileType(attachment.getFileType())
                .fileSize(attachment.getFileSize())
                .downloadUrl("/api/v1/tickets/" + attachment.getTicket().getId() + "/attachments/" + attachment.getId())
                .createdAt(attachment.getCreatedAt())
                .build();
    }
}
