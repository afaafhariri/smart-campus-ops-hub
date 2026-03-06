package com.smartcampusopshub.server.resource.mapper;

import com.smartcampusopshub.server.resource.dto.CreateResourceRequestDto;
import com.smartcampusopshub.server.resource.dto.ResourceResponseDto;
import com.smartcampusopshub.server.resource.entity.BookableResource;
import com.smartcampusopshub.server.resource.enums.ResourceType;
import org.springframework.stereotype.Component;

@Component
public class BookableResourceMapper {

    public BookableResource toEntity(CreateResourceRequestDto dto) {
        return BookableResource.builder()
                .name(dto.getName())
                .type(ResourceType.valueOf(dto.getType()))
                .capacity(dto.getCapacity())
                .location(dto.getLocation())
                .availabilityWindows(dto.getAvailabilityWindows())
                .build();
    }

    public ResourceResponseDto toDto(BookableResource resource) {
        return ResourceResponseDto.builder()
                .id(resource.getId())
                .name(resource.getName())
                .type(resource.getType().name())
                .capacity(resource.getCapacity())
                .location(resource.getLocation())
                .availabilityWindows(resource.getAvailabilityWindows())
                .status(resource.getStatus().name())
                .createdAt(resource.getCreatedAt())
                .updatedAt(resource.getUpdatedAt())
                .build();
    }
}
