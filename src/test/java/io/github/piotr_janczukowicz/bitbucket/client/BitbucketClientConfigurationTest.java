package io.github.piotr_janczukowicz.bitbucket.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitListener;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.transport.HttpTransportConfiguration;
import io.github.piotr_janczukowicz.http.transport.RetryConfiguration;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketClientConfigurationTest {

    @Test
    void defaults_shouldTargetBitbucketCloud_whenNothingIsSet() {
        final int expectedConcurrency =
                HttpTransportConfiguration.builder().build().maxConcurrentRequests();

        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.defaults();

        assertSoftly(softly -> {
            softly.assertThat(configuration.settings().baseUri())
                    .isEqualTo(BitbucketClientConfiguration.DEFAULT_BASE_URI);
            softly.assertThat(configuration.settings().transport().maxConcurrentRequests())
                    .isEqualTo(expectedConcurrency);
            softly.assertThat(configuration.settings().mutationInterval()).isEqualTo(Duration.ZERO);
            softly.assertThat(configuration.flavor()).isNull();
            softly.assertThat(configuration.rateLimitListener()).isNull();
        });
    }

    @Test
    void builder_shouldKeepBothSettings_whenSettingsIsCalledTwice() {
        final URI root = URI.create("https://bitbucket.example.test");
        final RetryConfiguration retry =
                RetryConfiguration.builder().maxIoAttempts(5).build();

        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
                .settings(s -> s.baseUri(root))
                .settings(s -> s.retry(retry))
                .build();

        assertSoftly(softly -> {
            softly.assertThat(configuration.settings().baseUri()).isEqualTo(root);
            softly.assertThat(configuration.settings().retry()).isSameAs(retry);
        });
    }

    @Test
    void builder_shouldKeepTheBaseUriAsGiven_whenItHasNoTrailingSlash() {
        final URI root = URI.create("https://api.bitbucket.org/2.0");

        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
                .settings(s -> s.baseUri(root))
                .build();

        assertThat(configuration.settings().baseUri()).isEqualTo(root);
    }

    @Test
    void build_shouldRefuseAuthorization_whenDefaultHeadersSetIt() {
        final BitbucketClientConfiguration.Builder builder = BitbucketClientConfiguration.builder()
                .settings(s -> s.defaultHeaders(HttpHeaders.of("Authorization", "secret-value")));

        final Throwable thrown = catchThrowable(builder::build);

        assertThat(thrown)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("defaultHeaders must not set Authorization: the credentials come from the "
                        + "authentication provider, such as BitbucketAuthenticationProviders.accessToken");
    }

    @Test
    void build_shouldRefuseTheBaseUri_whenItIsTheWebSite() {
        final BitbucketClientConfiguration.Builder builder =
                BitbucketClientConfiguration.builder().settings(s -> s.baseUri(URI.create("https://bitbucket.org")));

        final Throwable thrown = catchThrowable(builder::build);

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("web site");
    }

    @Test
    void build_shouldRefuseDataCenter_whenTheBaseIsApiBitbucketOrg() {
        final BitbucketClientConfiguration.Builder builder =
                BitbucketClientConfiguration.builder().flavor(BitbucketFlavor.DATA_CENTER);

        final Throwable thrown = catchThrowable(builder::build);

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("api.bitbucket.org");
    }

    @Test
    void build_shouldKeepTheFlavor_whenItIsSet() {
        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
                .settings(s -> s.baseUri(URI.create("http://127.0.0.1:1")))
                .flavor(BitbucketFlavor.CLOUD)
                .build();

        assertThat(configuration.flavor()).isEqualTo(BitbucketFlavor.CLOUD);
    }

    @Test
    void constructor_shouldRefuseUserAgentBeforeAuthorization_whenBothAreSet() {
        final BitbucketClientConfiguration.Builder builder = BitbucketClientConfiguration.builder()
                .settings(s -> s.defaultHeaders(HttpHeaders.of("User-Agent", "other/1.0", "Authorization", "secret")));

        final Throwable thrown = catchThrowable(builder::build);

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("User-Agent");
    }

    @Test
    void constructor_shouldRefuseNull_whenSettingsIsNull() {
        final Throwable thrown = catchThrowable(() -> new BitbucketClientConfiguration(null, null, null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("settings");
    }

    @Test
    void settings_shouldRefuseNull_whenTheCustomiserReturnsNull() {
        final BitbucketClientConfiguration.Builder builder = BitbucketClientConfiguration.builder();

        final Throwable thrown = catchThrowable(() -> builder.settings(s -> null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("customised settings");
    }

    @Test
    void settings_shouldRefuse_whenTheCustomiserIsNull() {
        final BitbucketClientConfiguration.Builder builder = BitbucketClientConfiguration.builder();

        final Throwable thrown = catchThrowable(() -> builder.settings(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("customiser");
    }

    @Test
    void transport_shouldCustomiseCoreDefaults_whenACustomiserIsGiven() {
        final int expectedConcurrency =
                HttpTransportConfiguration.builder().build().maxConcurrentRequests();

        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
                .settings(s -> s.transport(t -> t.maxSlotWait(Duration.ofSeconds(5))))
                .build();

        assertSoftly(softly -> {
            softly.assertThat(configuration.settings().transport().maxConcurrentRequests())
                    .isEqualTo(expectedConcurrency);
            softly.assertThat(configuration.settings().transport().maxSlotWait())
                    .isEqualTo(Duration.ofSeconds(5));
        });
    }

    @Test
    void build_shouldKeepTheRateLimitListener_whenItIsSet() {
        final BitbucketRateLimitListener listener = snapshot -> {};

        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
                .rateLimitListener(listener)
                .build();

        assertThat(configuration.rateLimitListener()).isSameAs(listener);
    }
}
