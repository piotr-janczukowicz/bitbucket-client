package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitSnapshot;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.client.internal.RateLimitHeaders;
import io.github.piotr_janczukowicz.http.client.internal.RateLimitTracker;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Reads the quota that a Bitbucket Cloud response reports. Cloud reports no count left and no reset time, so a snapshot
 * is tracked by the time it was first seen: two snapshots of one resource show the same quota when their limit and
 * near-limit state are equal.
 */
final class BitbucketRateLimitReading implements RateLimitTracker.Reader<BitbucketRateLimitSnapshot> {

    static final BitbucketRateLimitReading INSTANCE = new BitbucketRateLimitReading();

    private static final int NOT_REPORTED = -1;

    private BitbucketRateLimitReading() {}

    @Override
    public String name(final BitbucketRateLimitSnapshot snapshot) {
        return snapshot.resource();
    }

    @Override
    public int limit(final BitbucketRateLimitSnapshot snapshot) {
        return snapshot.limit();
    }

    /**
     * Stands in for the count left, which Bitbucket does not report.
     *
     * @param snapshot a snapshot
     * @return {@code -1}
     */
    @Override
    public int remaining(final BitbucketRateLimitSnapshot snapshot) {
        return NOT_REPORTED;
    }

    /**
     * Stands in for the reset time, which Bitbucket does not report: a later observation of a resource is a later state
     * of it.
     *
     * @param snapshot a snapshot
     * @return when the snapshot was observed
     */
    @Override
    public Instant resetAt(final BitbucketRateLimitSnapshot snapshot) {
        return snapshot.observedAt();
    }

    @Override
    public boolean isSameQuota(final BitbucketRateLimitSnapshot first, final BitbucketRateLimitSnapshot second) {
        return first.limit() == second.limit() && first.nearLimit() == second.nearLimit();
    }

    /**
     * Reads the quota of a response.
     *
     * @param headers headers of the response
     * @param observedAt when the response was received
     * @return the quota, or empty if the response lacks {@code X-RateLimit-Limit} or it is not a whole number of at
     *     least zero, as in a Data Center response
     * @throws NullPointerException if an argument is {@code null}
     */
    static Optional<BitbucketRateLimitSnapshot> read(final HttpHeaders headers, final Instant observedAt) {
        requireNonNull(headers, "headers");
        requireNonNull(observedAt, "observedAt");
        final OptionalInt limit = headers.getInt(BitbucketHeaders.RATE_LIMIT_LIMIT);
        if (limit.isEmpty() || limit.getAsInt() < 0) {
            return Optional.empty();
        }
        final String resource = RateLimitHeaders.name(
                headers, BitbucketHeaders.RATE_LIMIT_RESOURCE, BitbucketRateLimitSnapshot.UNKNOWN_RESOURCE);
        return Optional.of(
                new BitbucketRateLimitSnapshot(resource, limit.getAsInt(), isNearLimit(headers), observedAt));
    }

    private static boolean isNearLimit(final HttpHeaders headers) {
        return headers.get(BitbucketHeaders.RATE_LIMIT_NEAR_LIMIT)
                .map(String::strip)
                .filter("true"::equalsIgnoreCase)
                .isPresent();
    }
}
