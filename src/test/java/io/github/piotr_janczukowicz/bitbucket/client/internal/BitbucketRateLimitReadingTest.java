package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitSnapshot;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class BitbucketRateLimitReadingTest {

    private static final Instant OBSERVED = Instant.parse("2024-01-05T11:00:00Z");

    @Test
    void read_shouldReadTheCloudHeaders_whenAllArePresent() {
        final HttpHeaders headers = HttpHeaders.of(
                "X-RateLimit-Limit", "1000",
                "X-RateLimit-Resource", "repository",
                "X-RateLimit-NearLimit", "true");

        final Optional<BitbucketRateLimitSnapshot> snapshot = BitbucketRateLimitReading.read(headers, OBSERVED);

        assertThat(snapshot).contains(new BitbucketRateLimitSnapshot("repository", 1000, true, OBSERVED));
    }

    @Test
    void read_shouldUseTheUnknownResource_whenTheResourceIsAbsent() {
        final HttpHeaders headers = HttpHeaders.of("X-RateLimit-Limit", "1000");

        final Optional<BitbucketRateLimitSnapshot> snapshot = BitbucketRateLimitReading.read(headers, OBSERVED);

        assertThat(snapshot)
                .hasValueSatisfying(
                        value -> assertThat(value.resource()).isEqualTo(BitbucketRateLimitSnapshot.UNKNOWN_RESOURCE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "false", "yes"})
    void read_shouldReadNearLimitAsFalse_whenItIsNotTrue(final String nearLimit) {
        final HttpHeaders headers = HttpHeaders.of("X-RateLimit-Limit", "1000", "X-RateLimit-NearLimit", nearLimit);

        final Optional<BitbucketRateLimitSnapshot> snapshot = BitbucketRateLimitReading.read(headers, OBSERVED);

        assertThat(snapshot)
                .hasValueSatisfying(value -> assertThat(value.nearLimit()).isFalse());
    }

    @Test
    void read_shouldReadNearLimitAsFalse_whenItIsAbsent() {
        final HttpHeaders headers = HttpHeaders.of("X-RateLimit-Limit", "1000");

        final Optional<BitbucketRateLimitSnapshot> snapshot = BitbucketRateLimitReading.read(headers, OBSERVED);

        assertThat(snapshot)
                .hasValueSatisfying(value -> assertThat(value.nearLimit()).isFalse());
    }

    @Test
    void read_shouldReadNearLimit_whenItIsTrueInAnotherCase() {
        final HttpHeaders headers = HttpHeaders.of("X-RateLimit-Limit", "1000", "X-RateLimit-NearLimit", " TRUE ");

        final Optional<BitbucketRateLimitSnapshot> snapshot = BitbucketRateLimitReading.read(headers, OBSERVED);

        assertThat(snapshot)
                .hasValueSatisfying(value -> assertThat(value.nearLimit()).isTrue());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "x", "-1"})
    void read_shouldBeEmpty_whenTheLimitIsNotAWholeNumber(final String limit) {
        final HttpHeaders headers = HttpHeaders.of("X-RateLimit-Limit", limit);

        final Optional<BitbucketRateLimitSnapshot> snapshot = BitbucketRateLimitReading.read(headers, OBSERVED);

        assertThat(snapshot).isEmpty();
    }

    @Test
    void read_shouldBeEmpty_whenTheLimitIsAbsent() {
        final Optional<BitbucketRateLimitSnapshot> snapshot =
                BitbucketRateLimitReading.read(HttpHeaders.of("X-RateLimit-Resource", "repository"), OBSERVED);

        assertThat(snapshot).isEmpty();
    }

    @Test
    void read_shouldRefuse_whenAnArgumentIsNull() {
        final Throwable noHeaders = catchThrowable(() -> BitbucketRateLimitReading.read(null, OBSERVED));
        final Throwable noInstant = catchThrowable(() -> BitbucketRateLimitReading.read(HttpHeaders.empty(), null));

        assertSoftly(softly -> {
            softly.assertThat(noHeaders).isInstanceOf(NullPointerException.class);
            softly.assertThat(noInstant).isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void resetAt_shouldBeTheTimeOfObservation_whenASnapshotIsRead() {
        final BitbucketRateLimitSnapshot snapshot = new BitbucketRateLimitSnapshot("repository", 1000, false, OBSERVED);

        final Instant resetAt = BitbucketRateLimitReading.INSTANCE.resetAt(snapshot);

        assertThat(resetAt).isEqualTo(OBSERVED);
    }

    @Test
    void remaining_shouldBeMinusOne_whenASnapshotIsRead() {
        final BitbucketRateLimitSnapshot snapshot = new BitbucketRateLimitSnapshot("repository", 1000, false, OBSERVED);

        final int remaining = BitbucketRateLimitReading.INSTANCE.remaining(snapshot);

        assertThat(remaining).isEqualTo(-1);
    }

    @Test
    void nameAndLimit_shouldBeTheResourceAndTheLimit_whenASnapshotIsRead() {
        final BitbucketRateLimitSnapshot snapshot = new BitbucketRateLimitSnapshot("repository", 1000, false, OBSERVED);

        assertSoftly(softly -> {
            softly.assertThat(BitbucketRateLimitReading.INSTANCE.name(snapshot)).isEqualTo("repository");
            softly.assertThat(BitbucketRateLimitReading.INSTANCE.limit(snapshot))
                    .isEqualTo(1000);
        });
    }

    @Test
    void isSameQuota_shouldCompareLimitAndNearLimit_whenTheTimesDiffer() {
        final BitbucketRateLimitSnapshot first = new BitbucketRateLimitSnapshot("repository", 1000, false, OBSERVED);
        final BitbucketRateLimitSnapshot later =
                new BitbucketRateLimitSnapshot("repository", 1000, false, OBSERVED.plusSeconds(60));
        final BitbucketRateLimitSnapshot nearer =
                new BitbucketRateLimitSnapshot("repository", 1000, true, OBSERVED.plusSeconds(60));
        final BitbucketRateLimitSnapshot larger =
                new BitbucketRateLimitSnapshot("repository", 2000, false, OBSERVED.plusSeconds(60));

        assertSoftly(softly -> {
            softly.assertThat(BitbucketRateLimitReading.INSTANCE.isSameQuota(first, later))
                    .isTrue();
            softly.assertThat(BitbucketRateLimitReading.INSTANCE.isSameQuota(first, nearer))
                    .isFalse();
            softly.assertThat(BitbucketRateLimitReading.INSTANCE.isSameQuota(first, larger))
                    .isFalse();
        });
    }
}
