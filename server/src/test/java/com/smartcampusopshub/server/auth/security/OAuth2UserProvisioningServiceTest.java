package com.smartcampusopshub.server.auth.security;

import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.AuthProvider;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuth2UserProvisioningServiceTest {

    private Map<String, User> usersByEmail;
    private int saveCalls;
    private OAuth2UserProvisioningService service;

    @BeforeEach
    void setUp() {
        usersByEmail = new HashMap<>();
        saveCalls = 0;

        UserRepository userRepository = (UserRepository) Proxy.newProxyInstance(
                UserRepository.class.getClassLoader(),
                new Class<?>[] { UserRepository.class },
                (proxy, method, args) -> switch (method.getName()) {
                    case "findByEmail", "findByEmailIgnoreCase" ->
                            Optional.ofNullable(usersByEmail.get(((String) args[0]).toLowerCase()));
                    case "save" -> {
                        saveCalls++;
                        User u = (User) args[0];
                        if (u.getId() == null) {
                            u.setId(UUID.randomUUID());
                        }
                        usersByEmail.put(u.getEmail(), u);
                        yield u;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        service = new OAuth2UserProvisioningService(userRepository);
    }

    @Test
    void rejectsUnverifiedEmail() {
        assertThatThrownBy(() -> service.provisionGoogleUser(
                "user@campus.edu", false, "google-sub-1", "Jane Doe", null, null, null))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessageContaining("not verified");

        assertThatThrownBy(() -> service.provisionGoogleUser(
                "user@campus.edu", null, "google-sub-1", "Jane Doe", null, null, null))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessageContaining("not verified");

        assertThat(saveCalls).isZero();
    }

    @Test
    void rejectsOverwritingExistingLocalAccount() {
        User localUser = User.builder()
                .email("admin@campus.edu")
                .name("Local Admin")
                .password("hashed")
                .provider(AuthProvider.LOCAL)
                .role(Role.ADMIN)
                .build();
        localUser.setId(UUID.randomUUID());
        usersByEmail.put(localUser.getEmail(), localUser);

        assertThatThrownBy(() -> service.provisionGoogleUser(
                "admin@campus.edu", true, "google-sub-1", "Attacker", null, null, null))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessageContaining("LOCAL");

        assertThat(localUser.getProvider()).isEqualTo(AuthProvider.LOCAL);
        assertThat(saveCalls).isZero();
    }

    @Test
    void rejectsMismatchedGoogleProviderId() {
        User googleUser = User.builder()
                .email("jane@campus.edu")
                .name("Jane Doe")
                .provider(AuthProvider.GOOGLE)
                .providerId("google-sub-original")
                .role(Role.USER)
                .build();
        usersByEmail.put(googleUser.getEmail(), googleUser);

        assertThatThrownBy(() -> service.provisionGoogleUser(
                "jane@campus.edu", true, "google-sub-different", "Jane", null, null, null))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessageContaining("does not match");

        assertThat(saveCalls).isZero();
    }

    @Test
    void createsNewGoogleUserWithFallbackNameWhenNameIsNull() {
        User created = service.provisionGoogleUser(
                "jane.doe@campus.edu", "true", "google-sub-1", null, null, null, "https://img.example/p.png");

        assertThat(created.getName()).isEqualTo("jane.doe");
        assertThat(created.getProvider()).isEqualTo(AuthProvider.GOOGLE);
        assertThat(created.getProviderId()).isEqualTo("google-sub-1");
        assertThat(created.getRole()).isEqualTo(Role.USER);
        assertThat(saveCalls).isEqualTo(1);
    }

    @Test
    void usesGivenAndFamilyNameFallbackWhenFullNameIsBlank() {
        User created = service.provisionGoogleUser(
                "jane@campus.edu", true, "google-sub-1", "   ", "Jane", "Doe", null);

        assertThat(created.getName()).isEqualTo("Jane Doe");
        assertThat(saveCalls).isEqualTo(1);
    }

    @Test
    void updatesExistingGoogleUserWithoutClearingNameWhenIncomingNameIsNull() {
        User existing = User.builder()
                .email("jane@campus.edu")
                .name("Jane Original")
                .provider(AuthProvider.GOOGLE)
                .providerId("google-sub-1")
                .role(Role.USER)
                .build();
        usersByEmail.put(existing.getEmail(), existing);

        User updated = service.provisionGoogleUser(
                "jane@campus.edu", true, "google-sub-1", null, null, null, "https://img.example/new.png");

        assertThat(updated.getName()).isEqualTo("Jane Original");
        assertThat(updated.getPictureUrl()).isEqualTo("https://img.example/new.png");
        assertThat(saveCalls).isEqualTo(1);
    }
}
