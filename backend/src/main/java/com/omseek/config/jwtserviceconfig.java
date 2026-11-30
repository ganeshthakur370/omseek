package com.omseek.config;

import com.omseek.auth.jwtservice;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class jwtserviceconfig {

    private final omseekproperties properties;

    public jwtserviceconfig(omseekproperties properties) {
        this.properties = properties;
    }

    @Bean
    public jwtservice jwtService() {
        return new jwtservice(
                properties.getJwtSecret(),
                properties.getRefreshTokenSecret(),
                properties.getJwtAccessTokenTtlMinutes(),
                properties.getJwtRefreshTokenTtlDays(),
                properties.getJwtRefreshTokenRememberTtlDays()
        );
    }
}