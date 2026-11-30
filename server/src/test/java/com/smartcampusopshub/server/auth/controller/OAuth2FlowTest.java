package com.smartcampusopshub.server.auth.controller;

import com.smartcampusopshub.server.auth.dto.AuthResponseDto;
import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.AuthProvider;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.mapper.UserMapper;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import com.smartcampusopshub.server.auth.security.JwtTokenProvider;
import com.smartcampusopshub.server.auth.security.OAuth2AuthenticationSuccessHandler;
import com.smartcampusopshub.server.auth.security.OAuth2ExchangeTokenService;
import com.smartcampusopshub.server.auth.security.UserPrincipal;
import com.smartcampusopshub.server.common.dto.ApiResponse;
import com.smartcampusopshub.server.common.exception.UnauthorizedException;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuth2FlowTest {

    private static final String TEST_SECRET = Base64.getEncoder()
            .encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    private Map<UUID, User> usersById;
    private OAuth2ExchangeTokenService exchangeTokenService;
    private JwtTokenProvider jwtTokenProvider;
    private OAuth2AuthenticationSuccessHandler successHandler;
    private OAuth2Controller controller;

    @BeforeEach
    void setUp() {
        usersById = new HashMap<>();
        UserRepository userRepository = (UserRepository) Proxy.newProxyInstance(
                UserRepository.class.getClassLoader(),
                new Class<?>[] { UserRepository.class },
                (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> Optional.ofNullable(usersById.get((UUID) args[0]));
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        exchangeTokenService = new OAuth2ExchangeTokenService(TEST_SECRET);
        jwtTokenProvider = new JwtTokenProvider(TEST_SECRET, 3600000L);
        successHandler = new OAuth2AuthenticationSuccessHandler(exchangeTokenService);
        controller = new OAuth2Controller(exchangeTokenService, userRepository, jwtTokenProvider, new UserMapper());
    }

    @Test
    void successHandlerSetsHttpOnlyCookieAndRedirectsWithoutTokenInUrl() throws Exception {
        User user = User.builder()
                .email("jane@campus.edu")
                .name("Jane Doe")
                .provider(AuthProvider.GOOGLE)
                .role(Role.USER)
                .build();
        user.setId(UUID.randomUUID());
        usersById.put(user.getId(), user);

        UserPrincipal principal = UserPrincipal.create(user);
        TestingAuthenticationToken auth = new TestingAuthenticationToken(principal, null);

        MockHttpServletRequest callbackRequest = new MockHttpServletRequest();
        callbackRequest.setSecure(true);
        MockHttpServletResponse callbackResponse = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(callbackRequest, callbackResponse, auth);

        assertThat(callbackResponse.getRedirectedUrl()).isEqualTo("/oauth2/redirect");
        assertThat(callbackResponse.getRedirectedUrl()).doesNotContain("token=");

        String setCookieHeader = callbackResponse.getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookieHeader)
                .contains(OAuth2ExchangeTokenService.EXCHANGE_COOKIE_NAME + "=")
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Lax")
                .contains("Path=/oauth2");

        String exchangeToken = extractCookieValue(setCookieHeader);

        MockHttpServletRequest redirectRequest = new MockHttpServletRequest();
        redirectRequest.setCookies(new Cookie(OAuth2ExchangeTokenService.EXCHANGE_COOKIE_NAME, exchangeToken));
        MockHttpServletResponse redirectResponse = new MockHttpServletResponse();

        ResponseEntity<ApiResponse<AuthResponseDto>> result =
                controller.handleOAuth2Redirect(redirectRequest, redirectResponse);

        assertThat(result.getStatusCode().value()).isEqualTo(200);
        assertThat(result.getHeaders().getCacheControl()).contains("no-store");
        assertThat(redirectResponse.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");

        AuthResponseDto dto = result.getBody().getData();
        assertThat(dto.getTokenType()).isEqualTo("Bearer");
        assertThat(jwtTokenProvider.validateToken(dto.getAccessToken())).isTrue();
        assertThat(jwtTokenProvider.getUserIdFromToken(dto.getAccessToken())).isEqualTo(user.getId());
        assertThat(dto.getUser().getEmail()).isEqualTo("jane@campus.edu");

        // Replaying the same cookie fails
        assertThatThrownBy(() -> controller.handleOAuth2Redirect(redirectRequest, new MockHttpServletResponse()))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void redirectRejectsMissingExchangeCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> controller.handleOAuth2Redirect(request, response))
                .isInstanceOf(UnauthorizedException.class);
    }

    private String extractCookieValue(String setCookieHeader) {
        String prefix = OAuth2ExchangeTokenService.EXCHANGE_COOKIE_NAME + "=";
        int start = setCookieHeader.indexOf(prefix) + prefix.length();
        int end = setCookieHeader.indexOf(';', start);
        return end > start ? setCookieHeader.substring(start, end) : setCookieHeader.substring(start);
    }
}
