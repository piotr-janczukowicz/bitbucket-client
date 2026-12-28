package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketValidationError;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketValidationException;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.http.testsupport.AbstractErrorMappingIntegrationTest;
import io.github.piotr_janczukowicz.http.testsupport.WireVendor;
import java.util.List;
import org.junit.jupiter.api.Test;

class BitbucketDataCenterErrorMappingIntegrationTest extends AbstractErrorMappingIntegrationTest<BitbucketClient> {

    private static final String PROJECTS = "/api/latest/projects";

    @Override
    protected WireVendor<BitbucketClient> vendor() {
        return BitbucketWireVendor.DATA_CENTER;
    }

    @Test
    void send_shouldThrowValidationWithTheContexts_whenServerAnswers400WithAContext() {
        stub(
                POST,
                PROJECTS,
                json(
                        400,
                        "{\"errors\":[{\"context\":\"key\",\"message\":\"is required\"},"
                                + "{\"message\":\"general\"}]}"));

        final BitbucketCaller caller = BitbucketCaller.of(client());
        final HttpCall call = HttpCall.post(PROJECTS);

        final Throwable thrown = catchThrowable(() -> caller.send(call));

        assertThat(thrown)
                .isInstanceOfSatisfying(
                        BitbucketValidationException.class,
                        validation -> assertSoftly(softly -> {
                            softly.assertThat(validation.errors())
                                    .containsExactly(new BitbucketValidationError("key", List.of("is required")));
                            softly.assertThat(validation).hasMessage("is required; general");
                        }));
    }

    @Test
    void send_shouldThrowTheBaseExceptionWithTheJoinedMessages_whenServerAnswers400WithoutAContext() {
        stub(PUT, PROJECTS, json(400, "{\"errors\":[{\"message\":\"a\"},{\"message\":\"b\"}]}"));

        final BitbucketCaller caller = BitbucketCaller.of(client());
        final HttpCall call = HttpCall.put(PROJECTS);

        final Throwable thrown = catchThrowable(() -> caller.send(call));

        assertThat(thrown).isExactlyInstanceOf(BitbucketApiException.class).hasMessage("a; b");
    }
}
