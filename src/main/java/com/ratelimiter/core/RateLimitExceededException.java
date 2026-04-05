package com.ratelimiter.core;

import com.ratelimiter.model.RateLimitDecision;
import com.ratelimiter.model.RateLimitKey;

public class RateLimitExceededException extends RuntimeException {
    private final RateLimitKey key;
    private final RateLimitDecision decision;

    public RateLimitExceededException(RateLimitKey key, RateLimitDecision decision) {
        super(buildMessage(key, decision));
        this.key = key;
        this.decision = decision;
    }

    public RateLimitKey key() {
        return key;
    }

    public RateLimitDecision decision() {
        return decision;
    }

    private static String buildMessage(RateLimitKey key, RateLimitDecision decision) {
        return "Rate limit exceeded for key="
                + key
                + " policy="
                + decision.policy().name()
                + " algorithm="
                + decision.algorithm()
                + " retryAfterMs="
                + decision.retryAfterMillis();
    }
}
