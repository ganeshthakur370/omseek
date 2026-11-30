package com.omseek.monitoring;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class metricsservice {

    private final MeterRegistry meterRegistry;
    private final ConcurrentHashMap<String, Counter> counters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Timer> timers = new ConcurrentHashMap<>();
    private final AtomicLong activeWebSocketSessions = new AtomicLong(0);
    private final AtomicLong uploadFolderSize = new AtomicLong(0);
    private final AtomicLong uploadDiskFreePercent = new AtomicLong(100);

    public metricsservice(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        Gauge.builder("omseek.websocket.sessions.active", activeWebSocketSessions, AtomicLong::get)
                .description("Active WebSocket sessions")
                .register(meterRegistry);
        Gauge.builder("omseek.upload.folder.size.bytes", uploadFolderSize, AtomicLong::get)
                .description("Upload folder size in bytes")
                .register(meterRegistry);
        Gauge.builder("omseek_upload_disk_free_percent", uploadDiskFreePercent, AtomicLong::get)
                .description("Free disk space percentage for upload storage")
                .register(meterRegistry);
    }

    public void incrementLoginSuccess() {
        counter("omseek.login.success").increment();
    }

    public void incrementLoginFailure() {
        counter("omseek.login.failure").increment();
    }

    public void incrementTokenReuse() {
        counter("omseek.token.reuse.detected").increment();
    }

    public void incrementRateLimitRejected(String endpoint) {
        counter("omseek.rate_limit.rejected", "endpoint", endpoint).increment();
    }

    public void incrementApplicationsSubmitted() {
        counter("omseek.applications.submitted").increment();
    }

    public void incrementUpload(String type) {
        counter("omseek.uploads.total", "type", type).increment();
    }

    public void incrementUploadError() {
        counter("omseek.upload.errors").increment();
    }

    public void incrementStorageError() {
        counter("omseek.storage.errors").increment();
    }

    public void setActiveWebSocketSessions(long count) {
        activeWebSocketSessions.set(count);
    }

    public void setUploadFolderSize(long bytes) {
        uploadFolderSize.set(bytes);
    }

    public void setUploadDiskFreePercent(long percent) {
        uploadDiskFreePercent.set(Math.max(0, Math.min(100, percent)));
    }

    public Timer.Sample startTimer(String name) {
        return Timer.start(meterRegistry);
    }

    public void stopTimer(Timer.Sample sample, String name, String... tags) {
        var timer = timers.computeIfAbsent(name, k -> Timer.builder(k).tags(tags).publishPercentiles(0.5, 0.95, 0.99).register(meterRegistry));
        sample.stop(timer);
    }

    private Counter counter(String name, String... tags) {
        var key = name + ":" + String.join(",", tags);
        return counters.computeIfAbsent(key, k -> Counter.builder(name).tags(tags).register(meterRegistry));
    }
}