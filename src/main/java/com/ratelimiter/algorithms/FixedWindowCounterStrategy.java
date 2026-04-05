package com.ratelimiter.algorithms;

import com.ratelimiter.core.RateLimitStrategy;
import com.ratelimiter.model.RateLimitDecision;
import com.ratelimiter.model.RateLimitKey;
import com.ratelimiter.model.RateLimitPolicy;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

public class FixedWindowCounterStrategy implements RateLimitStrategy {
    private final ConcurrentHashMap<String, FixedWindowState> states = new ConcurrentHashMap<>();
    private final long staleEntryTtlMillis;
    private final long cleanupIntervalMillis;
    private final AtomicLong lastCleanupMillis = new AtomicLong(0L);

    public FixedWindowCounterStrategy() {
        this(10 * 60_000L, 30_000L);
    }

    public FixedWindowCounterStrategy(long staleEntryTtlMillis, long cleanupIntervalMillis) {
        if (staleEntryTtlMillis <= 0 || cleanupIntervalMillis <= 0) {
            throw new IllegalArgumentException("cleanup timings must be > 0");
        }
        this.staleEntryTtlMillis = staleEntryTtlMillis;
        this.cleanupIntervalMillis = cleanupIntervalMillis;
    }

    @Override
    public String name() {
        return "FixedWindowCounter";
    }

    @Override
    public RateLimitDecision check(RateLimitKey key, RateLimitPolicy policy, long nowMillis) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(policy, "policy cannot be null");

        long windowMillis = policy.windowMillis();
        long currentWindowStart = alignWindowStart(nowMillis, windowMillis);
        String stateKey = stateKey(key, policy);
        FixedWindowState state = states.computeIfAbsent(stateKey, ignored -> new FixedWindowState(currentWindowStart));

        state.lock.lock();
        try {
            if (state.windowStart != currentWindowStart) {
                state.windowStart = currentWindowStart;
                state.count = 0;
            }

            if (state.count >= policy.maxRequests()) {
                long retryAfter = Math.max(0L, (state.windowStart + windowMillis) - nowMillis);
                state.lastSeenMillis = nowMillis;
                return RateLimitDecision.denied(
                        name(),
                        policy,
                        state.count,
                        retryAfter,
                        "Fixed window quota exceeded");
            }

            state.count++;
            state.lastSeenMillis = nowMillis;
            long remaining = policy.maxRequests() - state.count;
            return RateLimitDecision.allowed(
                    name(),
                    policy,
                    state.count,
                    remaining,
                    "Allowed in fixed window");
        } finally {
            state.lock.unlock();
            cleanupIfNeeded(nowMillis);
        }
    }

    private static long alignWindowStart(long nowMillis, long windowMillis) {
        return (nowMillis / windowMillis) * windowMillis;
    }

    private static String stateKey(RateLimitKey key, RateLimitPolicy policy) {
        return key.compositeKey() + "||" + policy.fingerprint();
    }

    private void cleanupIfNeeded(long nowMillis) {
        long last = lastCleanupMillis.get();
        if ((nowMillis - last) < cleanupIntervalMillis) {
            return;
        }
        if (!lastCleanupMillis.compareAndSet(last, nowMillis)) {
            return;
        }

        states.entrySet().removeIf(entry -> (nowMillis - entry.getValue().lastSeenMillis) > staleEntryTtlMillis);
    }

    private static final class FixedWindowState {
        private final ReentrantLock lock = new ReentrantLock();
        private long windowStart;
        private int count;
        private volatile long lastSeenMillis;

        private FixedWindowState(long windowStart) {
            this.windowStart = windowStart;
            this.count = 0;
            this.lastSeenMillis = windowStart;
        }
    }
}
