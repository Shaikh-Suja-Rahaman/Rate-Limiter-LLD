package com.ratelimiter.flow;

import java.util.List;

public interface ExternalPostClient {
    List<Post> fetchPosts(String clientId);
}
