package com.smartcampusopshub.server.notification.service;

import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.common.dto.PagedResponse;
import com.smartcampusopshub.server.common.exception.AccessDeniedException;
import com.smartcampusopshub.server.common.exception.ResourceNotFoundException;
import com.smartcampusopshub.server.notification.dto.NotificationResponseDto;
import com.smartcampusopshub.server.notification.entity.Notification;
import com.smartcampusopshub.server.notification.enums.NotificationType;
import com.smartcampusopshub.server.notification.mapper.NotificationMapper;
import com.smartcampusopshub.server.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;

    @Transactional
    public void sendNotification(User user, String title, String message, NotificationType type, UUID referenceId) {
        Notification notification = Notification.builder()
                .user(user)
                .title(title)
                .message(message)
                .type(type)
                .referenceId(referenceId)
                .read(false)
                .build();

        notificationRepository.save(notification);
        log.info("Notification sent to user {}: {}", user.getEmail(), title);
    }

    public PagedResponse<NotificationResponseDto> getUserNotifications(
            UserPrincipal principal, Boolean unreadOnly, int page, int size) {

        Pageable pageable = PageRequest.of(page, size);
        Page<Notification> notificationPage;

        if (Boolean.TRUE.equals(unreadOnly)) {
            notificationPage = notificationRepository.findByUserIdAndReadOrderByCreatedAtDesc(
                    principal.getId(), false, pageable);
        } else {
            notificationPage = notificationRepository.findByUserIdOrderByCreatedAtDesc(
                    principal.getId(), pageable);
        }

        List<NotificationResponseDto> content = notificationPage.getContent().stream()
                .map(notificationMapper::toDto)
                .collect(Collectors.toList());

        return PagedResponse.<NotificationResponseDto>builder()
                .content(content)
                .page(notificationPage.getNumber())
                .size(notificationPage.getSize())
                .totalElements(notificationPage.getTotalElements())
                .totalPages(notificationPage.getTotalPages())
                .last(notificationPage.isLast())
                .build();
    }

    public long getUnreadCount(UserPrincipal principal) {
        return notificationRepository.countByUserIdAndReadFalse(principal.getId());
    }

    @Transactional
    public NotificationResponseDto markAsRead(UUID notificationId, UserPrincipal principal) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", notificationId));

        if (!notification.getUser().getId().equals(principal.getId())) {
            throw new AccessDeniedException("You can only access your own notifications");
        }

        notification.setRead(true);
        notification = notificationRepository.save(notification);

        return notificationMapper.toDto(notification);
    }

    @Transactional
    public void markAllAsRead(UserPrincipal principal) {
        // Optimized way: use @Modifying query in repository or fetch and update
        // For simplicity with JpaRepository here:
        int pageSize = 100;
        int page = 0;
        Page<Notification> unreadPage;

        do {
            unreadPage = notificationRepository.findByUserIdAndReadOrderByCreatedAtDesc(
                    principal.getId(), false, PageRequest.of(page, pageSize));

            unreadPage.getContent().forEach(n -> n.setRead(true));
            notificationRepository.saveAll(unreadPage.getContent());
            page++;
        } while (unreadPage.hasNext());

        log.info("Marked all notifications as read for user {}", principal.getEmail());
    }
}
