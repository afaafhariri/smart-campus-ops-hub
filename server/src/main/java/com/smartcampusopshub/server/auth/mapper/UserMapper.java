package com.smartcampusopshub.server.auth.mapper;

import com.smartcampusopshub.server.auth.dto.UserResponseDto;
import com.smartcampusopshub.server.auth.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponseDto toDto(User user) {
        return UserResponseDto.builder()
                .id(user.getId())
                .email(user.getEmail())
                .name(user.getName())
                .pictureUrl(user.getPictureUrl())
                .role(user.getRole().name())
                .build();
    }
}
