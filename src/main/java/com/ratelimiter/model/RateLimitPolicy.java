package com.ratelimiter.model;

import java.time.Duration;
import java.util.Objects;

public final class RateLimitPolicy {
    private final String name;
    private final int maxRequests;
    private final Duration window;

    public RateLimitPolicy(String name, int maxRequests, Duration window) {
        this.name = Objects.requireNonNull(name, "name cannot be null").trim();
        if (this.name.isEmpty()) {
            throw new IllegalArgumentException("name cannot be empty");
        }
        if (maxRequests <= 0) {
            throw new IllegalArgumentException("maxRequests must be greater than 0");
        }
        this.window = Objects.requireNonNull(window, "window cannot be null");
        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("window must be greater than 0");
        }
        this.maxRequests = maxRequests;
    }

    public static RateLimitPolicy of(String name, int maxRequests, Duration window) {
        return new RateLimitPolicy(name, maxRequests, window);
    }

    public String name() {
        return name;
    }

    public int maxRequests() {
        return maxRequests;
    }

    public Duration window() {
        return window;
    }

    public long windowMillis() {
        return window.toMillis();
    }

    public String fingerprint() {
        return name + "|" + maxRequests + "|" + windowMillis();
    }
}
