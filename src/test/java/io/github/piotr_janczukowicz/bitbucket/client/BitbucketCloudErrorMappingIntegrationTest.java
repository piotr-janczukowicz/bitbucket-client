package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketNotFoundException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketValidationError;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketValidationException;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.http.testsupport.AbstractErrorMappingIntegrationTest;
import io.github.piotr_janczukowicz.http.testsupport.WireVendor;
import java.util.List;
import org.junit.jupiter.api.Test;

class BitbucketCloudErrorMappingIntegrationTest extends AbstractErrorMappingIntegrationTest<BitbucketClient> {

    private static final String REPOSITORY = "/repositories/w/r";

    @Override
    protected WireVendor<BitbucketClient> vendor() {
        return BitbucketWireVendor.CLOUD;
    }

    @Test
    void send_shouldThrowValidationWithTheFields_whenServerAnswers400WithFields() {
        stub(
                POST,
                REPOSITORY,
                json(
                        400,
                        "{\"type\":\"error\",\"error\":{\"message\":\"Bad request\","
                                + "\"fields\":{\"name\":[\"is required\"]}}}"));

        final BitbucketCaller caller = BitbucketCaller.of(client());
        final HttpCall call = HttpCall.post(REPOSITORY);

        final Throwable thrown = catchThrowable(() -> caller.send(call));

        assertThat(thrown)
                .isInstanceOfSatisfying(
                        BitbucketValidationException.class,
                        validation -> assertSoftly(softly -> {
                            softly.assertThat(validation.errors())
                                    .containsExactly(new BitbucketValidationError("name", List.of("is required")));
                            softly.assertThat(validation).hasMessage("Bad request");
                        }));
    }

    @Test
    void send_shouldJoinTheMessageAndTheDetail_whenServerAnswersWithBoth() {
        stub(
                GET,
                REPOSITORY,
                json(
                        404,
                        "{\"type\":\"error\",\"error\":{\"message\":\"Repository not found\","
                                + "\"detail\":\"There is no repository named r\"}}"));

        final BitbucketCaller caller = BitbucketCaller.of(client());
        final HttpCall call = HttpCall.get(REPOSITORY);

        final Throwable thrown = catchThrowable(() -> caller.send(call));

        assertThat(thrown)
                .isExactlyInstanceOf(BitbucketNotFoundException.class)
                .hasMessage("Repository not found: There is no repository named r");
    }
}
