package com.ratelimiter.core;

import com.ratelimiter.model.RateLimitKey;

@FunctionalInterface
public interface RateLimitKeyResolver<T> {
    RateLimitKey resolve(T input);
}
