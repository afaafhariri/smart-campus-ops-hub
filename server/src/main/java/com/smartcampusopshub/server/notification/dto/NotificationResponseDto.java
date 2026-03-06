package com.smartcampusopshub.server.notification.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class NotificationResponseDto {
    private UUID id;
    private String title;
    private String message;
    private String type;
    private boolean read;
    private UUID referenceId;
    private LocalDateTime createdAt;
}
