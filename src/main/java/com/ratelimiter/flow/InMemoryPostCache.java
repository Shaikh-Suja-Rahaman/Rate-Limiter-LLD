package com.ratelimiter.flow;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryPostCache {
    private final Map<String, List<Post>> postsByClient = new ConcurrentHashMap<>();

    public InMemoryPostCache() {
        postsByClient.put("LOCAL-T1", List.of(new Post("local-1", "Cached local post", "cache")));
    }

    public List<Post> getPosts(String clientId) {
        return postsByClient.getOrDefault(
                clientId,
                List.of(new Post("local-fallback", "No external call required", "cache")));
    }
}
