# Pluggable Rate Limiter (External Resource Usage)

## Current Status

Yes, everything still works.

I verified by running:

```bash
mvn -q -DskipTests compile exec:java -Dexec.mainClass=com.ratelimiter.App
```

Or with plain Java compiler (no Maven):

```bash
./run.sh
```

Expected behavior observed:
- First 5 external calls for tenant T1 are allowed.
- 6th external call is denied (429-style response).
- Local-only request path does not invoke external call and is not rate-limited.

Note:
- After deleting `target`, `mvn exec:java` alone can fail with class not found.
- Use `compile exec:java` so classes are built first.
- `javac App.java && java App` fails in this project because `App` depends on many other package classes.
- Compile all source files and run by fully-qualified name (`com.ratelimiter.App`), which `run.sh` already does.

---

## What This Project Does

This project implements a **pluggable, in-memory, thread-safe rate limiter** that protects **only external paid resource calls**.

High-level flow:
1. Client calls API endpoint.
2. Controller delegates to service.
3. Service runs business logic.
4. If business logic requires external call, proxy checks rate limit.
5. If allowed, external API call is executed.
6. If denied, graceful response is returned.

Supported algorithms:
- Fixed Window Counter
- Sliding Window Counter

Pluggability:
- Business code does not depend on a specific algorithm.
- Algorithm can be switched via factory/configuration wiring.

---

## What This Project Does Not Do

This implementation intentionally does **not** include:
- Distributed shared state (Redis, DynamoDB, etc.).
- Cross-instance global enforcement for horizontally scaled deployments.
- Dynamic policy management service/database.
- API gateway-level ingress throttling.
- Token bucket, leaky bucket, sliding log implementations.
- Metrics/observability dashboards.

Why omitted:
- This is a clean LLD-style, single-process reference implementation focused on correctness, extensibility, and clarity.

---

## File-by-File Role Explanation

### Root
- `pom.xml`
  - Maven build file.
  - Defines Java version and test dependencies.

- `README.md`
  - This documentation.

- `run.sh`
  - Compiles all Java files in the package tree and runs `com.ratelimiter.App`.
  - Useful when VS Code Code Runner defaults to `javac App.java`.

### Entry Point
- `src/main/java/com/ratelimiter/App.java`
  - Demo bootstrap.
  - Wires algorithm choice through `RateLimiterFactory`.
  - Runs fixed-window and sliding-window scenarios.

### Model Package (`model`)
- `src/main/java/com/ratelimiter/model/RateLimitDimension.java`
  - Enum for key dimensions: CUSTOMER, TENANT, API_KEY, EXTERNAL_PROVIDER.

- `src/main/java/com/ratelimiter/model/RateLimitKey.java`
  - Immutable composite key builder.
  - Supports one or multiple dimensions.

- `src/main/java/com/ratelimiter/model/RateLimitPolicy.java`
  - Immutable policy definition (`name`, `maxRequests`, `window`).

- `src/main/java/com/ratelimiter/model/RateLimitDecision.java`
  - Result model for allow/deny decisions and metadata.

### Core Package (`core`)
- `src/main/java/com/ratelimiter/core/RateLimitStrategy.java`
  - Strategy interface all algorithms implement.

- `src/main/java/com/ratelimiter/core/RateLimiter.java`
  - Caller-facing facade (`evaluate`, `checkLimit`).

- `src/main/java/com/ratelimiter/core/DefaultRateLimiter.java`
  - Main facade implementation.
  - Delegates to selected strategy.

- `src/main/java/com/ratelimiter/core/RateLimiterFactory.java`
  - Creates a `RateLimiter` based on algorithm enum.

- `src/main/java/com/ratelimiter/core/RateLimiterAlgorithm.java`
  - Enum for available algorithms (FIXED_WINDOW, SLIDING_WINDOW).

- `src/main/java/com/ratelimiter/core/RateLimitExceededException.java`
  - Exception thrown on denied request by `checkLimit` methods.

- `src/main/java/com/ratelimiter/core/RateLimitKeyResolver.java`
  - Functional interface to convert domain input into `RateLimitKey`.

### Algorithms Package (`algorithms`)
- `src/main/java/com/ratelimiter/algorithms/FixedWindowCounterStrategy.java`
  - Fixed window algorithm implementation.
  - Uses per-key state and lock for thread-safe increments.

- `src/main/java/com/ratelimiter/algorithms/SlidingWindowCounterStrategy.java`
  - Sliding window counter implementation.
  - Uses rolling buckets for smoother enforcement.

### Flow Package (`flow`)
- `src/main/java/com/ratelimiter/flow/Controller.java`
  - API-like entry layer.
  - Converts rate-limit exception to graceful 429-style response.

- `src/main/java/com/ratelimiter/flow/UserService.java`
  - Business logic layer.
  - Decides whether external call is needed.

