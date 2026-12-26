package com.mailanalyzer.service;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sabit pencereli, bellekte tutulan istek sayacı. Tek sunucu için yeterlidir; birden çok
 * sunucuda her biri kendi sayacını tutar.
 */
public class RateLimiter {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final int limit;
    private final long windowMillis;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimiter(int limit, Duration window) {
        this(limit, window, Clock.systemUTC());
    }

    RateLimiter(int limit, Duration window, Clock clock) {
        this.limit = limit;
        this.windowMillis = window.toMillis();
        this.clock = clock;
    }

    /** İstek hakkı varsa bir tanesini kullanıp {@code true} döner. */
    public boolean tryAcquire(String key) {
        long now = clock.millis();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> isOver(window, now));
        }
        Window updated = windows.compute(key, (k, window) ->
                window == null || isOver(window, now) ? new Window(now, 1) : new Window(window.start(), window.count() + 1));
        return updated.count() <= limit;
    }

    private boolean isOver(Window window, long now) {
        return now - window.start() >= windowMillis;
    }

    private record Window(long start, int count) {
    }
}
