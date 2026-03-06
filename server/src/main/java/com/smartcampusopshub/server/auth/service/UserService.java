package com.smartcampusopshub.server.auth.service;

import com.smartcampusopshub.server.auth.dto.UserResponseDto;
import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.mapper.UserMapper;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import com.smartcampusopshub.server.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public List<UserResponseDto> getAllUsers() {
        return userRepository.findAll().stream()
                .map(userMapper::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public UserResponseDto updateUserRole(UUID userId, String roleName) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        Role newRole = Role.valueOf(roleName);
        user.setRole(newRole);
        user = userRepository.save(user);
        log.info("Updated role for user {} to {}", user.getEmail(), newRole);

        return userMapper.toDto(user);
    }
}
