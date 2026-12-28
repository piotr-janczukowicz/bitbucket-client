package io.github.piotr_janczukowicz.bitbucket.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.http.client.authentication.Authentication;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProvider;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketAuthenticationProvidersTest {

    private static final String AUTHORIZATION = "Authorization";

    @Test
    void apiToken_shouldSendBasicWithTheEmail_whenBuilt() {
        final AuthenticationProvider provider = BitbucketAuthenticationProviders.apiToken("me@example.test", "tok");

        final Authentication authentication = provider.authentication().orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(authentication.headerName()).isEqualTo(AUTHORIZATION);
            softly.assertThat(authentication.headerValue()).isEqualTo("Basic " + base64("me@example.test:tok"));
        });
    }

    @Test
    void accessToken_shouldSendBearer_whenBuilt() {
        final AuthenticationProvider provider = BitbucketAuthenticationProviders.accessToken("tok");

        final Authentication authentication = provider.authentication().orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(authentication.headerName()).isEqualTo(AUTHORIZATION);
            softly.assertThat(authentication.headerValue()).isEqualTo("Bearer tok");
        });
    }

    @Test
    void basic_shouldSendBasic_whenBuilt() {
        final AuthenticationProvider provider = BitbucketAuthenticationProviders.basic("alice", "secret");

        final Authentication authentication = provider.authentication().orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(authentication.headerName()).isEqualTo(AUTHORIZATION);
            softly.assertThat(authentication.headerValue()).isEqualTo("Basic " + base64("alice:secret"));
        });
    }

    @Test
    void oauth_shouldRefuseNull_whenAnArgumentIsNull() {
        final Throwable withoutTokens =
                catchThrowable(() -> BitbucketAuthenticationProviders.oauth(null, token -> true));
        final Throwable withoutRenewal =
                catchThrowable(() -> BitbucketAuthenticationProviders.oauth(() -> "tok", null));

        assertSoftly(softly -> {
            softly.assertThat(withoutTokens).isInstanceOf(NullPointerException.class);
            softly.assertThat(withoutRenewal).isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void apiToken_shouldRefuseTheEmail_whenItIsBlank() {
        final Throwable thrown = catchThrowable(() -> BitbucketAuthenticationProviders.apiToken(" ", "tok"));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_shouldRejectInstantiation_whenCalledViaReflection() throws Exception {
        final Constructor<BitbucketAuthenticationProviders> constructor =
                BitbucketAuthenticationProviders.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    private static String base64(final String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
