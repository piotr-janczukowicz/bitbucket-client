package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.internal.BitbucketApiBase;
import io.github.piotr_janczukowicz.bitbucket.client.internal.BitbucketCredentialHeaders;
import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitListener;
import io.github.piotr_janczukowicz.http.client.ServiceClientSettings;
import io.github.piotr_janczukowicz.http.client.internal.ClientSettings;
import java.net.URI;
import java.time.Duration;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * Settings of a Bitbucket client: the settings every service client shares, and the rate-limit listener and flavor of a
 * Bitbucket service. Build one with {@link #builder()}; {@link #defaults()} targets Bitbucket Cloud.
 *
 * <p>The base URI of the shared settings is the API of Bitbucket Cloud, {@code https://api.bitbucket.org/2.0/}, which
 * is the default, or the root of a Data Center instance, such as {@code https://bitbucket.example.test} or
 * {@code https://example.com/bitbucket}, to which the client appends {@code /rest/}. The base URI is kept as given. The
 * flavor follows the host of the base URI unless it is set. Defaults: the transport defaults of
 * {@link ServiceClientSettings}, with no pause between mutations.
 *
 * <p>The constructor refuses a {@code null} {@code settings} with a {@link NullPointerException}. It then refuses, with
 * an {@link IllegalArgumentException} and in this order, a base URI that is not an acceptable API root for the flavor,
 * set or implied by the host, such as the web site {@code https://bitbucket.org} or a Data Center flavor on
 * {@code api.bitbucket.org}; and default headers that set {@code Authorization}, which
 * {@link BitbucketAuthenticationProviders} send.
 *
 * @param settings the shared settings of the client
 * @param rateLimitListener listener of the rate-limit quota that responses report, or {@code null} for none
 * @param flavor the flavor of the service, or {@code null} to derive it from the base URI
 */
public record BitbucketClientConfiguration(
        ServiceClientSettings settings,
        @Nullable BitbucketRateLimitListener rateLimitListener,
        @Nullable BitbucketFlavor flavor) {

    /** The API of Bitbucket Cloud, the service a configuration targets unless it names another. */
    public static final URI DEFAULT_BASE_URI = URI.create("https://api.bitbucket.org/2.0/");

    private static final ServiceClientSettings.Defaults DEFAULTS =
            new ServiceClientSettings.Defaults(DEFAULT_BASE_URI, UnaryOperator.identity(), Duration.ZERO);

    private static final String CREDENTIAL_HEADER_REASON =
            "the credentials come from the authentication provider, such as"
                    + " BitbucketAuthenticationProviders.accessToken";

    public BitbucketClientConfiguration {
        requireNonNull(settings, "settings");
        BitbucketApiBase.of(settings.baseUri(), flavor);
        ClientSettings.requireNoHeaders(settings, BitbucketCredentialHeaders.NAMES, CREDENTIAL_HEADER_REASON);
    }

    /**
     * A configuration with every default, targeting Bitbucket Cloud.
     *
     * @return the default configuration
     */
    public static BitbucketClientConfiguration defaults() {
        return builder().build();
    }

    /**
     * Starts a configuration with every default, targeting Bitbucket Cloud.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /** Collects the settings of a {@link BitbucketClientConfiguration}; {@link #build()} checks them. */
    public static final class Builder {

        private ServiceClientSettings.Builder settings = ServiceClientSettings.builder(DEFAULTS);
        private @Nullable BitbucketRateLimitListener rateLimitListener;
        private @Nullable BitbucketFlavor flavor;

        private Builder() {}

        /**
         * Changes the shared settings, such as the base URI, the default headers or the transport. The customiser is
         * applied at once to the settings builder this builder holds, so the changes of several calls add up. The
         * customiser receives the builder that already holds the Bitbucket presets; a customiser that returns a fresh
         * builder drops them.
         *
         * @param customiser changes the builder it is given and returns the builder to keep
         * @return this builder
         * @throws NullPointerException if {@code customiser} or the builder it returns is {@code null}
         */
        public Builder settings(final UnaryOperator<ServiceClientSettings.Builder> customiser) {
            this.settings =
                    requireNonNull(requireNonNull(customiser, "customiser").apply(settings), "customised settings");
            return this;
        }

        /**
         * Listener of the rate-limit quota that responses report, called for every response that carries one.
         *
         * @param listener the listener, or {@code null} for none
         * @return this builder
         */
        public Builder rateLimitListener(final @Nullable BitbucketRateLimitListener listener) {
            this.rateLimitListener = listener;
            return this;
        }

        /**
         * The flavor of the service, for one that the base URI does not reveal, such as a Data Center instance behind a
         * proxy host.
         *
         * @param flavor the flavor, or {@code null} to derive it from the base URI
         * @return this builder
         */
        public Builder flavor(final @Nullable BitbucketFlavor flavor) {
            this.flavor = flavor;
            return this;
        }

        /**
         * Builds and checks the configuration.
         *
         * @return the configuration
         * @throws IllegalArgumentException if a check of the shared settings fails (see {@link ServiceClientSettings}),
         *     or a check of the configuration fails (see {@link BitbucketClientConfiguration})
         */
        public BitbucketClientConfiguration build() {
            return new BitbucketClientConfiguration(settings.build(), rateLimitListener, flavor);
        }
    }
}
