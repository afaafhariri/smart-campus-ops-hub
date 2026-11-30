package com.smartcampusopshub.server.resource.service;

import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.booking.repository.BookingRepository;
import com.smartcampusopshub.server.common.dto.PagedResponse;
import com.smartcampusopshub.server.common.exception.AccessDeniedException;
import com.smartcampusopshub.server.common.exception.BadRequestException;
import com.smartcampusopshub.server.common.exception.ConflictException;
import com.smartcampusopshub.server.common.exception.ResourceNotFoundException;
import com.smartcampusopshub.server.common.util.PaginationUtil;
import com.smartcampusopshub.server.resource.dto.CreateResourceRequestDto;
import com.smartcampusopshub.server.resource.dto.ResourceResponseDto;
import com.smartcampusopshub.server.resource.dto.UpdateResourceRequestDto;
import com.smartcampusopshub.server.resource.entity.BookableResource;
import com.smartcampusopshub.server.resource.enums.ResourceStatus;
import com.smartcampusopshub.server.resource.enums.ResourceType;
import com.smartcampusopshub.server.resource.mapper.BookableResourceMapper;
import com.smartcampusopshub.server.resource.repository.BookableResourceRepository;
import com.smartcampusopshub.server.resource.util.AvailabilityWindowUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResourceService {

    private final BookableResourceRepository resourceRepository;
    private final BookingRepository bookingRepository;
    private final BookableResourceMapper resourceMapper;

    @Transactional
    public ResourceResponseDto createResource(CreateResourceRequestDto request, UserPrincipal principal) {
        if (principal.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only admins can create resources");
        }

        parseResourceType(request.getType());
        AvailabilityWindowUtil.validateFormat(request.getAvailabilityWindows());

        BookableResource resource = resourceMapper.toEntity(request);
        resource = resourceRepository.save(resource);
        log.info("Resource created: id={}, name={}", resource.getId(), resource.getName());

        return resourceMapper.toDto(resource);
    }

    public ResourceResponseDto getResource(UUID id) {
        BookableResource resource = resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("BookableResource", "id", id));
        return resourceMapper.toDto(resource);
    }

    public PagedResponse<ResourceResponseDto> getResources(
            String type, Integer minCapacity, String location, int page, int size) {

        Pageable pageable = PaginationUtil.createPageRequest(page, size, Sort.by(Sort.Direction.ASC, "name"));
        ResourceType resourceType = type != null ? parseResourceType(type) : null;

        Page<BookableResource> resourcePage = resourceRepository.findWithFilters(
                resourceType, minCapacity, location, pageable);

        List<ResourceResponseDto> content = resourcePage.getContent().stream()
                .map(resourceMapper::toDto)
                .collect(Collectors.toList());

        return PagedResponse.<ResourceResponseDto>builder()
                .content(content)
                .page(resourcePage.getNumber())
                .size(resourcePage.getSize())
                .totalElements(resourcePage.getTotalElements())
                .totalPages(resourcePage.getTotalPages())
                .last(resourcePage.isLast())
                .build();
    }

    @Transactional
    public ResourceResponseDto updateResource(UUID id, UpdateResourceRequestDto request, UserPrincipal principal) {
        if (principal.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only admins can update resources");
        }

        BookableResource resource = resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("BookableResource", "id", id));

        if (request.getName() != null)
            resource.setName(request.getName().trim());
        if (request.getType() != null)
            resource.setType(parseResourceType(request.getType()));
        if (request.getCapacity() != null)
            resource.setCapacity(request.getCapacity());
        if (request.getLocation() != null)
            resource.setLocation(request.getLocation().trim());
        if (request.getAvailabilityWindows() != null) {
            AvailabilityWindowUtil.validateFormat(request.getAvailabilityWindows());
            resource.setAvailabilityWindows(request.getAvailabilityWindows());
        }
        if (request.getStatus() != null)
            resource.setStatus(parseResourceStatus(request.getStatus()));

        resource = resourceRepository.save(resource);
        log.info("Resource updated: id={}", resource.getId());

        return resourceMapper.toDto(resource);
    }

    @Transactional
    public void deleteResource(UUID id, UserPrincipal principal) {
        if (principal.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only admins can delete resources");
        }

        BookableResource resource = resourceRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("BookableResource", "id", id));

        if (bookingRepository.existsByResourceId(id)) {
            throw new ConflictException(
                    "Cannot delete resource with existing bookings. Mark it OUT_OF_SERVICE instead.");
        }

        resourceRepository.delete(resource);
        log.info("Resource deleted: id={}", id);
    }

    private ResourceType parseResourceType(String value) {
        try {
            return ResourceType.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid resource type: " + value);
        }
    }

    private ResourceStatus parseResourceStatus(String value) {
        try {
            return ResourceStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid resource status: " + value);
        }
    }
}
