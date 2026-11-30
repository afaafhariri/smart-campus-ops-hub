package com.smartcampusopshub.server.auth.service;

import com.smartcampusopshub.server.auth.dto.AuthResponseDto;
import com.smartcampusopshub.server.auth.dto.LoginRequestDto;
import com.smartcampusopshub.server.auth.dto.SignupRequestDto;
import com.smartcampusopshub.server.auth.dto.UserResponseDto;
import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.AuthProvider;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.mapper.UserMapper;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import com.smartcampusopshub.server.auth.security.JwtTokenProvider;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.common.exception.ConflictException;
import com.smartcampusopshub.server.common.exception.ResourceNotFoundException;
import com.smartcampusopshub.server.common.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthenticationManager authenticationManager;
    private final UserMapper userMapper;

    @Transactional
    public AuthResponseDto signup(SignupRequestDto request) {
        String normalizedEmail = normalizeEmail(request.getEmail());

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Email is already registered: " + normalizedEmail);
        }

        User user = User.builder()
                .name(request.getName().trim())
                .email(normalizedEmail)
                .password(passwordEncoder.encode(request.getPassword()))
                .provider(AuthProvider.LOCAL)
                .role(Role.USER)
                .build();

        user = userRepository.save(user);
        log.info("New user registered: {}", user.getEmail());

        String token = jwtTokenProvider.generateToken(user.getId(), user.getEmail(), user.getRole().name());
        UserResponseDto userDto = userMapper.toDto(user);

        return AuthResponseDto.builder()
                .accessToken(token)
                .user(userDto)
                .build();
    }

    public AuthResponseDto login(LoginRequestDto request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword()));

            UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
            String token = jwtTokenProvider.generateToken(principal.getId(), principal.getEmail(),
                    principal.getRole().name());

            User user = userRepository.findById(principal.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));
            UserResponseDto userDto = userMapper.toDto(user);

            log.info("User logged in: {}", principal.getEmail());

            return AuthResponseDto.builder()
                    .accessToken(token)
                    .user(userDto)
                    .build();
        } catch (BadCredentialsException e) {
            throw new UnauthorizedException("Invalid email or password");
        }
    }

    public UserResponseDto getCurrentUser(UserPrincipal principal) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));
        return userMapper.toDto(user);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
