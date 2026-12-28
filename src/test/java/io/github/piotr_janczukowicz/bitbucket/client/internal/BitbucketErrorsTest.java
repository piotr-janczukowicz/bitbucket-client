package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketRateLimitException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketValidationError;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketValidationException;
import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitSnapshot;
import io.github.piotr_janczukowicz.http.HttpHeaderNames;
import io.github.piotr_janczukowicz.http.HttpMethod;
import io.github.piotr_janczukowicz.http.HttpResponse;
import io.github.piotr_janczukowicz.test.http.HttpResponses;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class BitbucketErrorsTest {

    private static final URI URI_OF_CALL = URI.create("https://api.bitbucket.org/2.0/repositories/a/b");
    private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @ParameterizedTest
    @CsvSource({
        "CLOUD,401,BitbucketUnauthorizedException",
        "CLOUD,403,BitbucketForbiddenException",
        "CLOUD,404,BitbucketNotFoundException",
        "CLOUD,429,BitbucketRateLimitException",
        "CLOUD,422,BitbucketValidationException",
        "CLOUD,409,BitbucketApiException",
        "CLOUD,500,BitbucketApiException",
        "DATA_CENTER,401,BitbucketUnauthorizedException",
        "DATA_CENTER,403,BitbucketForbiddenException",
        "DATA_CENTER,404,BitbucketNotFoundException",
        "DATA_CENTER,429,BitbucketRateLimitException",
        "DATA_CENTER,422,BitbucketValidationException",
        "DATA_CENTER,409,BitbucketApiException",
        "DATA_CENTER,500,BitbucketApiException"
    })
    void toException_shouldReturnTheTypeOfTheStatus_whenTheResponseFails(
            final BitbucketFlavor flavor, final int status, final String type) {
        final HttpResponse response = HttpResponses.response(status, body(flavor, "failed"));

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertSoftly(softly -> {
            softly.assertThat(exception.getClass().getSimpleName()).isEqualTo(type);
            softly.assertThat(exception.statusCode()).isEqualTo(status);
            softly.assertThat(exception).hasMessage("failed");
        });
    }

    @Test
    void toException_shouldJoinMessageAndDetail_whenACloudBodyHasBoth() {
        final HttpResponse response = HttpResponses.response(
                404,
                "{\"type\":\"error\",\"error\":{\"message\":\"Repository not found\","
                        + "\"detail\":\"There is no repository named r\"}}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertThat(exception).hasMessage("Repository not found: There is no repository named r");
    }

    @Test
    void toException_shouldReturnValidationWithTheFields_whenACloud400NamesFields() {
        final HttpResponse response = HttpResponses.response(
                400,
                "{\"type\":\"error\",\"error\":{\"message\":\"Bad request\","
                        + "\"fields\":{\"name\":[\"is required\"],\"scm\":\"is unknown\"}}}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.POST, response, URI_OF_CALL, CLOCK);

        assertThat(exception)
                .isInstanceOfSatisfying(
                        BitbucketValidationException.class,
                        validation -> assertSoftly(softly -> {
                            softly.assertThat(validation.errors())
                                    .containsExactly(
                                            new BitbucketValidationError("name", List.of("is required")),
                                            new BitbucketValidationError("scm", List.of("is unknown")));
                            softly.assertThat(validation).hasMessage("Bad request");
                        }));
    }

    @Test
    void toException_shouldReturnTheGenericException_whenACloud400NamesNoFields() {
        final HttpResponse response =
                HttpResponses.response(400, "{\"type\":\"error\",\"error\":{\"message\":\"Bad request\"}}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.POST, response, URI_OF_CALL, CLOCK);

        assertThat(exception.getClass()).isEqualTo(BitbucketApiException.class);
    }

    @Test
    void toException_shouldJoinTheMessages_whenADataCenterBodyHasSeveralErrors() {
        final HttpResponse response =
                HttpResponses.response(409, "{\"errors\":[{\"message\":\"a\"},{\"message\":\"b\"}]}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.PUT, response, URI_OF_CALL, CLOCK);

        assertSoftly(softly -> {
            softly.assertThat(exception.getClass()).isEqualTo(BitbucketApiException.class);
            softly.assertThat(exception).hasMessage("a; b");
        });
    }

    @Test
    void toException_shouldReturnValidationWithTheContexts_whenADataCenter400NamesOne() {
        final HttpResponse response = HttpResponses.response(
                400,
                "{\"errors\":[{\"context\":\"name\",\"message\":\"is required\"},"
                        + "{\"context\":\"name\",\"message\":\"is short\"},{\"message\":\"general\"}]}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.POST, response, URI_OF_CALL, CLOCK);

        assertThat(exception)
                .isInstanceOfSatisfying(
                        BitbucketValidationException.class,
                        validation -> assertSoftly(softly -> {
                            softly.assertThat(validation.errors())
                                    .containsExactly(
                                            new BitbucketValidationError("name", List.of("is required", "is short")));
                            softly.assertThat(validation).hasMessage("is required; is short; general");
                        }));
    }

    @Test
    void toException_shouldKeepTheStatusAndTheFallback_whenTheBodyIsNotJson() {
        final HttpResponse response = HttpResponses.response(502, "<html>Bad gateway</html>");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertSoftly(softly -> {
            softly.assertThat(exception).hasMessage("Bitbucket API request failed with HTTP 502");
            softly.assertThat(exception.body()).contains("<html>Bad gateway</html>");
        });
    }

    @Test
    void toException_shouldUseTheDetailAsTheMessage_whenACloudBodyHasOnlyADetail() {
        final HttpResponse response =
                HttpResponses.response(403, "{\"type\":\"error\",\"error\":{\"detail\":\"No access\"}}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertThat(exception).hasMessage("No access");
    }

    @Test
    void toException_shouldDescribeTheFieldErrors_whenACloudBodyHasFieldsButNoMessage() {
        final HttpResponse response = HttpResponses.response(
                400, "{\"type\":\"error\",\"error\":{\"fields\":{\"name\":[\"is required\",\"is short\"]}}}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.POST, response, URI_OF_CALL, CLOCK);

        assertSoftly(softly -> {
            softly.assertThat(exception).isInstanceOf(BitbucketValidationException.class);
            softly.assertThat(exception).hasMessage("name is required, is short");
        });
    }

    @Test
    void toException_shouldUseTheFallback_whenTheCloudMessageAndDetailAreBlank() {
        final HttpResponse response =
                HttpResponses.response(500, "{\"type\":\"error\",\"error\":{\"message\":\" \",\"detail\":\" \"}}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertThat(exception).hasMessage("Bitbucket API request failed with HTTP 500");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"other\":1}", "[1,2]", "\"text\""})
    void toException_shouldUseTheFallbackAndKeepTheBody_whenTheJsonIsNotABitbucketError(final String body) {
        final HttpResponse response = HttpResponses.response(503, body);

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertSoftly(softly -> {
            softly.assertThat(exception.getClass()).isEqualTo(BitbucketApiException.class);
            softly.assertThat(exception).hasMessage("Bitbucket API request failed with HTTP 503");
            softly.assertThat(exception.body()).contains(body);
        });
    }

    @Test
    void toException_shouldReturnTheGenericException_whenADataCenter400NamesNoContext() {
        final HttpResponse response = HttpResponses.response(400, "{\"errors\":[{\"message\":\"bad\"}]}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.POST, response, URI_OF_CALL, CLOCK);

        assertSoftly(softly -> {
            softly.assertThat(exception.getClass()).isEqualTo(BitbucketApiException.class);
            softly.assertThat(exception).hasMessage("bad");
        });
    }

    @Test
    void toException_shouldScrubControlCharacters_whenTheMessageCarriesThem() {
        final HttpResponse response =
                HttpResponses.response(500, "{\"error\":{\"message\":\"bad\\nline\\u001b[31m\\r\\tred\"}}");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertThat(exception).hasMessage("bad line [31m  red");
    }

    @Test
    void toException_shouldReadTheQuotaAndTheWait_whenACloud429HasThem() {
        final HttpResponse response = HttpResponses.response(
                429,
                body(BitbucketFlavor.CLOUD, "slow down"),
                HttpHeaderNames.RETRY_AFTER,
                "30",
                "X-RateLimit-Limit",
                "1000",
                "X-RateLimit-Resource",
                "repository");

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertThat(exception)
                .isInstanceOfSatisfying(
                        BitbucketRateLimitException.class,
                        limited -> assertSoftly(softly -> {
                            softly.assertThat(limited.rateLimit())
                                    .contains(new BitbucketRateLimitSnapshot("repository", 1000, false, NOW));
                            softly.assertThat(limited.retryAt()).contains(NOW.plusSeconds(30));
                            softly.assertThat(limited.isBlockedLocally()).isFalse();
                        }));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5"})
    void toException_shouldNameNoWait_whenA429HasNoPositiveRetryAfter(final String retryAfter) {
        final HttpResponse response = HttpResponses.response(
                429, body(BitbucketFlavor.CLOUD, "slow"), HttpHeaderNames.RETRY_AFTER, retryAfter);

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertThat(exception)
                .isInstanceOfSatisfying(
                        BitbucketRateLimitException.class,
                        limited -> assertThat(limited.retryAt()).isEmpty());
    }

    @Test
    void toException_shouldNameNoWait_whenA429HasNoRetryAfter() {
        final HttpResponse response = HttpResponses.response(429, body(BitbucketFlavor.DATA_CENTER, "slow"));

        final BitbucketApiException exception =
                BitbucketErrors.toException(HttpMethod.GET, response, URI_OF_CALL, CLOCK);

        assertThat(exception)
                .isInstanceOfSatisfying(
                        BitbucketRateLimitException.class,
                        limited -> assertSoftly(softly -> {
                            softly.assertThat(limited.retryAt()).isEmpty();
                            softly.assertThat(limited.rateLimit()).isEmpty();
                        }));
    }

    @Test
    void redirectFailure_shouldReturnABitbucketApiException_whenARedirectFails() {
        final HttpResponse response = HttpResponses.response(302, null);

        final RuntimeException exception =
                new BitbucketErrors(CLOCK).redirectFailure(response, "refused", "raw", HttpMethod.GET, URI_OF_CALL);

        assertThat(exception).isInstanceOf(BitbucketApiException.class).hasMessage("refused");
    }

    @Test
    void constructor_shouldRefuseNull_whenTheClockIsNull() {
        final Throwable thrown = catchThrowable(() -> new BitbucketErrors(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("clock");
    }

    private static String body(final BitbucketFlavor flavor, final String message) {
        return flavor == BitbucketFlavor.CLOUD
                ? "{\"type\":\"error\",\"error\":{\"message\":\"" + message + "\"}}"
                : "{\"errors\":[{\"message\":\"" + message + "\"}]}";
    }
}