- `src/main/java/com/ratelimiter/flow/PostProxyClass.java`
  - External-call boundary.
  - Invokes rate limiter right before external provider call.

- `src/main/java/com/ratelimiter/flow/ExternalPostClient.java`
  - Interface for paid external provider client.

- `src/main/java/com/ratelimiter/flow/DemoExternalPostClient.java`
  - Demo external provider client implementation.

- `src/main/java/com/ratelimiter/flow/InMemoryPostCache.java`
  - Local cache for no-external-call path demonstration.

- `src/main/java/com/ratelimiter/flow/Post.java`
  - Post DTO/record.

- `src/main/java/com/ratelimiter/flow/ApiResponse.java`
  - Generic API response wrapper.

---

## Why These Design Choices

1. Strategy pattern for algorithms
- Lets you plug in new algorithms later without touching service/business logic.

2. Limiter check in external proxy, not in controller
- Correctly enforces quota only when paid external resource is about to be consumed.

3. Composite rate-limit key model
- Allows per-tenant, per-customer, per-provider, or mixed dimensions.

4. In-memory concurrent map + per-key lock
- Good throughput while keeping correctness under concurrency.

5. Policy as immutable value object
- Avoids accidental mutation and race bugs.

6. Facade (`RateLimiter`) + factory
- Keeps call sites small and algorithm switching clean.

---

## Intuitive Choices That Feel Right But Are Wrong Here

1. "Rate limit all incoming API requests at controller"
- Feels simple but wrong for this requirement.
- Many API requests never call external paid resource, so quota would be consumed incorrectly.

2. "Use one global counter"
- Intuitive starter approach, but wrong.
- It cannot isolate per-tenant/customer/provider limits.

3. "Put provider-specific checks directly inside service logic"
- Works initially, but destroys pluggability and violates separation of concerns.

4. "Use one giant synchronized block for all keys"
- Easy to reason about, but creates unnecessary contention and poor scalability.

5. "Store exact timestamp log for every request by default"
- Very accurate but may be memory-heavy at scale.
- Sliding counter gives better practical performance/accuracy balance for baseline.

---

## Trade-offs: Fixed Window vs Sliding Window Counter

- Fixed Window
  - Pros: simple, fast, low memory.
  - Cons: boundary burst effect.

- Sliding Window Counter
  - Pros: smoother enforcement, fairer around boundaries.
  - Cons: slightly more CPU/memory due to bucket scan.

---

## UML Class Diagram (Functions + Variables)

