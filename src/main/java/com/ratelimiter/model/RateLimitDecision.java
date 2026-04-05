package com.ratelimiter.model;

public final class RateLimitDecision {
    private final boolean allowed;
    private final String algorithm;
    private final RateLimitPolicy policy;
    private final long currentCount;
    private final long remainingRequests;
    private final long retryAfterMillis;
    private final String message;

    private RateLimitDecision(
            boolean allowed,
            String algorithm,
            RateLimitPolicy policy,
            long currentCount,
            long remainingRequests,
            long retryAfterMillis,
            String message) {
        this.allowed = allowed;
        this.algorithm = algorithm;
        this.policy = policy;
        this.currentCount = currentCount;
        this.remainingRequests = remainingRequests;
        this.retryAfterMillis = retryAfterMillis;
        this.message = message;
    }

    public static RateLimitDecision allowed(
            String algorithm,
            RateLimitPolicy policy,
            long currentCount,
            long remainingRequests,
            String message) {
        return new RateLimitDecision(true, algorithm, policy, currentCount, remainingRequests, 0L, message);
    }

    public static RateLimitDecision denied(
            String algorithm,
            RateLimitPolicy policy,
            long currentCount,
            long retryAfterMillis,
            String message) {
        return new RateLimitDecision(false, algorithm, policy, currentCount, 0L, retryAfterMillis, message);
    }

    public boolean allowed() {
        return allowed;
    }

    public String algorithm() {
        return algorithm;
    }

    public RateLimitPolicy policy() {
        return policy;
    }

    public long currentCount() {
        return currentCount;
    }

    public long remainingRequests() {
        return remainingRequests;
    }

    public long retryAfterMillis() {
        return retryAfterMillis;
    }

    public String message() {
        return message;
    }
}
