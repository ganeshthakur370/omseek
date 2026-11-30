package com.omseek.media;

import com.omseek.config.omseekproperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import java.nio.file.Files;

@Component
public class localstoragestartup implements ApplicationRunner {
    private final omseekproperties properties;

    public localstoragestartup(omseekproperties properties) {
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments arguments) throws Exception {
        String configuredPath = properties.getStoragePath();
        if (configuredPath == null || configuredPath.isBlank()) return;
        var root = java.nio.file.Paths.get(configuredPath).toAbsolutePath().normalize();
        Files.createDirectories(root.resolve("public"));
        Files.createDirectories(root.resolve("private"));
        Files.createDirectories(root.resolve("tmp"));
    }
}
