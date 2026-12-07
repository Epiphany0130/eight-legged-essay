package com.bagu.auth;

import com.bagu.config.AppProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminInitializer implements ApplicationRunner {
    private final AuthService authService;
    private final AppProperties properties;

    public AdminInitializer(AuthService authService, AppProperties properties) {
        this.authService = authService;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        authService.ensureAdminUser(
                properties.getAuth().getAdminUsername(),
                properties.getAuth().getAdminPassword()
        );
    }
}
