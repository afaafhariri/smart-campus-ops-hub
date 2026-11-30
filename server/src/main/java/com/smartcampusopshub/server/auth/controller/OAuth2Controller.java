package com.smartcampusopshub.server.auth.controller;

import com.smartcampusopshub.server.auth.dto.AuthResponseDto;
import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.mapper.UserMapper;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import com.smartcampusopshub.server.auth.security.JwtTokenProvider;
import com.smartcampusopshub.server.auth.security.OAuth2ExchangeTokenService;
import com.smartcampusopshub.server.common.dto.ApiResponse;
import com.smartcampusopshub.server.common.exception.UnauthorizedException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/oauth2")
@RequiredArgsConstructor
public class OAuth2Controller {

    private final OAuth2ExchangeTokenService exchangeTokenService;
    private final UserRepository userRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserMapper userMapper;

    @GetMapping("/redirect")
    public ResponseEntity<ApiResponse<AuthResponseDto>> handleOAuth2Redirect(
            HttpServletRequest request,
            HttpServletResponse response) {
        String exchangeToken = extractExchangeCookie(request);
        clearExchangeCookie(request, response);

        UUID userId = exchangeTokenService.consumeExchangeToken(exchangeToken);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));

        String accessToken = jwtTokenProvider.generateToken(
                user.getId(),
                user.getEmail(),
                user.getRole().name());

        AuthResponseDto authResponse = AuthResponseDto.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .user(userMapper.toDto(user))
                .build();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(ApiResponse.success("OAuth2 login successful", authResponse));
    }

    private String extractExchangeCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (OAuth2ExchangeTokenService.EXCHANGE_COOKIE_NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void clearExchangeCookie(HttpServletRequest request, HttpServletResponse response) {
        ResponseCookie clearedCookie = ResponseCookie
                .from(OAuth2ExchangeTokenService.EXCHANGE_COOKIE_NAME, "")
                .path("/oauth2")
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, clearedCookie.toString());
    }
}
