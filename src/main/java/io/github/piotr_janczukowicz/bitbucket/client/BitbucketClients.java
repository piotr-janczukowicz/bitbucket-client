package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.internal.ClientStacks;
import io.github.piotr_janczukowicz.http.HttpUserAgents;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProvider;
import io.github.piotr_janczukowicz.http.transport.HttpTransport;
import io.github.piotr_janczukowicz.http.transport.HttpTransports;
import io.github.piotr_janczukowicz.http.transport.RetryingHttpTransport;

/**
 * Creates {@link BitbucketClient}s. Every client owns its transport, which is closed with the client, and sends through
 * the same stack, outermost first: a conditional response cache, retry with rate-limit waits, pacing of requests that
 * change state (off unless the configuration sets a mutation interval), a limit on concurrent requests, and the OkHttp
 * transport. A Data Center client adds the headers of Data Center's XSRF check just above the OkHttp transport, see
 * {@link BitbucketClient}.
 *
 * <p>Pacing sits above the concurrency limit, so a pause holds no slot, and below retry, so retries are paced too.
 * Every 429 is a rate limit: the client waits as long as its {@code Retry-After} asks, up to the longest rate-limit
 * wait of the retry settings (five minutes by default), and fails at once on a longer one; without a
 * {@code Retry-After} it waits the shortest rate-limit wait (a minute by default), twice as long on each further 429.
 * The stack cannot be switched off: the shared settings of a {@link BitbucketClientConfiguration} refuse retry settings
 * that would disable rate-limit handling. Responses not read with {@code stream(...)} are buffered in memory up to the
 * transport's response size limit.
 *
 * <p><strong>Scope.</strong> The waits and blocks of the retry layer and the cached responses are kept per stack and
 * per credential: a limit or a cached copy of one credential never applies to another, and requests without credentials
 * share one anonymous bucket per origin. A client is thread-safe and meant to be shared, so create one per credential
 * and close it when done.
 */
public final class BitbucketClients {

    private BitbucketClients() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * A client for Bitbucket Cloud with every default.
     *
     * @param auth source of the credentials, such as {@code BitbucketAuthenticationProviders.apiToken(email, token)}
     * @param userAgent the {@code User-Agent} of every request, such as {@code my-app/1.0}
     * @return the client; close it when the application is done with it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code userAgent} is blank or not visible ASCII
     */
    public static BitbucketClient create(final AuthenticationProvider auth, final String userAgent) {
        return create(auth, userAgent, BitbucketClientConfiguration.defaults());
    }

    /**
     * A client for the service that {@code configuration} names.
     *
     * @param auth source of the credentials, such as {@code BitbucketAuthenticationProviders.accessToken(token)}
     * @param userAgent the {@code User-Agent} of every request, such as {@code my-app/1.0}
     * @param configuration the settings
     * @return the client; close it when the application is done with it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code userAgent} is blank or not visible ASCII
     * @throws IllegalStateException if the base URI is plain {@code http} to a remote host and the configuration does
     *     not allow that
     */
    public static BitbucketClient create(
            final AuthenticationProvider auth,
            final String userAgent,
            final BitbucketClientConfiguration configuration) {
        requireNonNull(auth, "auth");
        HttpUserAgents.requireValid(userAgent);
        requireNonNull(configuration, "configuration");
        final HttpTransport okHttp =
                HttpTransports.create(configuration.settings().transport());
        return ClientStacks.assemble(okHttp, auth, userAgent, configuration, RetryingHttpTransport::new)
                .build();
    }
}
