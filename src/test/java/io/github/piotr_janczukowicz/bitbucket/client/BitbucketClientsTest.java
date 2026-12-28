package io.github.piotr_janczukowicz.bitbucket.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProvider;
import io.github.piotr_janczukowicz.test.TestHosts;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.lang.reflect.Constructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class BitbucketClientsTest {

    private static final AuthenticationProvider AUTH = BitbucketAuthenticationProviders.accessToken("token");
    private static final String AGENT = "bitbucket-test/1.0";

    @Test
    void create_shouldRefuseNull_whenAnArgumentIsNull() {
        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.defaults();

        final Throwable withoutAuth = catchThrowable(() -> BitbucketClients.create(null, AGENT, configuration));
        final Throwable withoutAgent = catchThrowable(() -> BitbucketClients.create(AUTH, null, configuration));
        final Throwable withoutConfiguration = catchThrowable(() -> BitbucketClients.create(AUTH, AGENT, null));

        assertSoftly(softly -> {
            softly.assertThat(withoutAuth).isInstanceOf(NullPointerException.class);
            softly.assertThat(withoutAgent).isInstanceOf(NullPointerException.class);
            softly.assertThat(withoutConfiguration).isInstanceOf(NullPointerException.class);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void create_shouldRefuseTheUserAgent_whenItIsBlank(final String userAgent) {
        final Throwable thrown = catchThrowable(() -> BitbucketClients.create(AUTH, userAgent));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_shouldReturnACloudClient_whenOnlyTheCredentialsAndTheUserAgentAreGiven() {
        final BitbucketFlavor flavor;
        try (BitbucketClient client = BitbucketClients.create(AUTH, AGENT)) {
            flavor = client.flavor();
        }

        assertThat(flavor).isEqualTo(BitbucketFlavor.CLOUD);
    }

    @Test
    void create_shouldReturnAClientOfTheConfiguredService_whenAConfigurationIsGiven() {
        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
                .settings(s -> s.baseUri(TestHosts.DATA_CENTER))
                .build();

        final BitbucketFlavor flavor;
        try (BitbucketClient client = BitbucketClients.create(AUTH, AGENT, configuration)) {
            flavor = client.flavor();
        }

        assertThat(flavor).isEqualTo(BitbucketFlavor.DATA_CENTER);
    }

    @Test
    void constructor_shouldRejectInstantiation_whenCalledViaReflection() throws Exception {
        final Constructor<BitbucketClients> constructor = BitbucketClients.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }
}
