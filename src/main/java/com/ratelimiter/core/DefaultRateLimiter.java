package com.ratelimiter.core;

import com.ratelimiter.model.RateLimitDecision;
import com.ratelimiter.model.RateLimitKey;
import com.ratelimiter.model.RateLimitPolicy;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

public class DefaultRateLimiter implements RateLimiter {
    private final RateLimitStrategy strategy;
    private final Clock clock;

    public DefaultRateLimiter(RateLimitStrategy strategy, Clock clock) {
        this.strategy = Objects.requireNonNull(strategy, "strategy cannot be null");
        this.clock = Objects.requireNonNull(clock, "clock cannot be null");
    }

    @Override
    public RateLimitDecision evaluate(RateLimitKey key, RateLimitPolicy policy) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(policy, "policy cannot be null");
        return strategy.check(key, policy, clock.millis());
    }

    @Override
    public RateLimitDecision evaluate(RateLimitKey key, List<RateLimitPolicy> policies) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(policies, "policies cannot be null");
        if (policies.isEmpty()) {
            throw new IllegalArgumentException("At least one policy is required.");
        }

        long nowMillis = clock.millis();
        RateLimitDecision strictestAllowedDecision = null;

        for (RateLimitPolicy policy : policies) {
            RateLimitDecision decision = strategy.check(key, policy, nowMillis);
            if (!decision.allowed()) {
                return decision;
            }

            if (strictestAllowedDecision == null
                    || decision.remainingRequests() < strictestAllowedDecision.remainingRequests()) {
                strictestAllowedDecision = decision;
            }
        }

        return Objects.requireNonNull(strictestAllowedDecision);
    }

    public String strategyName() {
        return strategy.name();
    }
}
