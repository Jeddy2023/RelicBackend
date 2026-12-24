package com.example.relicv2.util;

import com.example.relicv2.enums.Role;
import com.example.relicv2.model.User;
import com.example.relicv2.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from ADMIN_EMAIL and ADMIN_PASSWORD. Later admins are made by an existing one. */
@Component
public class AdminUserSeeder {
    private final Logger logger = LoggerFactory.getLogger(this.getClass());
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminUserSeeder(UserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${app.admin.email}") String email,
                           @Value("${app.admin.password}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    public void seed() {
        if (!userRepository.findByRole(Role.ADMIN).isEmpty()) {
            logger.info("Admin user already exists");
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            logger.warn("No admin user exists. Set ADMIN_EMAIL and ADMIN_PASSWORD to create one.");
            return;
        }

        User user = new User();
        user.setFirstname("Admin");
        user.setLastname("User");
        user.setEmail(email);
        user.setUsername("admin");
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(Role.ADMIN);
        user.setVerified(true);
        user.setBlocked(false);
        userRepository.save(user);
        logger.info("Admin user created");
    }
}
