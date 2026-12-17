package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClientConfiguration;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.http.client.ServiceClientSettings;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProvider;
import io.github.piotr_janczukowicz.http.client.internal.ClientStack;
import io.github.piotr_janczukowicz.http.transport.HttpTransport;
import io.github.piotr_janczukowicz.http.transport.RateLimitDetector;
import java.util.function.Function;

/**
 * Builds the transport stack and the client on it. Exported only to the modules that build clients over their own
 * transport; it is not part of the API.
 */
public final class ClientStacks {

    private ClientStacks() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Stacks the decorators over {@code base} and starts the client that sends through them. Every 429 is a rate limit:
     * the stack waits as long as its {@code Retry-After} asks, up to the longest rate-limit wait of the retry settings,
     * and fails at once on a longer one; without a {@code Retry-After} it waits the shortest rate-limit wait of the
     * retry settings, doubled on each further 429. On Bitbucket Data Center the headers that its XSRF check asks for
     * are added directly over {@code base}, so every request gets them, retries and redirects included; see
     * {@link io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient}.
     *
     * @param base the transport that reaches the network; closed if the client is refused
     * @param auth source of the credentials
     * @param userAgent the {@code User-Agent} of every request
     * @param configuration the settings
     * @param retrying adds retry to a transport, with the rate-limit detector it is given
     * @return a client builder, with the user agent set
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code userAgent} is not visible ASCII
     */
    public static DefaultBitbucketClient.Builder assemble(
            final HttpTransport base,
            final AuthenticationProvider auth,
            final String userAgent,
            final BitbucketClientConfiguration configuration,
            final ClientStack.RetryLayer retrying) {
        final ServiceClientSettings settings =
                requireNonNull(configuration, "configuration").settings();
        final Function<HttpTransport, DefaultBitbucketClient.Builder> client = stack ->
                DefaultBitbucketClient.builder(stack, configuration, auth).userAgent(userAgent);
        final BitbucketFlavor flavor =
                BitbucketApiBase.of(settings.baseUri(), configuration.flavor()).flavor();
        return switch (flavor) {
            case CLOUD ->
                ClientStack.assembleClient(
                        base, settings, RateLimitDetector.defaults(), DefaultBitbucketClient.PROFILE, retrying, client);
            case DATA_CENTER ->
                ClientStack.assembleClient(
                        base,
                        settings,
                        RateLimitDetector.defaults(),
                        DefaultBitbucketClient.PROFILE,
                        DataCenterRequests.INSTANCE,
                        retrying,
                        client);
        };
    }
}
