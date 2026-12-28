package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.test.http.StubHttpServer.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketUnauthorizedException;
import io.github.piotr_janczukowicz.http.HttpResponse;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProvider;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.test.http.StubHttpServer.RecordedRequest;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class BitbucketAuthIntegrationTest {

    private static final String AGENT = "bitbucket-test/1.0";
    private static final String AUTHORIZATION = "Authorization";
    private static final String CLOUD_PATH = "/2.0/user";
    private static final String DATA_CENTER_PATH = "/rest/api/latest/projects";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    @ParameterizedTest
    @MethodSource("credentials")
    void execute_shouldSendTheCredential_whenTheFlavorUsesIt(
            final BitbucketFlavor flavor, final AuthenticationProvider auth, final String expected) throws IOException {
        final String path = pathOf(flavor);
        HTTP.stub(GET, path, 200);

        try (BitbucketClient client = client(flavor, auth)) {
            client.execute(HttpCall.get(relative(flavor)));
        }

        HTTP.verifyHeader(GET, path, AUTHORIZATION, expected);
    }

    @Test
    void execute_shouldRenewTheOAuthToken_whenCloudAnswers401() throws IOException {
        HTTP.stub(GET, CLOUD_PATH, status(401), status(200));
        final AtomicReference<String> token = new AtomicReference<>("expired");
        final AuthenticationProvider auth = BitbucketAuthenticationProviders.oauth(token::get, refused -> {
            token.set("renewed");
            return true;
        });

        final HttpResponse response;
        try (BitbucketClient client = client(BitbucketFlavor.CLOUD, auth)) {
            response = client.execute(HttpCall.get("user"));
        }

        final List<RecordedRequest> requests = HTTP.requests();
        assertSoftly(softly -> {
            softly.assertThat(response.statusCode()).isEqualTo(200);
            softly.assertThat(requests).hasSize(2);
            softly.assertThat(requests.getFirst().header(AUTHORIZATION)).contains("Bearer expired");
            softly.assertThat(requests.getLast().header(AUTHORIZATION)).contains("Bearer renewed");
        });
    }

    @ParameterizedTest
    @EnumSource(BitbucketFlavor.class)
    void execute_shouldThrowUnauthorized_whenTheCredentialIsRefused(final BitbucketFlavor flavor) {
        HTTP.stub(GET, pathOf(flavor), 401);

        final Throwable thrown;
        try (BitbucketClient client = client(flavor, BitbucketAuthenticationProviders.accessToken("refused"))) {
            thrown = catchThrowable(() -> client.execute(HttpCall.get(relative(flavor))));
        }

        assertThat(thrown).isInstanceOf(BitbucketUnauthorizedException.class);
    }

    static Stream<Arguments> credentials() {
        return Stream.of(
                Arguments.of(
                        BitbucketFlavor.CLOUD,
                        BitbucketAuthenticationProviders.apiToken("me@example.test", "api-token"),
                        "Basic " + base64("me@example.test:api-token")),
                Arguments.of(
                        BitbucketFlavor.CLOUD,
                        BitbucketAuthenticationProviders.accessToken("cloud-token"),
                        "Bearer cloud-token"),
                Arguments.of(
                        BitbucketFlavor.DATA_CENTER,
                        BitbucketAuthenticationProviders.basic("alice", "secret"),
                        "Basic " + base64("alice:secret")),
                Arguments.of(
                        BitbucketFlavor.DATA_CENTER,
                        BitbucketAuthenticationProviders.accessToken("http-token"),
                        "Bearer http-token"));
    }

    private static BitbucketClient client(final BitbucketFlavor flavor, final AuthenticationProvider auth) {
        return BitbucketClients.create(
                auth,
                AGENT,
                BitbucketClientConfiguration.builder()
                        .settings(s -> s.baseUri(HTTP.baseUri()))
                        .flavor(flavor)
                        .build());
    }

    private static String pathOf(final BitbucketFlavor flavor) {
        return flavor == BitbucketFlavor.CLOUD ? CLOUD_PATH : DATA_CENTER_PATH;
    }

    private static String relative(final BitbucketFlavor flavor) {
        return flavor == BitbucketFlavor.CLOUD ? "user" : "api/latest/projects";
    }

    private static String base64(final String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
