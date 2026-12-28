package io.github.piotr_janczukowicz.bitbucket.client.internal;

/** Names of the Bitbucket response and request headers that the client reads or sets. */
final class BitbucketHeaders {

    /** Hourly requests that the resource of a Cloud response allows. */
    static final String RATE_LIMIT_LIMIT = "X-RateLimit-Limit";

    /** Name of the resource that the Cloud rate-limit headers describe. */
    static final String RATE_LIMIT_RESOURCE = "X-RateLimit-Resource";

    /** {@code true} when less than a fifth of the limit is left. */
    static final String RATE_LIMIT_NEAR_LIMIT = "X-RateLimit-NearLimit";

    /** Marks a request as deliberate, so that Data Center does not refuse it as a cross-site request. */
    static final String ATLASSIAN_TOKEN = "X-Atlassian-Token";

    private BitbucketHeaders() {
        throw new UnsupportedOperationException("Utility class");
    }
}
