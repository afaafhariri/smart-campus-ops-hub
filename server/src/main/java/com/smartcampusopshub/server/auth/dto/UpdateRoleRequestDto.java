package com.smartcampusopshub.server.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRoleRequestDto {

    @NotBlank(message = "Role is required")
    @Pattern(regexp = "USER|ADMIN|TECHNICIAN", message = "Role must be USER, ADMIN, or TECHNICIAN")
    private String role;
}
