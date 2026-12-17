package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClientConfiguration;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.http.HttpResponse;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProviders;
import io.github.piotr_janczukowicz.http.client.internal.RetryingTransports;
import io.github.piotr_janczukowicz.http.transport.RateLimitDetector;
import io.github.piotr_janczukowicz.test.TestHosts;
import io.github.piotr_janczukowicz.test.http.HttpResponses;
import io.github.piotr_janczukowicz.test.http.ScriptedTransport;
import io.github.piotr_janczukowicz.test.http.TestRetryingTransports;
import io.github.piotr_janczukowicz.testsupport.MutableClock;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

@UnitTest
class ClientStacksRateLimitTest {

    private static final Instant NOW = Instant.parse("2026-01-05T11:00:00Z");
    private static final String RETRY_AFTER = "Retry-After";
    private static final String PATH = "api/latest/projects";

    private final List<Duration> sleeps = new ArrayList<>();
    private final MutableClock clock = new MutableClock(NOW);

    @Test
    void assemble_shouldInstallTheDefaultDetector_whenTheStackIsBuilt() {
        final AtomicReference<RateLimitDetector> installed = new AtomicReference<>();
        final ScriptedTransport scripted = ScriptedTransport.replying(ok());

        final DefaultBitbucketClient client = ClientStacks.assemble(
                        scripted.transport(),
                        AuthenticationProviders.bearer("token"),
                        "bitbucket-test/1.0",
                        configuration(BitbucketFlavor.CLOUD),
                        (transport, retry, detector) -> {
                            installed.set(detector);
                            return transport;
                        })
                .build();
        try (client) {
            assertThat(installed.get()).isSameAs(RateLimitDetector.defaults());
        }
    }

    @ParameterizedTest
    @MethodSource("flavorsAndRetryAfters")
    void execute_shouldWaitTheMinimum_whenA429HasNoUsableRetryAfter(
            final BitbucketFlavor flavor, final String[] retryAfter) throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(throttled(retryAfter), ok());

        final HttpResponse response;
        try (DefaultBitbucketClient client = client(scripted, flavor)) {
            response = client.execute(HttpCall.get(PATH));
        }

        assertSoftly(softly -> {
            softly.assertThat(response.statusCode()).isEqualTo(200);
            softly.assertThat(sleeps).hasSize(1);
            softly.assertThat(sleeps.getFirst()).isBetween(Duration.ofSeconds(30), Duration.ofSeconds(90));
        });
    }

    @ParameterizedTest
    @EnumSource(BitbucketFlavor.class)
    void execute_shouldWaitLonger_whenASecond429NamesNoWait(final BitbucketFlavor flavor) throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(throttled(), throttled(), ok());

        final HttpResponse response;
        try (DefaultBitbucketClient client = client(scripted, flavor)) {
            response = client.execute(HttpCall.get(PATH));
        }

        assertSoftly(softly -> {
            softly.assertThat(response.statusCode()).isEqualTo(200);
            softly.assertThat(sleeps).hasSize(2);
            softly.assertThat(sleeps.getLast()).isGreaterThan(sleeps.getFirst());
        });
    }

    @Test
    void execute_shouldWaitForRetryAfter_whenA429NamesIt() throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(throttled(RETRY_AFTER, "5"), ok());

        final HttpResponse response;
        try (DefaultBitbucketClient client = client(scripted, BitbucketFlavor.CLOUD)) {
            response = client.execute(HttpCall.get(PATH));
        }

        assertSoftly(softly -> {
            softly.assertThat(response.statusCode()).isEqualTo(200);
            softly.assertThat(sleeps).hasSize(1);
            softly.assertThat(sleeps.getFirst()).isBetween(Duration.ofSeconds(5), Duration.ofSeconds(30));
        });
    }

    static Stream<Arguments> flavorsAndRetryAfters() {
        return Stream.of(BitbucketFlavor.values())
                .flatMap(flavor -> Stream.of(
                        Arguments.of(flavor, new String[0]), Arguments.of(flavor, new String[] {RETRY_AFTER, "0"})));
    }

    private DefaultBitbucketClient client(final ScriptedTransport scripted, final BitbucketFlavor flavor) {
        return ClientStacks.assemble(
                        scripted.transport(),
                        AuthenticationProviders.bearer("token"),
                        "bitbucket-test/1.0",
                        configuration(flavor),
                        (transport, retry, detector) -> RetryingTransports.create(
                                transport,
                                retry,
                                detector,
                                TestRetryingTransports.recordingAndAdvancing(sleeps, clock)::sleep,
                                clock))
                .build();
    }

    private static BitbucketClientConfiguration configuration(final BitbucketFlavor flavor) {
        final URI baseUri = flavor == BitbucketFlavor.CLOUD ? TestHosts.CLOUD : TestHosts.DATA_CENTER;
        return BitbucketClientConfiguration.builder()
                .settings(s -> s.baseUri(baseUri))
                .build();
    }

    private static HttpResponse ok() {
        return HttpResponses.response(200, null);
    }

    private static HttpResponse throttled(final String... headers) {
        return HttpResponses.response(429, null, headers);
    }
}
