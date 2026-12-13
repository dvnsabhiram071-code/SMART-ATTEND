package com.kishkinda.smartattend.security;

import com.kishkinda.smartattend.exception.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimiterService {
    private final Map<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public void checkRateLimit(String key, int maxAttempts, long windowSeconds, String errorMessage) {
        long now = Instant.now().getEpochSecond();
        long cutoff = now - windowSeconds;
        Deque<Long> timestamps = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxAttempts) {
                throw new AppException(HttpStatus.TOO_MANY_REQUESTS, errorMessage);
            }
            timestamps.addLast(now);
        }
    }

    public void reset(String key) {
        buckets.remove(key);
    }
}
