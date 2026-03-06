package com.smartcampusopshub.server.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDto {

    private String accessToken;
    @Builder.Default
    private String tokenType = "Bearer";
    private UserResponseDto user;
}
