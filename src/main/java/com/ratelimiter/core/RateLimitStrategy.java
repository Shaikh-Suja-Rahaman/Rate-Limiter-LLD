package com.ratelimiter.core;

import com.ratelimiter.model.RateLimitDecision;
import com.ratelimiter.model.RateLimitKey;
import com.ratelimiter.model.RateLimitPolicy;

public interface RateLimitStrategy {
    String name();

    RateLimitDecision check(RateLimitKey key, RateLimitPolicy policy, long nowMillis);
}
