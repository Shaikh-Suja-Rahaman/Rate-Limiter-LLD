package com.ratelimiter.core;

import com.ratelimiter.algorithms.FixedWindowCounterStrategy;
import com.ratelimiter.algorithms.SlidingWindowCounterStrategy;

import java.time.Clock;

public final class RateLimiterFactory {
    private RateLimiterFactory() {
    }

    public static RateLimiter create(RateLimiterAlgorithm algorithm, Clock clock) {
        return switch (algorithm) {
            case FIXED_WINDOW -> new DefaultRateLimiter(new FixedWindowCounterStrategy(), clock);
            case SLIDING_WINDOW -> new DefaultRateLimiter(new SlidingWindowCounterStrategy(), clock);
        };
    }

    public static RateLimiter createSlidingWindow(Clock clock, int bucketCount) {
        return new DefaultRateLimiter(new SlidingWindowCounterStrategy(bucketCount, 10 * 60_000L, 30_000L), clock);
    }
}
