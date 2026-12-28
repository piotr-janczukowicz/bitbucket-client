package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClientConfiguration;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitSnapshot;
import io.github.piotr_janczukowicz.http.HttpRequest;
import io.github.piotr_janczukowicz.http.HttpResponse;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProviders;
import io.github.piotr_janczukowicz.http.client.internal.ClientBuilds;
import io.github.piotr_janczukowicz.test.TestHosts;
import io.github.piotr_janczukowicz.test.http.HttpResponses;
import io.github.piotr_janczukowicz.test.http.ScriptedTransport;
import io.github.piotr_janczukowicz.testsupport.MutableClock;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import nl.altindag.log.LogCaptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@UnitTest
@Isolated
class DefaultBitbucketClientTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final String AGENT = "bitbucket-test/1.0";
    private static final String LIMIT = "X-RateLimit-Limit";
    private static final String RESOURCE = "X-RateLimit-Resource";
    private static final String NEAR_LIMIT = "X-RateLimit-NearLimit";

    private final MutableClock clock = new MutableClock(NOW);

    @Test
    void build_shouldResolveRequestsUnderTheApiRoot_whenTheFlavorIsDataCenter() throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(ok());

        try (DefaultBitbucketClient client = client(scripted, configuration(TestHosts.DATA_CENTER))) {
            client.execute(HttpCall.get("api/latest/projects"));
        }

        assertThat(scripted.request(0).uri())
                .isEqualTo(URI.create("https://bitbucket.example.test/rest/api/latest/projects"));
    }

    @Test
    void build_shouldResolveRequestsUnderTheApiRoot_whenTheFlavorIsCloud() throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(ok());

        try (DefaultBitbucketClient client = client(scripted, configuration(TestHosts.CLOUD))) {
            client.execute(HttpCall.get("repositories/w"));
        }

        assertThat(scripted.request(0).uri()).isEqualTo(URI.create("https://api.bitbucket.org/2.0/repositories/w"));
    }

    @ParameterizedTest
    @CsvSource({"https://api.bitbucket.org/2.0/, CLOUD", "https://bitbucket.example.test, DATA_CENTER"})
    void flavor_shouldBeTheImpliedOne_whenNoneIsSet(final URI baseUri, final BitbucketFlavor expected) {
        final ScriptedTransport scripted = ScriptedTransport.replying();

        final BitbucketFlavor flavor;
        try (DefaultBitbucketClient client = client(scripted, configuration(baseUri))) {
            flavor = client.flavor();
        }

        assertThat(flavor).isEqualTo(expected);
    }

    @Test
    void build_shouldSendAcceptAndUserAgent_whenARequestIsSent() throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(ok());

        try (DefaultBitbucketClient client = client(scripted, configuration(TestHosts.CLOUD))) {
            client.execute(HttpCall.get("user"));
        }

        final HttpRequest sent = scripted.request(0);
        assertSoftly(softly -> {
            softly.assertThat(sent.headers().get("Accept")).contains("application/json");
            softly.assertThat(sent.headers().get("User-Agent")).contains(AGENT);
        });
    }

    @Test
    void lastRateLimit_shouldKeepTheCloudQuotaPerResource_whenResponsesReportIt() throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(
                ok(LIMIT, "1000", RESOURCE, "api-repositories"),
                ok(LIMIT, "500", RESOURCE, "api-users", NEAR_LIMIT, "true"));
        final List<BitbucketRateLimitSnapshot> told = new ArrayList<>();
        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
                .settings(s -> s.baseUri(TestHosts.CLOUD))
                .rateLimitListener(told::add)
                .build();

        try (DefaultBitbucketClient client = client(scripted, configuration)) {
            client.execute(HttpCall.get("repositories/w"));
            client.execute(HttpCall.get("users/u"));

            assertSoftly(softly -> {
                softly.assertThat(client.lastRateLimits()).containsOnlyKeys("api-repositories", "api-users");
                softly.assertThat(client.lastRateLimit("api-users")).hasValueSatisfying(snapshot -> {
                    softly.assertThat(snapshot.limit()).isEqualTo(500);
                    softly.assertThat(snapshot.nearLimit()).isTrue();
                });
                softly.assertThat(client.lastRateLimit())
                        .map(BitbucketRateLimitSnapshot::resource)
                        .contains("api-users");
                softly.assertThat(told).hasSize(2);
            });
        }
    }

    @Test
    void lastRateLimit_shouldKeepTheFirstObservation_whenTheQuotaIsUnchanged() throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(
                ok(LIMIT, "1000", RESOURCE, "api-repositories"), ok(LIMIT, "1000", RESOURCE, "api-repositories"));

        try (DefaultBitbucketClient client = client(scripted, configuration(TestHosts.CLOUD))) {
            client.execute(HttpCall.get("repositories/w"));
            clock.advance(Duration.ofMinutes(5));
            client.execute(HttpCall.get("repositories/w/r"));

            assertThat(client.lastRateLimit("api-repositories"))
                    .map(BitbucketRateLimitSnapshot::observedAt)
                    .contains(NOW);
        }
    }

    @Test
    void lastRateLimit_shouldStayEmpty_whenTheFlavorIsDataCenter() throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(ok(), ok());

        try (DefaultBitbucketClient client = client(scripted, configuration(TestHosts.DATA_CENTER))) {
            client.execute(HttpCall.get("api/latest/projects"));
            client.execute(HttpCall.get("api/latest/repos"));

            assertSoftly(softly -> {
                softly.assertThat(client.lastRateLimit()).isEmpty();
                softly.assertThat(client.lastRateLimits()).isEmpty();
            });
        }
    }

    @Test
    void build_shouldCloseTheTransport_whenTheBaseIsPlainHttpToARemoteHost() {
        final ScriptedTransport scripted = ScriptedTransport.replying();
        final BitbucketClientConfiguration configuration =
                configuration(URI.create("http://bitbucket.plain.example.test"));

        final Throwable thrown = catchThrowable(() -> client(scripted, configuration));

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(IllegalStateException.class);
            softly.assertThat(scripted.isClosed()).isTrue();
        });
    }

    @Test
    void build_shouldLogTheFlavor_whenDebugLoggingIsOn() {
        final ScriptedTransport scripted = ScriptedTransport.replying();
        final BitbucketClientConfiguration configuration = configuration(TestHosts.DATA_CENTER);

        final List<String> logs;
        try (LogCaptor captor = LogCaptor.forClass(ClientBuilds.class)) {
            captor.setLogLevelToDebug();
            client(scripted, configuration).close();
            logs = captor.getDebugLogs().stream()
                    .filter(line -> line.contains("bitbucket.example.test"))
                    .toList();
        }

        assertThat(logs).singleElement().asString().contains("Bitbucket").contains("flavor DATA_CENTER");
    }

    private DefaultBitbucketClient client(
            final ScriptedTransport scripted, final BitbucketClientConfiguration configuration) {
        return ClientStacks.assemble(
                        scripted.transport(),
                        AuthenticationProviders.bearer("token"),
                        AGENT,
                        configuration,
                        (transport, retry, detector) -> transport)
                .clock(clock)
                .build();
    }

    private static BitbucketClientConfiguration configuration(final URI baseUri) {
        return BitbucketClientConfiguration.builder()
                .settings(s -> s.baseUri(baseUri))
                .build();
    }

    private static HttpResponse ok(final String... headers) {
        return HttpResponses.response(200, null, headers);
    }
}
