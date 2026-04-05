package com.ratelimiter.flow;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class DemoExternalPostClient implements ExternalPostClient {
    private final AtomicInteger callCount = new AtomicInteger();

    @Override
    public List<Post> fetchPosts(String clientId) {
        int callNumber = callCount.incrementAndGet();
        return List.of(
                new Post("p-" + callNumber, "External post for " + clientId, "external-provider"),
                new Post("p-" + callNumber + "-b", "Secondary external post for " + clientId, "external-provider"));
    }

    public int callCount() {
        return callCount.get();
    }
}
