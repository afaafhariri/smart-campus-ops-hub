package com.smartcampusopshub.server.auth.controller;

import com.smartcampusopshub.server.auth.dto.UpdateRoleRequestDto;
import com.smartcampusopshub.server.auth.dto.UserResponseDto;
import com.smartcampusopshub.server.auth.service.UserService;
import com.smartcampusopshub.server.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<UserResponseDto>>> getAllUsers() {
        log.info("Admin request to list all users");
        List<UserResponseDto> users = userService.getAllUsers();
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", users));
    }

    @PatchMapping("/{uuid}/role")
    public ResponseEntity<ApiResponse<UserResponseDto>> updateUserRole(
            @PathVariable UUID uuid,
            @Valid @RequestBody UpdateRoleRequestDto request) {
        log.info("Admin request to update role for user {} to {}", uuid, request.getRole());
        UserResponseDto user = userService.updateUserRole(uuid, request.getRole());
        return ResponseEntity.ok(ApiResponse.success("User role updated successfully", user));
    }
}
