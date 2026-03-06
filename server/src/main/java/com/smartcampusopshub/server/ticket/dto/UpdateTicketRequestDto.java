package com.smartcampusopshub.server.ticket.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTicketRequestDto {

    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    private String description;

    private String location;

    @Size(max = 50, message = "Contact phone must not exceed 50 characters")
    private String contactPhone;

    @Email(message = "Contact email must be valid")
    private String contactEmail;
}
