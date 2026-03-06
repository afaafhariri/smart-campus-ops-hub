package com.smartcampusopshub.server.booking.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ReviewBookingRequestDto {

    @NotBlank(message = "Status must be APPROVED or REJECTED")
    private String status;

    private String rejectionReason;
}
