package com.smartcampusopshub.server.resource.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateResourceRequestDto {

    @Pattern(regexp = ".*\\S.*", message = "Name must not be blank")
    @Size(max = 255, message = "Name must not exceed 255 characters")
    private String name;

    @Pattern(regexp = "LECTURE_HALL|LAB|MEETING_ROOM|EQUIPMENT", message = "Type must be LECTURE_HALL, LAB, MEETING_ROOM, or EQUIPMENT")
    private String type;

    @Min(value = 1, message = "Capacity must be at least 1")
    private Integer capacity;

    @Pattern(regexp = ".*\\S.*", message = "Location must not be blank")
    @Size(max = 255, message = "Location must not exceed 255 characters")
    private String location;

    @Size(max = 255, message = "Availability windows must not exceed 255 characters")
    private String availabilityWindows;

    @Pattern(regexp = "ACTIVE|OUT_OF_SERVICE", message = "Status must be ACTIVE or OUT_OF_SERVICE")
    private String status;
}
