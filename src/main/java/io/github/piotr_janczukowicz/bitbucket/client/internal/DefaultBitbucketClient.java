package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClientConfiguration;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitListener;
import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitSnapshot;
import io.github.piotr_janczukowicz.http.HttpHeaderNames;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpUserAgents;
import io.github.piotr_janczukowicz.http.client.HttpClient;
import io.github.piotr_janczukowicz.http.client.ServiceClientSettings;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProvider;
import io.github.piotr_janczukowicz.http.client.internal.ClientBuilds;
import io.github.piotr_janczukowicz.http.client.internal.RateLimitTracker;
import io.github.piotr_janczukowicz.http.client.internal.ServiceClient;
import io.github.piotr_janczukowicz.http.transport.HttpTransport;
import java.time.Clock;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The {@link BitbucketClient} over a {@link HttpClient}: it resolves request paths against the API root of the service
 * and sends {@code Accept} and {@code User-Agent} with every request. Create it through
 * {@link io.github.piotr_janczukowicz.bitbucket.client.BitbucketClients}; this type is not part of the supported API.
 */
public final class DefaultBitbucketClient extends ServiceClient<BitbucketRateLimitSnapshot> implements BitbucketClient {

    // A response depends on the representation that Accept asks for, so Accept keys the cache.
    static final ServiceClient.Profile<BitbucketRateLimitSnapshot> PROFILE = new ServiceClient.Profile<>(
            "Bitbucket",
            BitbucketCredentialHeaders.NAMES,
            Set.of(HttpHeaderNames.ACCEPT),
            BitbucketRateLimitReading.INSTANCE,
            BitbucketRateLimitReading::read,
            headers -> {});

    private static final String DEFAULT_ACCEPT = "application/json";

    private final BitbucketFlavor flavor;

    private DefaultBitbucketClient(
            final HttpClient.Builder http,
            final BitbucketClientConfiguration configuration,
            final BitbucketFlavor flavor,
            final RateLimitTracker<BitbucketRateLimitSnapshot> rateLimits) {
        super(http, configuration.settings().pagination(), rateLimits);
        this.flavor = flavor;
    }

    @Override
    public BitbucketFlavor flavor() {
        return flavor;
    }

    /**
     * Starts a client.
     *
     * @param transport the transport stack the client sends through; the client closes it
     * @param configuration the settings
     * @param auth source of the credentials
     * @return a builder that still needs the user agent
     * @throws NullPointerException if an argument is {@code null}
     */
    static Builder builder(
            final HttpTransport transport,
            final BitbucketClientConfiguration configuration,
            final AuthenticationProvider auth) {
        return new Builder(transport, configuration, auth);
    }

    /** Builds a {@link DefaultBitbucketClient} over a transport stack, with the settings of a configuration. */
    public static final class Builder {

        private final HttpTransport transport;
        private final BitbucketClientConfiguration configuration;
        private final AuthenticationProvider auth;
        private @Nullable String userAgent;
        private Clock clock = Clock.systemUTC();

        private Builder(
                final HttpTransport transport,
                final BitbucketClientConfiguration configuration,
                final AuthenticationProvider auth) {
            this.transport = requireNonNull(transport, "transport");
            this.configuration = requireNonNull(configuration, "configuration");
            this.auth = requireNonNull(auth, "auth");
        }

        /**
         * The {@code User-Agent} of every request.
         *
         * @param userAgent the value; visible ASCII only, not blank
         * @return this builder
         * @throws NullPointerException if {@code userAgent} is {@code null}
         * @throws IllegalArgumentException if it is blank or holds a character that is not visible ASCII
         */
        public Builder userAgent(final String userAgent) {
            this.userAgent = HttpUserAgents.requireValid(userAgent);
            return this;
        }

        /**
         * Builds the client. If that fails, the transport is closed, because no client owns it yet.
         *
         * @return the client
         * @throws NullPointerException if no user agent was set
         * @throws IllegalStateException if the base URI is plain {@code http} to a remote host and that is not allowed
         */
        public DefaultBitbucketClient build() {
            final ServiceClientSettings settings = configuration.settings();
            final BitbucketApiBase apiBase = BitbucketApiBase.of(settings.baseUri(), configuration.flavor());
            return ClientBuilds.build(
                    transport,
                    PROFILE.vendor(),
                    settings.baseUri(),
                    settings.allowInsecureHttp(),
                    userAgent,
                    () -> "flavor " + apiBase.flavor(),
                    agent -> construct(agent, apiBase));
        }

        /**
         * Clock that stamps the rate-limit quota of each response, see {@link BitbucketClient#lastRateLimit()}, and
         * that the error mapping reads. Defaults to {@link Clock#systemUTC()}.
         *
         * @param clock clock that stamps each observed quota
         * @return this builder
         * @throws NullPointerException if {@code clock} is {@code null}
         */
        Builder clock(final Clock clock) {
            this.clock = requireNonNull(clock, "clock");
            return this;
        }

        private DefaultBitbucketClient construct(final String agent, final BitbucketApiBase apiBase) {
            final BitbucketRateLimitListener listener = configuration.rateLimitListener();
            final RateLimitTracker<BitbucketRateLimitSnapshot> rateLimits =
                    tracker(PROFILE, clock, listener == null ? null : listener::onRateLimit);
            final HttpClient.Builder http = http(
                    transport,
                    apiBase.apiUri(),
                    defaultHeaders(
                            DEFAULT_ACCEPT,
                            agent,
                            HttpHeaders.empty(),
                            configuration.settings().defaultHeaders()),
                    apiBase.originGuard(),
                    new BitbucketErrors(clock),
                    auth,
                    PROFILE,
                    rateLimits,
                    configuration.settings().callObserver());
            return new DefaultBitbucketClient(http, configuration, apiBase.flavor(), rateLimits);
        }
    }
}
