package io.github.piotr_janczukowicz.bitbucket.client;

import io.github.piotr_janczukowicz.bitbucket.client.internal.DefaultBitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitSnapshot;
import io.github.piotr_janczukowicz.http.client.HttpClientExecutor;
import io.github.piotr_janczukowicz.pagination.PaginationConfiguration;
import java.util.Map;
import java.util.Optional;

/**
 * Sends requests to the REST API of Bitbucket Cloud or of one Bitbucket Data Center instance, with the credentials it
 * was created with. Create one with {@link BitbucketClients}, once per credential, and share it: it owns the transport,
 * the retry state and the response cache. Close it when the application is done with it.
 *
 * <p>Request paths are relative to the API root: {@code /2.0/} on Bitbucket Cloud, so {@code repositories/ws} reaches
 * {@code https://api.bitbucket.org/2.0/repositories/ws}, and {@code /rest/} of a Data Center instance, so
 * {@code api/latest/projects} reaches {@code https://bitbucket.example.com/rest/api/latest/projects}.
 *
 * <p>A Data Center client adds the headers that Data Center's XSRF check asks for to every request it sends, retries
 * and redirects included: {@code Content-Type: application/json} on a {@code POST}, {@code PUT} or {@code PATCH} that
 * has neither a body nor a {@code Content-Type}, and {@code X-Atlassian-Token: no-check} on a
 * {@code multipart/form-data} request. A header that the request sets itself is kept.
 */
public sealed interface BitbucketClient extends HttpClientExecutor, AutoCloseable permits DefaultBitbucketClient {

    /**
     * The Bitbucket offering this client talks to: the flavor it was configured with, or the one its base URI implies.
     *
     * @return the flavor
     */
    BitbucketFlavor flavor();

    /**
     * The quota that the latest response reported. Bitbucket Cloud reports the hourly limit of the resource a request
     * counts against and whether it is nearly used up, but only for some credentials and endpoints (access tokens on
     * endpoints with scaled limits), so it may stay empty. Data Center reports none, so this stays empty there. A call
     * that sets its own {@code Authorization} header is kept under that credential and is not observed, and a response
     * the client replays for a rate limit still in force is not counted.
     *
     * @return the quota of the latest response that carried one, or empty if none did yet
     */
    Optional<BitbucketRateLimitSnapshot> lastRateLimit();

    /**
     * The latest quota that was reported for a resource, as {@link #lastRateLimit()} reads it. A response that does not
     * name its resource is kept under {@value BitbucketRateLimitSnapshot#UNKNOWN_RESOURCE}.
     *
     * @param resource name of the rate-limited resource, as Bitbucket Cloud reports it
     * @return the quota of the latest response that carried one for that resource, or empty if none did yet
     * @throws NullPointerException if {@code resource} is {@code null}
     */
    Optional<BitbucketRateLimitSnapshot> lastRateLimit(String resource);

    /**
     * The latest quota of every resource that was seen.
     *
     * @return an unmodifiable copy keyed by resource name
     */
    Map<String, BitbucketRateLimitSnapshot> lastRateLimits();

    /**
     * Page size and page limit of list calls.
     *
     * @return the pagination settings
     */
    PaginationConfiguration pagination();

    @Override
    void close();
}
