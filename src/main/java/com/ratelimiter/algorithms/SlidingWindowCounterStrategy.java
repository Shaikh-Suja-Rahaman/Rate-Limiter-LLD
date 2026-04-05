package com.ratelimiter.algorithms;

import com.ratelimiter.core.RateLimitStrategy;
import com.ratelimiter.model.RateLimitDecision;
import com.ratelimiter.model.RateLimitKey;
import com.ratelimiter.model.RateLimitPolicy;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

public class SlidingWindowCounterStrategy implements RateLimitStrategy {
    private final ConcurrentHashMap<String, SlidingWindowState> states = new ConcurrentHashMap<>();
    private final int bucketCount;
    private final long staleEntryTtlMillis;
    private final long cleanupIntervalMillis;
    private final AtomicLong lastCleanupMillis = new AtomicLong(0L);

    public SlidingWindowCounterStrategy() {
        this(10, 10 * 60_000L, 30_000L);
    }

    public SlidingWindowCounterStrategy(int bucketCount, long staleEntryTtlMillis, long cleanupIntervalMillis) {
        if (bucketCount <= 1) {
            throw new IllegalArgumentException("bucketCount must be greater than 1");
        }
        if (staleEntryTtlMillis <= 0 || cleanupIntervalMillis <= 0) {
            throw new IllegalArgumentException("cleanup timings must be > 0");
        }
        this.bucketCount = bucketCount;
        this.staleEntryTtlMillis = staleEntryTtlMillis;
        this.cleanupIntervalMillis = cleanupIntervalMillis;
    }

    @Override
    public String name() {
        return "SlidingWindowCounter";
    }

    @Override
    public RateLimitDecision check(RateLimitKey key, RateLimitPolicy policy, long nowMillis) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(policy, "policy cannot be null");

        long windowMillis = policy.windowMillis();
        long bucketSizeMillis = Math.max(1L, windowMillis / bucketCount);
        long bucketStart = alignWindowStart(nowMillis, bucketSizeMillis);

        String stateKey = key.compositeKey() + "||" + policy.fingerprint();
        SlidingWindowState state = states.computeIfAbsent(stateKey, ignored -> new SlidingWindowState(bucketCount));

        state.lock.lock();
        try {
            int index = bucketIndex(bucketStart, bucketSizeMillis);
            if (state.bucketStarts[index] != bucketStart) {
                state.bucketStarts[index] = bucketStart;
                state.bucketCounts[index] = 0;
            }

            long rollingCount = 0L;
            long minRetryAfter = Long.MAX_VALUE;

            for (int i = 0; i < state.bucketStarts.length; i++) {
                long start = state.bucketStarts[i];
                int count = state.bucketCounts[i];

                if (count == 0) {
                    continue;
                }

                long age = nowMillis - start;
                if (age >= windowMillis || age < 0) {
                    state.bucketStarts[i] = 0L;
                    state.bucketCounts[i] = 0;
                    continue;
                }

                rollingCount += count;
                long retryAfter = windowMillis - age;
                if (retryAfter < minRetryAfter) {
                    minRetryAfter = retryAfter;
                }
            }

            if (rollingCount >= policy.maxRequests()) {
                long retryAfter = minRetryAfter == Long.MAX_VALUE ? bucketSizeMillis : minRetryAfter;
                state.lastSeenMillis = nowMillis;
                return RateLimitDecision.denied(
                        name(),
                        policy,
                        rollingCount,
                        retryAfter,
                        "Sliding window quota exceeded");
            }

            state.bucketCounts[index]++;
            rollingCount++;
            state.lastSeenMillis = nowMillis;
            long remaining = policy.maxRequests() - rollingCount;

            return RateLimitDecision.allowed(
                    name(),
                    policy,
                    rollingCount,
                    remaining,
                    "Allowed in sliding window");
        } finally {
            state.lock.unlock();
            cleanupIfNeeded(nowMillis);
        }
    }

    private int bucketIndex(long bucketStart, long bucketSizeMillis) {
        long bucketNumber = bucketStart / bucketSizeMillis;
        return (int) (bucketNumber % bucketCount);
    }

    private static long alignWindowStart(long nowMillis, long windowMillis) {
        return (nowMillis / windowMillis) * windowMillis;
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

    private static final class SlidingWindowState {
        private final ReentrantLock lock = new ReentrantLock();
        private final long[] bucketStarts;
        private final int[] bucketCounts;
        private volatile long lastSeenMillis;

        private SlidingWindowState(int bucketCount) {
            this.bucketStarts = new long[bucketCount];
            this.bucketCounts = new int[bucketCount];
            this.lastSeenMillis = 0L;
        }
    }
}
