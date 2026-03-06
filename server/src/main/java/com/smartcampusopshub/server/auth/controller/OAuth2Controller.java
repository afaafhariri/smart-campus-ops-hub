package com.smartcampusopshub.server.auth.controller;

import com.smartcampusopshub.server.auth.dto.AuthResponseDto;
import com.smartcampusopshub.server.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/oauth2")
public class OAuth2Controller {

    @GetMapping("/redirect")
    public ResponseEntity<ApiResponse<AuthResponseDto>> handleOAuth2Redirect(@RequestParam String token) {
        AuthResponseDto response = AuthResponseDto.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .build();
        return ResponseEntity.ok(ApiResponse.success("OAuth2 login successful", response));
    }
}
