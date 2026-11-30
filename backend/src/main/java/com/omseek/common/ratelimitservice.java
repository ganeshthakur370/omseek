package com.omseek.common;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ratelimitservice {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    public void checkLimit(String key, int capacity, int refillPerMinute) {
        var bucket = buckets.computeIfAbsent(key, k -> createBucket(capacity, refillPerMinute));
        if (!bucket.tryConsume(1)) {
            throw new RateLimitExceededException("Rate limit exceeded. Please try again later.");
        }
    }

    private Bucket createBucket(int capacity, int refillPerMinute) {
        var refill = Refill.intervally(refillPerMinute, Duration.ofMinutes(1));
        var limit = Bandwidth.classic(capacity, refill);
        return Bucket.builder().addLimit(limit).build();
    }

    public void removeBucket(String key) {
        buckets.remove(key);
    }

    public static class RateLimitExceededException extends RuntimeException {
        public RateLimitExceededException(String message) {
            super(message);
        }
    }
}