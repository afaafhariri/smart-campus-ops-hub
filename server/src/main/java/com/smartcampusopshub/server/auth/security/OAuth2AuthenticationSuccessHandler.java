package com.smartcampusopshub.server.auth.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2AuthenticationSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final OAuth2ExchangeTokenService exchangeTokenService;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException {
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();

        String exchangeToken = exchangeTokenService.createExchangeToken(principal.getId());

        ResponseCookie exchangeCookie = ResponseCookie
                .from(OAuth2ExchangeTokenService.EXCHANGE_COOKIE_NAME, exchangeToken)
                .path("/oauth2")
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .maxAge(OAuth2ExchangeTokenService.EXCHANGE_TOKEN_TTL_SECONDS)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, exchangeCookie.toString());

        log.info("OAuth2 login successful for user: {}", principal.getEmail());

        getRedirectStrategy().sendRedirect(request, response, "/oauth2/redirect");
    }
}
