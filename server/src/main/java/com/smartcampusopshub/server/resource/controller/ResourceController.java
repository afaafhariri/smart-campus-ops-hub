package com.smartcampusopshub.server.resource.controller;

import com.smartcampusopshub.server.auth.security.CurrentUser;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.common.dto.ApiResponse;
import com.smartcampusopshub.server.common.dto.PagedResponse;
import com.smartcampusopshub.server.resource.dto.CreateResourceRequestDto;
import com.smartcampusopshub.server.resource.dto.ResourceResponseDto;
import com.smartcampusopshub.server.resource.dto.UpdateResourceRequestDto;
import com.smartcampusopshub.server.resource.service.ResourceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/resources")
@RequiredArgsConstructor
public class ResourceController {

    private final ResourceService resourceService;

    @PostMapping
    public ResponseEntity<ApiResponse<ResourceResponseDto>> createResource(
            @Valid @RequestBody CreateResourceRequestDto request,
            @CurrentUser UserPrincipal principal) {
        log.info("Create resource request from user: {}", principal.getEmail());
        ResourceResponseDto response = resourceService.createResource(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Resource created successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ResourceResponseDto>> getResource(
            @PathVariable UUID id) {
        ResourceResponseDto response = resourceService.getResource(id);
        return ResponseEntity.ok(ApiResponse.success("Resource retrieved successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<ResourceResponseDto>>> getResources(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Integer minCapacity,
            @RequestParam(required = false) String location,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        PagedResponse<ResourceResponseDto> response = resourceService.getResources(type, minCapacity, location, page,
                size);
        return ResponseEntity.ok(ApiResponse.success("Resources retrieved successfully", response));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<ResourceResponseDto>> updateResource(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateResourceRequestDto request,
            @CurrentUser UserPrincipal principal) {
        log.info("Update resource request: id={}", id);
        ResourceResponseDto response = resourceService.updateResource(id, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Resource updated successfully", response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteResource(
            @PathVariable UUID id,
            @CurrentUser UserPrincipal principal) {
        log.info("Delete resource request: id={}", id);
        resourceService.deleteResource(id, principal);
        return ResponseEntity.ok(ApiResponse.success("Resource deleted successfully", null));
    }
}
