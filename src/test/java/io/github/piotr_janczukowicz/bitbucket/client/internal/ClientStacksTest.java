package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClientConfiguration;
import io.github.piotr_janczukowicz.http.HttpBody;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpMethod;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProviders;
import io.github.piotr_janczukowicz.http.client.internal.ClientStack;
import io.github.piotr_janczukowicz.test.TestHosts;
import io.github.piotr_janczukowicz.test.http.HttpResponses;
import io.github.piotr_janczukowicz.test.http.ScriptedTransport;
import io.github.piotr_janczukowicz.test.http.TestRetryingTransports;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.net.URI;
import java.time.Clock;
import java.util.Map;
import org.junit.jupiter.api.Test;

@UnitTest
class ClientStacksTest {

    private static final String CONTENT_TYPE = "Content-Type";

    @Test
    void assemble_shouldAddTheDataCenterHeaders_whenTheFlavorIsDataCenter() throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(HttpResponses.response(200, null));

        try (DefaultBitbucketClient client =
                client(scripted, TestHosts.DATA_CENTER, (transport, retry, detector) -> transport)) {
            client.execute(HttpCall.post("api/latest/x"));
        }

        assertThat(scripted.request(0).headers().get(CONTENT_TYPE)).contains("application/json");
    }

    @Test
    void assemble_shouldApplyTheRulesToEveryAttempt_whenADataCenterWriteIsRetried() throws IOException {
        final ScriptedTransport scripted =
                ScriptedTransport.replying(HttpResponses.response(503, null), HttpResponses.response(200, null));
        final HttpCall readOnlyPost = new HttpCall(
                HttpMethod.POST,
                new HttpCall.Path("api/latest/x"),
                Map.of(),
                HttpHeaders.empty(),
                HttpBody.absent(),
                true);

        try (DefaultBitbucketClient client = client(
                scripted,
                TestHosts.DATA_CENTER,
                (delegate, retry, detector) ->
                        TestRetryingTransports.create(delegate, retry, detector, duration -> {}, Clock.systemUTC()))) {
            client.execute(readOnlyPost);
        }

        assertSoftly(softly -> {
            softly.assertThat(scripted.calls()).isEqualTo(2);
            softly.assertThat(scripted.request(0).headers().get(CONTENT_TYPE)).contains("application/json");
            softly.assertThat(scripted.request(1).headers().get(CONTENT_TYPE)).contains("application/json");
        });
    }

    @Test
    void assemble_shouldSendTheRequestAsBuilt_whenTheFlavorIsCloud() throws IOException {
        final ScriptedTransport scripted = ScriptedTransport.replying(HttpResponses.response(200, null));

        try (DefaultBitbucketClient client =
                client(scripted, TestHosts.CLOUD, (transport, retry, detector) -> transport)) {
            client.execute(HttpCall.post("repositories/w/r/pullrequests/1/merge"));
        }

        assertThat(scripted.request(0).headers().get(CONTENT_TYPE)).isEmpty();
    }

    @Test
    void constructor_shouldRejectInstantiation_whenCalledViaReflection() throws Exception {
        final Constructor<ClientStacks> constructor = ClientStacks.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    private static DefaultBitbucketClient client(
            final ScriptedTransport scripted, final URI baseUri, final ClientStack.RetryLayer retrying) {
        return ClientStacks.assemble(
                        scripted.transport(),
                        AuthenticationProviders.bearer("token"),
                        "bitbucket-test/1.0",
                        BitbucketClientConfiguration.builder()
                                .settings(s -> s.baseUri(baseUri))
                                .build(),
                        retrying)
                .build();
    }
}
