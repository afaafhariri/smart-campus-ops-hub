package com.smartcampusopshub.server.auth.security;

import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.AuthProvider;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OAuth2UserProvisioningService {

    private static final String DEFAULT_NAME_FALLBACK = "Campus User";

    private final UserRepository userRepository;

    @Transactional
    public User provisionGoogleUser(
            String email,
            Object emailVerifiedClaim,
            String providerId,
            String name,
            String givenName,
            String familyName,
            String pictureUrl) {

        if (!StringUtils.hasText(email)) {
            throw oauth2Error("missing_email", "Email address was not provided by OAuth2 provider");
        }

        if (!isEmailVerified(emailVerifiedClaim)) {
            log.warn("Rejected OAuth2 login with unverified email: {}", email);
            throw oauth2Error("unverified_email", "Email address from OAuth2 provider is not verified");
        }

        if (!StringUtils.hasText(providerId)) {
            throw oauth2Error("missing_subject", "User identifier was not provided by OAuth2 provider");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String trimmedProviderId = providerId.trim();
        String resolvedName = resolveDisplayName(name, givenName, familyName, normalizedEmail);

        Optional<User> existingUserOpt = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existingUserOpt.isPresent()) {
            User existingUser = existingUserOpt.get();

            if (existingUser.getProvider() != AuthProvider.GOOGLE) {
                log.warn("Blocked OAuth2 account overwrite for non-Google account: email={}, existingProvider={}",
                        normalizedEmail, existingUser.getProvider());
                throw oauth2Error(
                        "provider_mismatch",
                        "An account with this email already exists using " + existingUser.getProvider()
                                + " authentication. Please sign in with your original method.");
            }

            if (StringUtils.hasText(existingUser.getProviderId())
                    && !existingUser.getProviderId().equals(trimmedProviderId)) {
                log.warn("Blocked OAuth2 login due to providerId mismatch for email={}", normalizedEmail);
                throw oauth2Error("provider_id_mismatch", "Account identity does not match existing OAuth2 user");
            }

            if (StringUtils.hasText(name)) {
                existingUser.setName(name.trim());
            } else if (!StringUtils.hasText(existingUser.getName())) {
                existingUser.setName(resolvedName);
            }

            if (StringUtils.hasText(pictureUrl)) {
                existingUser.setPictureUrl(pictureUrl.trim());
            }

            if (!StringUtils.hasText(existingUser.getProviderId())) {
                existingUser.setProviderId(trimmedProviderId);
            }

            User saved = userRepository.save(existingUser);
            log.info("Updated existing Google OAuth2 user: {}", normalizedEmail);
            return saved;
        }

        User newUser = User.builder()
                .email(normalizedEmail)
                .name(resolvedName)
                .pictureUrl(StringUtils.hasText(pictureUrl) ? pictureUrl.trim() : null)
                .provider(AuthProvider.GOOGLE)
                .providerId(trimmedProviderId)
                .role(Role.USER)
                .build();

        User saved = userRepository.save(newUser);
        log.info("Created new Google OAuth2 user with USER role: {}", normalizedEmail);
        return saved;
    }

    private boolean isEmailVerified(Object claim) {
        if (claim instanceof Boolean b) {
            return b;
        }
        if (claim instanceof String s) {
            return Boolean.parseBoolean(s.trim());
        }
        return false;
    }

    private String resolveDisplayName(String name, String givenName, String familyName, String email) {
        if (StringUtils.hasText(name)) {
            return name.trim();
        }

        StringBuilder combined = new StringBuilder();
        if (StringUtils.hasText(givenName)) {
            combined.append(givenName.trim());
        }
        if (StringUtils.hasText(familyName)) {
            if (!combined.isEmpty()) {
                combined.append(' ');
            }
            combined.append(familyName.trim());
        }
        if (!combined.isEmpty()) {
            return combined.toString();
        }

        int atIndex = email.indexOf('@');
        if (atIndex > 0) {
            String localPart = email.substring(0, atIndex).trim();
            if (StringUtils.hasText(localPart)) {
                return localPart;
            }
        }

        return DEFAULT_NAME_FALLBACK;
    }

    private OAuth2AuthenticationException oauth2Error(String errorCode, String description) {
        return new OAuth2AuthenticationException(new OAuth2Error(errorCode, description, null), description);
    }
}
