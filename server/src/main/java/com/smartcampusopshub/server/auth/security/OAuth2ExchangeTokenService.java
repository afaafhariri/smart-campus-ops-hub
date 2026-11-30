package com.smartcampusopshub.server.auth.security;

import com.smartcampusopshub.server.common.exception.UnauthorizedException;
import io.jsonwebtoken.io.Decoders;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Issues and consumes short-lived, single-use, HMAC-signed exchange tokens used to
 * hand off an OAuth2 login from the callback handler to {@code /oauth2/redirect}
 * via an HttpOnly cookie instead of exposing JWTs in redirect URL query parameters.
 */
@Slf4j
@Service
public class OAuth2ExchangeTokenService {

    public static final String EXCHANGE_COOKIE_NAME = "oauth2_exchange_token";
    public static final int EXCHANGE_TOKEN_TTL_SECONDS = 60;

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String KEY_PURPOSE_PREFIX = "oauth2-exchange:";

    private final byte[] hmacKey;
    private final Clock clock;
    private final ConcurrentHashMap<String, Instant> consumedTokenIds = new ConcurrentHashMap<>();

    public OAuth2ExchangeTokenService(@Value("${app.jwt.secret}") String jwtSecret) {
        this(jwtSecret, Clock.systemUTC());
    }

    OAuth2ExchangeTokenService(String jwtSecret, Clock clock) {
        this.hmacKey = deriveKey(Decoders.BASE64.decode(jwtSecret));
        this.clock = clock;
    }

    public String createExchangeToken(UUID userId) {
        String jti = UUID.randomUUID().toString();
        long expiresAtEpochSeconds = clock.instant().plusSeconds(EXCHANGE_TOKEN_TTL_SECONDS).getEpochSecond();
        String payload = userId + ":" + jti + ":" + expiresAtEpochSeconds;
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signature = sign(encodedPayload);
        return encodedPayload + "." + signature;
    }

    public UUID consumeExchangeToken(String token) {
        if (!StringUtils.hasText(token)) {
            throw new UnauthorizedException("Missing OAuth2 exchange token");
        }

        int dotIndex = token.indexOf('.');
        if (dotIndex <= 0 || dotIndex == token.length() - 1 || token.indexOf('.', dotIndex + 1) != -1) {
            throw new UnauthorizedException("Invalid OAuth2 exchange token");
        }

        String encodedPayload = token.substring(0, dotIndex);
        String providedSignature = token.substring(dotIndex + 1);
        String expectedSignature = sign(encodedPayload);

        if (!MessageDigest.isEqual(
                providedSignature.getBytes(StandardCharsets.UTF_8),
                expectedSignature.getBytes(StandardCharsets.UTF_8))) {
            log.warn("Rejected OAuth2 exchange token with invalid signature");
            throw new UnauthorizedException("Invalid OAuth2 exchange token");
        }

        String decodedPayload;
        try {
            decodedPayload = new String(Base64.getUrlDecoder().decode(encodedPayload), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new UnauthorizedException("Invalid OAuth2 exchange token");
        }

        String[] parts = decodedPayload.split(":");
        if (parts.length != 3) {
            throw new UnauthorizedException("Invalid OAuth2 exchange token");
        }

        UUID userId;
        String jti = parts[1];
        Instant expiresAt;
        try {
            userId = UUID.fromString(parts[0]);
            UUID.fromString(jti);
            expiresAt = Instant.ofEpochSecond(Long.parseLong(parts[2]));
        } catch (IllegalArgumentException e) {
            throw new UnauthorizedException("Invalid OAuth2 exchange token");
        }

        Instant now = clock.instant();
        if (!now.isBefore(expiresAt)) {
            log.warn("Rejected expired OAuth2 exchange token: jti={}", jti);
            throw new UnauthorizedException("OAuth2 exchange token has expired");
        }

        evictExpiredConsumedTokens(now);
        if (consumedTokenIds.putIfAbsent(jti, expiresAt) != null) {
            log.warn("Rejected replayed OAuth2 exchange token: jti={}", jti);
            throw new UnauthorizedException("OAuth2 exchange token has already been used");
        }

        return userId;
    }

    private void evictExpiredConsumedTokens(Instant now) {
        consumedTokenIds.entrySet().removeIf(entry -> !now.isBefore(entry.getValue()));
    }

    private byte[] deriveKey(byte[] secretBytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(KEY_PURPOSE_PREFIX.getBytes(StandardCharsets.UTF_8));
            return digest.digest(secretBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(hmacKey, HMAC_ALGORITHM));
            byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign OAuth2 exchange token", e);
        }
    }
}
