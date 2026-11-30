package com.omseek.monitoring;

import com.omseek.config.omseekproperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.nio.file.Files;

@Component
public class storagemetricsreporter {
    private final omseekproperties properties;
    private final metricsservice metricsService;

    public storagemetricsreporter(omseekproperties properties, metricsservice metricsService) {
        this.properties = properties;
        this.metricsService = metricsService;
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 10000)
    public void updateStorageMetrics() {
        String configuredPath = properties.getStoragePath();
        if (configuredPath == null || configuredPath.isBlank()) return;
        var root = java.nio.file.Paths.get(configuredPath).toAbsolutePath().normalize();
        if (!Files.exists(root)) return;
        try {
            long totalBytes;
            try (var files = Files.walk(root)) {
                totalBytes = files.filter(Files::isRegularFile).mapToLong(path -> {
                    try { return Files.size(path); } catch (IOException ignored) { return 0; }
                }).sum();
            }
            var store = Files.getFileStore(root);
            long totalSpace = store.getTotalSpace();
            long freeSpace = store.getUsableSpace();
            long freePercent = totalSpace <= 0 ? 100 : (freeSpace * 100) / totalSpace;
            metricsService.setUploadFolderSize(totalBytes);
            metricsService.setUploadDiskFreePercent(freePercent);
        } catch (IOException ignored) {
        }
    }
}