```mermaid
classDiagram
    class App {
        +main(args: String[]) void
        -createController(algorithm: RateLimiterAlgorithm, policies: List~RateLimitPolicy~) Controller
        -runScenario(label: String, controller: Controller) void
    }

    class RateLimitDimension {
        <<enumeration>>
        CUSTOMER
        TENANT
        API_KEY
        EXTERNAL_PROVIDER
    }

    class RateLimitKey {
        -EnumMap~RateLimitDimension, String~ dimensions
        -String compositeKey
        +builder() Builder
        +of(dimension: RateLimitDimension, value: String) RateLimitKey
        +dimensions() Map~RateLimitDimension, String~
        +compositeKey() String
        +toString() String
        +equals(o: Object) boolean
        +hashCode() int
    }

    class RateLimitPolicy {
        -String name
        -int maxRequests
        -Duration window
        +RateLimitPolicy(name: String, maxRequests: int, window: Duration)
        +of(name: String, maxRequests: int, window: Duration) RateLimitPolicy
        +name() String
        +maxRequests() int
        +window() Duration
        +windowMillis() long
        +fingerprint() String
    }

    class RateLimitDecision {
        -boolean allowed
        -String algorithm
        -RateLimitPolicy policy
        -long currentCount
        -long remainingRequests
        -long retryAfterMillis
        -String message
        +allowed(algorithm: String, policy: RateLimitPolicy, currentCount: long, remainingRequests: long, message: String) RateLimitDecision
        +denied(algorithm: String, policy: RateLimitPolicy, currentCount: long, retryAfterMillis: long, message: String) RateLimitDecision
        +allowed() boolean
        +algorithm() String
        +policy() RateLimitPolicy
        +currentCount() long
        +remainingRequests() long
        +retryAfterMillis() long
        +message() String
    }

    class RateLimiterAlgorithm {
        <<enumeration>>
        FIXED_WINDOW
        SLIDING_WINDOW
    }

    class RateLimitStrategy {
        <<interface>>
        +name() String
        +check(key: RateLimitKey, policy: RateLimitPolicy, nowMillis: long) RateLimitDecision
    }

    class RateLimiter {
        <<interface>>
        +evaluate(key: RateLimitKey, policy: RateLimitPolicy) RateLimitDecision
        +evaluate(key: RateLimitKey, policies: List~RateLimitPolicy~) RateLimitDecision
        +checkLimit(key: RateLimitKey, policy: RateLimitPolicy) void
        +checkLimit(key: RateLimitKey, policies: List~RateLimitPolicy~) void
    }

    class DefaultRateLimiter {
        -RateLimitStrategy strategy
        -Clock clock
        +DefaultRateLimiter(strategy: RateLimitStrategy, clock: Clock)
        +evaluate(key: RateLimitKey, policy: RateLimitPolicy) RateLimitDecision
        +evaluate(key: RateLimitKey, policies: List~RateLimitPolicy~) RateLimitDecision
        +strategyName() String
    }

    class RateLimiterFactory {
        +create(algorithm: RateLimiterAlgorithm, clock: Clock) RateLimiter
        +createSlidingWindow(clock: Clock, bucketCount: int) RateLimiter
    }

    class RateLimitExceededException {
        -RateLimitKey key
        -RateLimitDecision decision
        +RateLimitExceededException(key: RateLimitKey, decision: RateLimitDecision)
        +key() RateLimitKey
        +decision() RateLimitDecision
    }

    class RateLimitKeyResolver~T~ {
        <<interface>>
        +resolve(input: T) RateLimitKey
    }

    class FixedWindowCounterStrategy {
        -ConcurrentHashMap~String, FixedWindowState~ states
        -long staleEntryTtlMillis
        -long cleanupIntervalMillis
        -AtomicLong lastCleanupMillis
        +FixedWindowCounterStrategy()
        +FixedWindowCounterStrategy(staleEntryTtlMillis: long, cleanupIntervalMillis: long)
        +name() String
        +check(key: RateLimitKey, policy: RateLimitPolicy, nowMillis: long) RateLimitDecision
    }

    class SlidingWindowCounterStrategy {
        -ConcurrentHashMap~String, SlidingWindowState~ states
        -int bucketCount
        -long staleEntryTtlMillis
        -long cleanupIntervalMillis
        -AtomicLong lastCleanupMillis
        +SlidingWindowCounterStrategy()
        +SlidingWindowCounterStrategy(bucketCount: int, staleEntryTtlMillis: long, cleanupIntervalMillis: long)
        +name() String
        +check(key: RateLimitKey, policy: RateLimitPolicy, nowMillis: long) RateLimitDecision
    }

    class Controller {
        -UserService userService
        +Controller(userService: UserService)
        +getPosts(clientId: String) ApiResponse~List~Post~~
        +getProfile(clientId: String) ApiResponse~String~
    }

    class UserService {
        -PostProxyClass postProxy
        -InMemoryPostCache localCache
        +UserService(postProxy: PostProxyClass, localCache: InMemoryPostCache)
        +getPosts(clientId: String) List~Post~
        +getProfile(clientId: String) String
        -requiresExternalCall(clientId: String) boolean
    }

    class PostProxyClass {
        -RateLimiter rateLimiter
        -List~RateLimitPolicy~ externalCallPolicies
        -RateLimitKeyResolver~String~ keyResolver
        -ExternalPostClient externalPostClient
        +PostProxyClass(rateLimiter: RateLimiter, externalCallPolicy: RateLimitPolicy, keyResolver: RateLimitKeyResolver~String~, externalPostClient: ExternalPostClient)
        +PostProxyClass(rateLimiter: RateLimiter, externalCallPolicies: List~RateLimitPolicy~, keyResolver: RateLimitKeyResolver~String~, externalPostClient: ExternalPostClient)
        +getPosts(clientId: String) List~Post~
        -remoteResourceAPICall(clientId: String) List~Post~
    }

    class ExternalPostClient {
        <<interface>>
        +fetchPosts(clientId: String) List~Post~
    }

    class DemoExternalPostClient {
        -AtomicInteger callCount
        +fetchPosts(clientId: String) List~Post~
        +callCount() int
    }

    class InMemoryPostCache {
        -Map~String, List~Post~~ postsByClient
        +InMemoryPostCache()
        +getPosts(clientId: String) List~Post~
    }

    class Post {
        +String id
        +String title
        +String source
    }

    class ApiResponse~T~ {
        +int statusCode
        +T body
        +String message
    }

    RateLimitStrategy <|.. FixedWindowCounterStrategy
    RateLimitStrategy <|.. SlidingWindowCounterStrategy
    RateLimiter <|.. DefaultRateLimiter

    DefaultRateLimiter --> RateLimitStrategy
    RateLimiterFactory --> RateLimiterAlgorithm
    RateLimiterFactory --> DefaultRateLimiter

    Controller --> UserService
    UserService --> PostProxyClass
    UserService --> InMemoryPostCache
    PostProxyClass --> RateLimiter
    PostProxyClass --> RateLimitKeyResolver~String~
    PostProxyClass --> ExternalPostClient
    DemoExternalPostClient ..|> ExternalPostClient

    App --> Controller
```

---

## Quick Run

```bash
mvn -q -DskipTests compile exec:java -Dexec.mainClass=com.ratelimiter.App
```

This is the safest command after cleaning build artifacts.
