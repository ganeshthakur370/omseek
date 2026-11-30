package com.omseek.config;

import com.omseek.auth.authservice;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class initrunner implements ApplicationRunner {

    private final authservice authService;

    public initrunner(authservice authService) {
        this.authService = authService;
    }

    @Override
    public void run(ApplicationArguments args) {
        authService.createFirstAdminIfNeeded();
    }
}