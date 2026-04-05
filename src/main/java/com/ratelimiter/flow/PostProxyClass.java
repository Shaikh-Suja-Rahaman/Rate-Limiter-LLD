package com.ratelimiter.flow;

import com.ratelimiter.core.RateLimitKeyResolver;
import com.ratelimiter.core.RateLimiter;
import com.ratelimiter.model.RateLimitKey;
import com.ratelimiter.model.RateLimitPolicy;

import java.util.List;
import java.util.Objects;

public class PostProxyClass {
    private final RateLimiter rateLimiter;
    private final List<RateLimitPolicy> externalCallPolicies;
    private final RateLimitKeyResolver<String> keyResolver;
    private final ExternalPostClient externalPostClient;

    public PostProxyClass(
            RateLimiter rateLimiter,
            RateLimitPolicy externalCallPolicy,
            RateLimitKeyResolver<String> keyResolver,
            ExternalPostClient externalPostClient) {
        this(rateLimiter, List.of(externalCallPolicy), keyResolver, externalPostClient);
    }

    public PostProxyClass(
            RateLimiter rateLimiter,
            List<RateLimitPolicy> externalCallPolicies,
            RateLimitKeyResolver<String> keyResolver,
            ExternalPostClient externalPostClient) {
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter cannot be null");
        this.externalCallPolicies = Objects.requireNonNull(externalCallPolicies, "externalCallPolicies cannot be null");
        if (externalCallPolicies.isEmpty()) {
            throw new IllegalArgumentException("At least one external call policy is required.");
        }
        this.keyResolver = Objects.requireNonNull(keyResolver, "keyResolver cannot be null");
        this.externalPostClient = Objects.requireNonNull(externalPostClient, "externalPostClient cannot be null");
    }

    public List<Post> getPosts(String clientId) {
        RateLimitKey key = keyResolver.resolve(clientId);
        rateLimiter.checkLimit(key, externalCallPolicies);
        return remoteResourceAPICall(clientId);
    }

    private List<Post> remoteResourceAPICall(String clientId) {
        return externalPostClient.fetchPosts(clientId);
    }
}
