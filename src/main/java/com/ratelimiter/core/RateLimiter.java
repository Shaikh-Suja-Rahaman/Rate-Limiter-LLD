package com.ratelimiter.core;

import com.ratelimiter.model.RateLimitDecision;
import com.ratelimiter.model.RateLimitKey;
import com.ratelimiter.model.RateLimitPolicy;

import java.util.List;

public interface RateLimiter {
    RateLimitDecision evaluate(RateLimitKey key, RateLimitPolicy policy);

    RateLimitDecision evaluate(RateLimitKey key, List<RateLimitPolicy> policies);

    default void checkLimit(RateLimitKey key, RateLimitPolicy policy) {
        RateLimitDecision decision = evaluate(key, policy);
        if (!decision.allowed()) {
            throw new RateLimitExceededException(key, decision);
        }
    }

    default void checkLimit(RateLimitKey key, List<RateLimitPolicy> policies) {
        RateLimitDecision decision = evaluate(key, policies);
        if (!decision.allowed()) {
            throw new RateLimitExceededException(key, decision);
        }
    }
}
