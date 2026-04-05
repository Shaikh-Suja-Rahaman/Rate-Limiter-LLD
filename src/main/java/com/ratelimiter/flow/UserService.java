package com.ratelimiter.flow;

import java.util.List;
import java.util.Objects;

public class UserService {
    private final PostProxyClass postProxy;
    private final InMemoryPostCache localCache;

    public UserService(PostProxyClass postProxy, InMemoryPostCache localCache) {
        this.postProxy = Objects.requireNonNull(postProxy, "postProxy cannot be null");
        this.localCache = Objects.requireNonNull(localCache, "localCache cannot be null");
    }

    public List<Post> getPosts(String clientId) {
        if (!requiresExternalCall(clientId)) {
            return localCache.getPosts(clientId);
        }
        return postProxy.getPosts(clientId);
    }

    public String getProfile(String clientId) {
        return "Profile for " + clientId;
    }

    private boolean requiresExternalCall(String clientId) {
        return !clientId.startsWith("LOCAL-");
    }
}
