package com.smartcampusopshub.server.resource.dto;

import lombok.Data;

@Data
public class UpdateResourceRequestDto {
    private String name;
    private String type;
    private Integer capacity;
    private String location;
    private String availabilityWindows;
    private String status;
}
