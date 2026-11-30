package com.smartcampusopshub.server.auth.security;

import com.smartcampusopshub.server.auth.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final OAuth2UserProvisioningService provisioningService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(userRequest);
        return processOAuth2User(oAuth2User);
    }

    private OAuth2User processOAuth2User(OAuth2User oAuth2User) {
        Map<String, Object> attributes = oAuth2User.getAttributes();
        String email = stringAttribute(attributes, "email");
        Object emailVerified = attributes.get("email_verified");
        String providerId = stringAttribute(attributes, "sub");
        String name = stringAttribute(attributes, "name");
        String givenName = stringAttribute(attributes, "given_name");
        String familyName = stringAttribute(attributes, "family_name");
        String pictureUrl = stringAttribute(attributes, "picture");

        log.info("Processing OAuth2 user: email={}", email);

        User user = provisioningService.provisionGoogleUser(
                email, emailVerified, providerId, name, givenName, familyName, pictureUrl);

        return UserPrincipal.create(user, attributes);
    }

    private String stringAttribute(Map<String, Object> attributes, String key) {
        Object value = attributes.get(key);
        return value instanceof String s ? s : null;
    }
}
