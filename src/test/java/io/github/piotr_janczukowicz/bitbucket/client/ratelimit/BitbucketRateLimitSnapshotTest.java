package io.github.piotr_janczukowicz.bitbucket.client.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.time.Instant;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketRateLimitSnapshotTest {

    private static final Instant NOW = Instant.parse("2024-01-05T11:00:00Z");

    @Test
    void constructor_shouldRefuseTheValue_whenItIsInvalid() {
        final Throwable blankResource = catchThrowable(() -> new BitbucketRateLimitSnapshot(" ", 1, false, NOW));
        final Throwable negativeLimit = catchThrowable(
                () -> new BitbucketRateLimitSnapshot(BitbucketRateLimitSnapshot.UNKNOWN_RESOURCE, -1, false, NOW));
        final Throwable noObservedAt = catchThrowable(
                () -> new BitbucketRateLimitSnapshot(BitbucketRateLimitSnapshot.UNKNOWN_RESOURCE, 1, false, null));

        assertSoftly(softly -> {
            softly.assertThat(blankResource).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(negativeLimit).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(noObservedAt).isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void constructor_shouldKeepTheValues_whenTheyAreValid() {
        final BitbucketRateLimitSnapshot snapshot =
                new BitbucketRateLimitSnapshot(BitbucketRateLimitSnapshot.UNKNOWN_RESOURCE, 0, true, NOW);

        assertSoftly(softly -> {
            softly.assertThat(snapshot.resource()).isEqualTo("unknown");
            softly.assertThat(snapshot.limit()).isZero();
            softly.assertThat(snapshot.nearLimit()).isTrue();
            softly.assertThat(snapshot.observedAt()).isEqualTo(NOW);
        });
    }

    @Test
    void unknownResource_shouldBeUnknown_whenRead() {
        assertThat(BitbucketRateLimitSnapshot.UNKNOWN_RESOURCE).isEqualTo("unknown");
    }
}
