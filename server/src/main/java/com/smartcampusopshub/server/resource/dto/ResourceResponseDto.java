package com.smartcampusopshub.server.resource.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class ResourceResponseDto {
    private UUID id;
    private String name;
    private String type;
    private Integer capacity;
    private String location;
    private String availabilityWindows;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
