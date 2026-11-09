package com.clubedelivery.config;

import com.clubedelivery.model.Role;
import com.clubedelivery.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

// Garante que exista um administrador no banco. Idempotente: se o e-mail ja existir, nao faz nada
// (alterar ADMIN_PASSWORD depois NAO muda a senha de um admin ja criado).

@Slf4j
@Component
public class AdminInitializer implements CommandLineRunner {

    private final UserService userService;
    private final String adminEmail;
    private final String adminPassword;

    public AdminInitializer(UserService userService,
                            @Value("${app.admin.email}") String adminEmail,
                            @Value("${app.admin.password}") String adminPassword) {
        this.userService = userService;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        if (adminPassword == null || adminPassword.length() < 8) {
            throw new IllegalStateException("ADMIN_PASSWORD deve ter pelo menos 8 caracteres");
        }
        if (userService.existsByEmail(adminEmail)) {
            log.info("Administrador {} já existe; nada a fazer.", adminEmail);
            return;
        }
        userService.create("Administrador", adminEmail, null, adminPassword, Role.ADMIN);
            log.info("Administrador {} criado.", adminEmail);
    }
}
