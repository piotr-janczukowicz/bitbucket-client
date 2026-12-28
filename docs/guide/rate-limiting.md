# Rate limiting in depth

Previous: [Authentication in depth](authentication.md) · Next: [Exception handling](exception-handling.md) · [Guide index](README.md)

Bitbucket answers a rate-limited request with `429`. Cloud documents its limits as an hourly quota per resource
([Cloud rate limits](https://support.atlassian.com/bitbucket-cloud/docs/api-request-limits/)); Data Center lets the administrator
configure rate limiting. The client waits and retries for you.

## Configuring

`RetryConfiguration` holds the rate-limit options: the longest wait the client accepts (`maxRateLimitWait`, five minutes
by default), the shortest (`minRateLimitWait`, a minute by default), the number of attempts (`maxRateLimitAttempts`), the
backoff and the jitter. You can tune them, but you cannot switch the handling off.

```java
RetryConfiguration retry = RetryConfiguration.builder()
        .maxRateLimitWait(Duration.ofMinutes(2))
        .maxRateLimitAttempts(3)
        .build();
BitbucketClientConfiguration configuration =
        BitbucketClientConfiguration.builder().settings(s -> s.retry(retry)).build();
```

## How a limit is read

- Every `429` is a rate limit, and no other status is, so a `403` is never one.
- `Retry-After`, the seconds to wait, is the wait that Bitbucket asks for.
- A `429` without a usable `Retry-After` waits `minRateLimitWait`, and each further `429` without one waits twice as
  long as the one before, up to `maxRateLimitWait`.

## Cloud's quota headers

A Cloud response may carry `X-RateLimit-Limit`, the requests allowed in the hour, `X-RateLimit-Resource`, the name of
the rate-limited resource, and `X-RateLimit-NearLimit`, whether less than a fifth of the limit is left. They fill a
`BitbucketRateLimitSnapshot` (`resource`, `limit`, `nearLimit`, `observedAt`). Cloud never reports the count left or a
reset time. A response that has the limit but not the resource is kept under `BitbucketRateLimitSnapshot.UNKNOWN_RESOURCE`.

Cloud sends them only for some credentials and endpoints (access tokens on endpoints with scaled limits); other
responses leave the snapshot empty, so a client may never get one.

Data Center sends none of these headers, so a Data Center client produces no snapshot and calls no listener.

## Long waits fail fast

A wait is accepted up to `maxRateLimitWait` of `RetryConfiguration`. A longer wait is not slept: the call throws
`BitbucketRateLimitException`. A block is held for at most `maxRateLimitBlock`. While a limit is in force the client
sends no request for that credential: it answers with the earlier rejection, and `isBlockedLocally()` of the exception
is `true`. The exception gives `retryAt()`, the earliest moment Bitbucket accepts a request again (a minimum, so add a
margin), and `rateLimit()` for the quota the headers describe, which is empty on Data Center:

```java
try {
    return caller.fetch(HttpCall.get("user"), CurrentUser.class);
} catch (BitbucketRateLimitException e) {
    e.retryAt().ifPresent(at -> log.warn("Bitbucket rate limit, retry after {}", at));
    throw e;
}
```

## Credentials

Blocks, escalations and cached responses belong to one credential and are never shared between credentials. A token is
identified by a digest of its value, never by the value.

A call that sets `Authorization` itself is sent with that credential only. Its blocks and cached responses are kept
under that credential, apart from the client's, and its quota is not reported to `lastRateLimit()` or the listener.

## Unauthenticated requests

`AuthenticationProviders.none()` sends no `Authorization` header. The client keeps such requests under one anonymous
credential per origin, and it cannot see other processes on the same IP address. Authenticated and unauthenticated
requests never share a block or a cached response.

## Conditional requests

The client makes repeated `GET` requests conditional on its own:

- A 200 response with an `ETag` or `Last-Modified` header (and no `no-store`) is kept in memory.
- The next `GET` of the same URL is sent with `If-None-Match` or `If-Modified-Since`.
- A 304 returns the kept response, and its headers refresh the rate-limit state.
- The cache is keyed by the credential, so one user's response is never replayed for another.
- Writes are never cached, and the cache cannot be switched off.

Each limit of `ConditionalCacheConfiguration` is at least 1.

```java
BitbucketClientConfiguration.builder()
        .settings(s -> s.conditionalCache(ConditionalCacheConfiguration.builder()
                .maxEntries(256)
                .maxBodyBytes(2 * 1024 * 1024)
                .maxBytes(16L * 1024 * 1024)
                .build()))
        .build();
```

## Concurrency and pacing

Up to 100 requests run at once by default (`maxConcurrentRequests` of `HttpTransportConfiguration`, from 1 to 100).
`mutationInterval` spaces requests that change state, which keeps a bulk update under a limit before Bitbucket has to
refuse it; it is zero by default. The client always shares a wait between concurrent calls of the same credential, so
threads do not all hit the limit in turn.

```java
BitbucketClientConfiguration.builder()
        .settings(s -> s.transport(t -> t.maxConcurrentRequests(4)).mutationInterval(Duration.ofSeconds(1)))
        .build();
```

## Monitoring

`client.lastRateLimit()` returns the latest `BitbucketRateLimitSnapshot` as an `Optional`, `client.lastRateLimit(resource)`
the latest one of a named resource, and `client.lastRateLimits()` the latest one of every resource seen. To see the quota
of every response, set a `rateLimitListener` on the configuration; `rateLimitEventListener` of `RetryConfiguration`
reports the waits.

```java
BitbucketClientConfiguration.builder()
        .rateLimitListener(snapshot -> {
            if (snapshot.nearLimit()) {
                log.warn("{} is nearly used up: {} requests an hour", snapshot.resource(), snapshot.limit());
            }
        })
        .build();
```
