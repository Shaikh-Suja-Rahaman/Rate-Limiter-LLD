package com.ratelimiter;

import com.ratelimiter.core.RateLimitKeyResolver;
import com.ratelimiter.core.RateLimiter;
import com.ratelimiter.core.RateLimiterAlgorithm;
import com.ratelimiter.core.RateLimiterFactory;
import com.ratelimiter.flow.ApiResponse;
import com.ratelimiter.flow.Controller;
import com.ratelimiter.flow.DemoExternalPostClient;
import com.ratelimiter.flow.InMemoryPostCache;
import com.ratelimiter.flow.Post;
import com.ratelimiter.flow.PostProxyClass;
import com.ratelimiter.flow.UserService;
import com.ratelimiter.model.RateLimitDimension;
import com.ratelimiter.model.RateLimitKey;
import com.ratelimiter.model.RateLimitPolicy;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

public class App {
    public static void main(String[] args) {
    List<RateLimitPolicy> t1Policies = List.of(
        RateLimitPolicy.of("posts-per-minute", 5, Duration.ofMinutes(1)),
        RateLimitPolicy.of("posts-per-hour", 1000, Duration.ofHours(1)));

    Controller fixedWindowController = createController(RateLimiterAlgorithm.FIXED_WINDOW, t1Policies);
    Controller slidingWindowController = createController(RateLimiterAlgorithm.SLIDING_WINDOW, t1Policies);

        runScenario("FIXED WINDOW", fixedWindowController);
        runScenario("SLIDING WINDOW", slidingWindowController);
    }

    private static Controller createController(RateLimiterAlgorithm algorithm, List<RateLimitPolicy> policies) {
        RateLimiter rateLimiter = RateLimiterFactory.create(algorithm, Clock.systemUTC());

        RateLimitKeyResolver<String> keyResolver = clientId -> RateLimitKey.builder()
                .with(RateLimitDimension.TENANT, clientId)
                .with(RateLimitDimension.EXTERNAL_PROVIDER, "POSTS_PROVIDER")
                .build();

        DemoExternalPostClient externalClient = new DemoExternalPostClient();
        PostProxyClass proxy = new PostProxyClass(rateLimiter, policies, keyResolver, externalClient);
        UserService userService = new UserService(proxy, new InMemoryPostCache());
        return new Controller(userService);
    }

    private static void runScenario(String label, Controller controller) {
        System.out.println("\n=== " + label + " ===");
        String tenant = "T1";

        for (int i = 1; i <= 6; i++) {
            ApiResponse<List<Post>> response = controller.getPosts(tenant);
            System.out.println("Call " + i + " -> status=" + response.statusCode() + " message=" + response.message());
        }

        ApiResponse<List<Post>> localResponse = controller.getPosts("LOCAL-T1");
        System.out.println("Local request (no external call) -> status="
                + localResponse.statusCode()
                + " posts="
                + localResponse.body().size());
    }
}
