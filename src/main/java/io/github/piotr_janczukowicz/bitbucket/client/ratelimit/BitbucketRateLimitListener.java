package io.github.piotr_janczukowicz.bitbucket.client.ratelimit;

/**
 * Receives the rate-limit quota that Bitbucket reports. Bitbucket Cloud reports a quota; Bitbucket Data Center reports
 * none, so a listener of a Data Center client is never called. The listener is called for each response that carries
 * it, on the thread that received the response. It should return quickly. A failure it throws is logged and does not
 * affect the call. A call that sets its own {@code Authorization} header is not observed: it is kept under that
 * credential, apart from the client's. A response that the client replays for a rate limit still in force is not
 * reported either.
 */
@FunctionalInterface
public interface BitbucketRateLimitListener {

    /**
     * Called with the quota of a response.
     *
     * @param snapshot the quota that the response reported
     */
    void onRateLimit(BitbucketRateLimitSnapshot snapshot);
}
