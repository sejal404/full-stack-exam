package com.quizlive.core.config;

import com.quizlive.core.entity.User;
import com.quizlive.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class DatabaseInitializer {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Bean
    public CommandLineRunner initUsers() {
        return args -> {
            String demoHash = passwordEncoder.encode("demo123");
            upsertDemoUser("host@quizarena.local",   "Prof. Alex (Demo Host)", "ROLE_HOST",   demoHash);
            upsertDemoUser("player@quizarena.local", "Sam (Demo Player)",       "ROLE_PLAYER", demoHash);
            upsertDemoUser("admin@quizarena.local",  "Arena Admin",             "ROLE_ADMIN",  demoHash);
            log.info("Seeded demo accounts (password: demo123) -> host@quizarena.local | player@quizarena.local | admin@quizarena.local");
        };
    }

    private void upsertDemoUser(String email, String displayName, String role, String passwordHash) {
        userRepository.findByEmail(email).ifPresentOrElse(
                user -> {
                    user.setRole(role);
                    user.setDeleted(false);
                    if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
                        user.setPasswordHash(passwordHash);
                    }
                    userRepository.save(user);
                },
                () -> userRepository.save(User.builder()
                        .email(email)
                        .displayName(displayName)
                        .role(role)
                        .passwordHash(passwordHash)
                        .deleted(false)
                        .build())
        );
    }
}
