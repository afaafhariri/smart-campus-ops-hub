package com.smartcampusopshub.server.ticket.dto;

import com.smartcampusopshub.server.auth.dto.UserResponseDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketResponseDto {

    private UUID id;
    private String title;
    private String description;
    private String category;
    private String priority;
    private String status;
    private String location;
    private String contactPhone;
    private String contactEmail;
    private String rejectionReason;
    private String resolutionNotes;
    private UserResponseDto reporter;
    private UserResponseDto assignee;
    private LocalDateTime slaFirstResponseDeadline;
    private LocalDateTime slaResolutionDeadline;
    private LocalDateTime firstResponseAt;
    private LocalDateTime resolvedAt;
    private List<TicketAttachmentResponseDto> attachments;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
