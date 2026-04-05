package com.ratelimiter.flow;

import com.ratelimiter.core.RateLimitExceededException;

import java.util.List;
import java.util.Objects;

public class Controller {
    private final UserService userService;

    public Controller(UserService userService) {
        this.userService = Objects.requireNonNull(userService, "userService cannot be null");
    }

    public ApiResponse<List<Post>> getPosts(String clientId) {
        try {
            List<Post> posts = userService.getPosts(clientId);
            return new ApiResponse<>(200, posts, "OK");
        } catch (RateLimitExceededException ex) {
            return new ApiResponse<>(429, List.of(), ex.getMessage());
        }
    }

    public ApiResponse<String> getProfile(String clientId) {
        return new ApiResponse<>(200, userService.getProfile(clientId), "OK");
    }
}
