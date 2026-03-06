package com.smartcampusopshub.server.auth.controller;

import com.smartcampusopshub.server.auth.dto.AuthResponseDto;
import com.smartcampusopshub.server.auth.dto.LoginRequestDto;
import com.smartcampusopshub.server.auth.dto.SignupRequestDto;
import com.smartcampusopshub.server.auth.dto.UserResponseDto;
import com.smartcampusopshub.server.auth.security.CurrentUser;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.auth.service.AuthService;
import com.smartcampusopshub.server.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<AuthResponseDto>> signup(@Valid @RequestBody SignupRequestDto request) {
        log.info("Signup request for email: {}", request.getEmail());
        AuthResponseDto response = authService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User registered successfully", response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponseDto>> login(@Valid @RequestBody LoginRequestDto request) {
        log.info("Login request for email: {}", request.getEmail());
        AuthResponseDto response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success("Login successful", response));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponseDto>> getCurrentUser(@CurrentUser UserPrincipal principal) {
        UserResponseDto response = authService.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Current user retrieved successfully", response));
    }
}
