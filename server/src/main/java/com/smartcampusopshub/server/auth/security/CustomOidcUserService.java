package com.smartcampusopshub.server.auth.security;

import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.AuthProvider;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomOidcUserService extends OidcUserService {

    private final UserRepository userRepository;

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);
        return processOidcUser(oidcUser, userRequest);
    }

    private OidcUser processOidcUser(OidcUser oidcUser, OidcUserRequest userRequest) {
        String email = oidcUser.getEmail();
        String name = oidcUser.getFullName();
        String pictureUrl = oidcUser.getPicture();
        String providerId = oidcUser.getSubject();

        log.info("Processing OIDC user: email={}", email);

        Optional<User> existingUser = userRepository.findByEmail(email);

        User user;
        if (existingUser.isPresent()) {
            user = existingUser.get();
            user.setName(name);
            user.setPictureUrl(pictureUrl);
            user.setProvider(AuthProvider.GOOGLE);
            user.setProviderId(providerId);
            user = userRepository.save(user);
            log.info("Updated existing OIDC user: {}", email);
        } else {
            user = User.builder()
                    .email(email)
                    .name(name)
                    .pictureUrl(pictureUrl)
                    .provider(AuthProvider.GOOGLE)
                    .providerId(providerId)
                    .role(Role.USER)
                    .build();
            user = userRepository.save(user);
            log.info("Created new OIDC user with USER role: {}", email);
        }

        return UserPrincipal.create(user, oidcUser.getAttributes(), userRequest.getIdToken(), oidcUser.getUserInfo());
    }
}
