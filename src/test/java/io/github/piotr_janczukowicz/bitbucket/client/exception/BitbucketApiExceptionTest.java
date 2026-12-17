package io.github.piotr_janczukowicz.bitbucket.client.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitSnapshot;
import io.github.piotr_janczukowicz.http.HttpHeaderNames;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpMethod;
import io.github.piotr_janczukowicz.http.transport.RateLimitGateHeaders;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketApiExceptionTest {

    private static final URI URI_OF_CALL = URI.create("https://api.bitbucket.org/2.0/repositories/a/b");

    @Test
    void constructor_shouldKeepTheFailureOfTheResponse_whenCreated() {
        final HttpHeaders headers = HttpHeaders.of("X-Test", "1");

        final BitbucketApiException exception =
                new BitbucketApiException(500, "boom", "raw", headers, HttpMethod.POST, URI_OF_CALL);

        assertSoftly(softly -> {
            softly.assertThat(exception).hasMessage("boom");
            softly.assertThat(exception.statusCode()).isEqualTo(500);
            softly.assertThat(exception.body()).contains("raw");
            softly.assertThat(exception.headers().get("X-Test")).contains("1");
            softly.assertThat(exception.method()).contains(HttpMethod.POST);
            softly.assertThat(exception.uri()).contains(URI_OF_CALL);
        });
    }

    @Test
    void constructor_shouldTruncateTheMessage_whenItIsLong() {
        final String message = "x".repeat(5000);

        final BitbucketApiException exception =
                new BitbucketApiException(500, message, null, HttpHeaders.empty(), null, null);

        assertThat(exception.getMessage().length()).isLessThan(message.length());
    }

    @Test
    void errors_shouldBeACopy_whenTheSourceListChangesLater() {
        final List<BitbucketValidationError> source = new ArrayList<>();
        source.add(new BitbucketValidationError("a", List.of("x")));
        final BitbucketValidationException exception =
                new BitbucketValidationException(400, "m", null, source, HttpHeaders.empty(), null, null);

        source.add(new BitbucketValidationError("b", List.of("y")));
        final Throwable thrown =
                catchThrowable(() -> exception.errors().add(new BitbucketValidationError("c", List.of())));

        assertSoftly(softly -> {
            softly.assertThat(exception.errors()).hasSize(1);
            softly.assertThat(thrown).isInstanceOf(UnsupportedOperationException.class);
        });
    }

    @Test
    void validationError_shouldCopyTheMessages_whenTheSourceListChangesLater() {
        final List<String> messages = new ArrayList<>();
        messages.add("x");

        final BitbucketValidationError error = new BitbucketValidationError("field", messages);
        messages.add("y");

        assertThat(error.messages()).containsExactly("x");
    }

    @Test
    void validationError_shouldRefuse_whenFieldIsNull() {
        final Throwable thrown = catchThrowable(() -> new BitbucketValidationError(null, List.of()));

        assertThat(thrown).isInstanceOf(NullPointerException.class);
    }

    @Test
    void constructor_shouldRefuseNull_whenTheRateLimitResponseIsNull() {
        final Throwable thrown = catchThrowable(() -> new BitbucketRateLimitException("d", null, null, null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("response");
    }

    @Test
    void isBlockedLocally_shouldBeTrue_whenTheResponseCarriesTheGateHeader() {
        final HttpHeaders headers =
                HttpHeaders.of(HttpHeaderNames.X_CLIENT_RATE_LIMIT_GATE, RateLimitGateHeaders.BLOCKED);
        final BitbucketRateLimitException.ResponseDetails details =
                new BitbucketRateLimitException.ResponseDetails(429, null, headers, HttpMethod.GET, URI_OF_CALL);

        final BitbucketRateLimitException exception = new BitbucketRateLimitException("d", details, null, null);

        assertThat(exception.isBlockedLocally()).isTrue();
    }

    @Test
    void isBlockedLocally_shouldBeFalse_whenTheResponseCameFromBitbucket() {
        final BitbucketRateLimitException.ResponseDetails details = new BitbucketRateLimitException.ResponseDetails(
                429, null, HttpHeaders.empty(), HttpMethod.GET, URI_OF_CALL);

        final BitbucketRateLimitException exception = new BitbucketRateLimitException("d", details, null, null);

        assertSoftly(softly -> {
            softly.assertThat(exception.isBlockedLocally()).isFalse();
            softly.assertThat(exception.rateLimit()).isEmpty();
            softly.assertThat(exception.retryAt()).isEmpty();
        });
    }

    @Test
    void serialization_shouldKeepTheStatusAndTheErrors_whenAValidationExceptionIsRoundTripped() throws Exception {
        final BitbucketValidationException original = new BitbucketValidationException(
                400,
                "name is required",
                "raw",
                List.of(new BitbucketValidationError("name", List.of("is required"))),
                HttpHeaders.of("X-Test", "1"),
                HttpMethod.POST,
                URI_OF_CALL);

        final BitbucketValidationException copy = roundTrip(original);

        assertSoftly(softly -> {
            softly.assertThat(copy.statusCode()).isEqualTo(400);
            softly.assertThat(copy).hasMessage("name is required");
            softly.assertThat(copy.body()).contains("raw");
            softly.assertThat(copy.errors())
                    .containsExactly(new BitbucketValidationError("name", List.of("is required")));
        });
    }

    @Test
    void serialization_shouldKeepTheQuotaAndTheWait_whenARateLimitExceptionIsRoundTripped() throws Exception {
        final Instant observedAt = Instant.parse("2026-11-14T10:00:00Z");
        final BitbucketRateLimitSnapshot snapshot =
                new BitbucketRateLimitSnapshot("api-repositories", 1000, true, observedAt);
        final BitbucketRateLimitException.ResponseDetails details = new BitbucketRateLimitException.ResponseDetails(
                429, "raw", HttpHeaders.empty(), HttpMethod.GET, URI_OF_CALL);
        final BitbucketRateLimitException original =
                new BitbucketRateLimitException("slow down", details, snapshot, observedAt.plusSeconds(30));

        final BitbucketRateLimitException copy = roundTrip(original);

        assertSoftly(softly -> {
            softly.assertThat(copy.statusCode()).isEqualTo(429);
            softly.assertThat(copy).hasMessage("slow down");
            softly.assertThat(copy.rateLimit()).contains(snapshot);
            softly.assertThat(copy.retryAt()).contains(observedAt.plusSeconds(30));
            softly.assertThat(copy.isBlockedLocally()).isFalse();
        });
    }

    @SuppressWarnings("unchecked")
    private static <T extends BitbucketApiException> T roundTrip(final T original)
            throws IOException, ClassNotFoundException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(original);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (T) in.readObject();
        }
    }
}
