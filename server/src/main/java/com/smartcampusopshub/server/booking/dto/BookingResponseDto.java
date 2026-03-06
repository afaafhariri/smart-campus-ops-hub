package com.smartcampusopshub.server.booking.dto;

import com.smartcampusopshub.server.auth.dto.UserResponseDto;
import com.smartcampusopshub.server.resource.dto.ResourceResponseDto;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class BookingResponseDto {
    private UUID id;
    private ResourceResponseDto resource;
    private UserResponseDto user;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String purpose;
    private Integer expectedAttendees;
    private String status;
    private String rejectionReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
