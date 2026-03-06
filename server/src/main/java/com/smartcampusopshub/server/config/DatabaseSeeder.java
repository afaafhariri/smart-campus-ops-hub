package com.smartcampusopshub.server.config;

import com.smartcampusopshub.server.auth.entity.User;
import com.smartcampusopshub.server.auth.enums.AuthProvider;
import com.smartcampusopshub.server.auth.enums.Role;
import com.smartcampusopshub.server.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DatabaseSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (!userRepository.existsByEmail("admin@campus.edu")) {
            log.info("Creating default admin user...");
            User admin = User.builder()
                    .name("System Administrator")
                    .email("admin@campus.edu")
                    .password(passwordEncoder.encode("AdminPassword123!"))
                    .provider(AuthProvider.LOCAL)
                    .role(Role.ADMIN)
                    .build();
            userRepository.save(admin);
            log.info(
                    "Default admin user created successfully with email 'admin@campus.edu' and password 'AdminPassword123!'");
        }
    }
}
