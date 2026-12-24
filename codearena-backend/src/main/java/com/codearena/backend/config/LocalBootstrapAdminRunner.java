package com.codearena.backend.config;

import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.domain.identity.User;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.PasswordHasherPort;
import com.codearena.domain.port.UserRepositoryPort;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
public class LocalBootstrapAdminRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(LocalBootstrapAdminRunner.class);

    private final BootstrapAdminProperties properties;
    private final UserRepositoryPort userRepository;
    private final PasswordHasherPort passwordHasher;
    private final ClockPort clockPort;

    public LocalBootstrapAdminRunner(
            BootstrapAdminProperties properties,
            UserRepositoryPort userRepository,
            PasswordHasherPort passwordHasher,
            ClockPort clockPort) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.clockPort = clockPort;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!shouldSeedAdmin()) {
            return;
        }
        Instant now = clockPort.now();
        String hash = passwordHasher.hash(properties.password());
        User admin =
                new User(
                        0L,
                        properties.username(),
                        properties.email(),
                        hash,
                        UserRole.ADMIN,
                        UserStatus.ACTIVE,
                        User.DEFAULT_RATING,
                        now,
                        now);
        userRepository.save(admin);
        LOG.info("Seeded local bootstrap admin account '{}'", properties.username());
    }

    private boolean shouldSeedAdmin() {
        if (!properties.enabled() || hasBlankProperty()) {
            return false;
        }
        return !userRepository.existsByUsernameIgnoreCase(properties.username())
                && !userRepository.existsByEmailIgnoreCase(properties.email());
    }

    private boolean hasBlankProperty() {
        return isBlank(properties.username())
                || isBlank(properties.email())
                || isBlank(properties.password());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
