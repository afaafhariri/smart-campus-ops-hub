package com.smartcampusopshub.server.auth.security;

import com.smartcampusopshub.server.auth.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomOidcUserService extends OidcUserService {

    private final OAuth2UserProvisioningService provisioningService;

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);
        return processOidcUser(oidcUser, userRequest);
    }

    private OidcUser processOidcUser(OidcUser oidcUser, OidcUserRequest userRequest) {
        String email = oidcUser.getEmail();
        Object emailVerified = oidcUser.getEmailVerified() != null
                ? oidcUser.getEmailVerified()
                : oidcUser.getAttribute("email_verified");
        String providerId = oidcUser.getSubject();
        String name = oidcUser.getFullName();
        String givenName = oidcUser.getGivenName();
        String familyName = oidcUser.getFamilyName();
        String pictureUrl = oidcUser.getPicture();

        log.info("Processing OIDC user: email={}", email);

        User user = provisioningService.provisionGoogleUser(
                email, emailVerified, providerId, name, givenName, familyName, pictureUrl);

        return UserPrincipal.create(user, oidcUser.getAttributes(), userRequest.getIdToken(), oidcUser.getUserInfo());
    }
}
