package com.smartcampusopshub.server.auth.security;

import com.smartcampusopshub.server.common.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuth2ExchangeTokenServiceTest {

    private static final String TEST_SECRET = Base64.getEncoder()
            .encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @Test
    void createAndConsumeExchangeTokenSucceedsOnceAndRejectsReplay() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC);
        OAuth2ExchangeTokenService service = new OAuth2ExchangeTokenService(TEST_SECRET, clock);
        UUID userId = UUID.randomUUID();

        String token = service.createExchangeToken(userId);
        UUID consumedUserId = service.consumeExchangeToken(token);

        assertThat(consumedUserId).isEqualTo(userId);
        assertThatThrownBy(() -> service.consumeExchangeToken(token))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("already been used");
    }

    @Test
    void consumeRejectsExpiredToken() {
        Instant issuedAt = Instant.parse("2026-11-30T12:00:00Z");
        OAuth2ExchangeTokenService issuer = new OAuth2ExchangeTokenService(
                TEST_SECRET, Clock.fixed(issuedAt, ZoneOffset.UTC));
        OAuth2ExchangeTokenService consumer = new OAuth2ExchangeTokenService(
                TEST_SECRET, Clock.fixed(issuedAt.plusSeconds(61), ZoneOffset.UTC));

        String token = issuer.createExchangeToken(UUID.randomUUID());

        assertThatThrownBy(() -> consumer.consumeExchangeToken(token))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void consumeRejectsTamperedOrMissingToken() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC);
        OAuth2ExchangeTokenService service = new OAuth2ExchangeTokenService(TEST_SECRET, clock);

        String token = service.createExchangeToken(UUID.randomUUID());
        String tampered = token.substring(0, token.length() - 2) + "XX";

        assertThatThrownBy(() -> service.consumeExchangeToken(null))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.consumeExchangeToken(""))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.consumeExchangeToken("not-a-valid-token"))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.consumeExchangeToken(tampered))
                .isInstanceOf(UnauthorizedException.class);
    }
}
