package io.github.piotr_janczukowicz.bitbucket.client.ratelimit;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireAtLeast;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/**
 * The quota that a Bitbucket Cloud response reports. Cloud reports the hourly limit of the resource that a request
 * counts against and whether less than a fifth of it is left. It never reports the count left or a reset time. Data
 * Center reports no quota, so a Data Center client produces no snapshot. Cloud sends the headers only for some
 * credentials and endpoints (access tokens on endpoints with scaled limits), so a client may never get a snapshot.
 *
 * <p>A blank {@code resource} or a negative {@code limit} is refused with an {@link IllegalArgumentException}, a
 * {@code null} {@code observedAt} with a {@link NullPointerException}.
 *
 * @param resource name of the rate-limited resource that the figures belong to, or {@value #UNKNOWN_RESOURCE} if the
 *     response did not name it
 * @param limit the requests the client may send in the hour
 * @param nearLimit whether Bitbucket reports that less than a fifth of the limit is left
 * @param observedAt when the client first saw this limit and near-limit state; later responses with the same state keep
 *     it
 */
public record BitbucketRateLimitSnapshot(String resource, int limit, boolean nearLimit, Instant observedAt)
        implements Serializable {

    /** Resource name of a response that carries quota headers but does not name the resource. */
    public static final String UNKNOWN_RESOURCE = "unknown";

    @Serial
    private static final long serialVersionUID = 1L;

    public BitbucketRateLimitSnapshot {
        requireNotBlank(resource, "resource");
        requireAtLeast(limit, 0, "limit");
        requireNonNull(observedAt, "observedAt");
    }
}
