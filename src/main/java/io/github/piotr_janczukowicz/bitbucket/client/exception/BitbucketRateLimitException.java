package io.github.piotr_janczukowicz.bitbucket.client.exception;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitSnapshot;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpMethod;
import io.github.piotr_janczukowicz.http.transport.RateLimitGateHeaders;
import java.io.Serial;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Bitbucket answered 429 and the client gave up waiting. The rate-limit headers of the answer are in
 * {@link #headers()}, and what the client read from them is in {@link #rateLimit()} and {@link #retryAt()}.
 */
public final class BitbucketRateLimitException extends BitbucketApiException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @Nullable BitbucketRateLimitSnapshot rateLimit;

    private final @Nullable Instant retryAt;

    private final boolean blockedLocally;

    /**
     * Describes a failed response.
     *
     * @param message what went wrong, from the body or the status; cut to a readable length
     * @param response status, body, headers and request of the failed call
     * @param rateLimit the quota that the rate-limit headers of the response describe, or {@code null} if they are
     *     missing or unusable
     * @param retryAt when Bitbucket will accept a request again, or {@code null} if the response does not say
     * @throws NullPointerException if {@code response} is {@code null}
     */
    public BitbucketRateLimitException(
            final String message,
            final ResponseDetails response,
            final @Nullable BitbucketRateLimitSnapshot rateLimit,
            final @Nullable Instant retryAt) {
        super(
                requireNonNull(response, "response").statusCode(),
                message,
                response.rawBody(),
                response.headers(),
                response.method(),
                response.uri());
        this.rateLimit = rateLimit;
        this.retryAt = retryAt;
        this.blockedLocally = RateLimitGateHeaders.isPresent(response.headers());
    }

    /**
     * The quota that the rate-limit headers of the response describe: the hourly limit of the resource and whether less
     * than a fifth of it is left.
     *
     * @return the quota, or empty if the response lacks {@code X-RateLimit-Limit} or it is not usable, as in every Data
     *     Center response
     */
    public Optional<BitbucketRateLimitSnapshot> rateLimit() {
        return Optional.ofNullable(rateLimit);
    }

    /**
     * The earliest moment Bitbucket can be expected to accept a request again: {@code Retry-After} counted from the
     * moment the response arrived. It is a minimum, so a caller that retries at that moment should add a margin.
     *
     * @return the moment, or empty if the response has no positive {@code Retry-After}
     */
    public Optional<Instant> retryAt() {
        return Optional.ofNullable(retryAt);
    }

    /**
     * Whether the client refused to send the request because an earlier response reported a limit that is still in
     * force. The rate-limit data of this exception is then that of the earlier rejection, and no request reached
     * Bitbucket.
     *
     * @return {@code true} if the response behind this exception was replayed by the client, {@code false} if Bitbucket
     *     sent it
     */
    public boolean isBlockedLocally() {
        return blockedLocally;
    }

    /**
     * What the failed response and its request were.
     *
     * @param statusCode HTTP status of the response
     * @param rawBody response body as text, or {@code null}
     * @param headers response headers; secrets in them are hidden when the exception is printed
     * @param method HTTP method of the request, or {@code null}
     * @param uri request URI, or {@code null}
     */
    public record ResponseDetails(
            int statusCode,
            @Nullable String rawBody,
            HttpHeaders headers,
            @Nullable HttpMethod method,
            @Nullable URI uri) {}
}
