package io.github.piotr_janczukowicz.bitbucket.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.piotr_janczukowicz.testsupport.UnitTest;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketPageRequestKindTest {

    @Test
    void none_shouldBeKindNone_whenCreated() {
        final BitbucketPageRequestKind kind = BitbucketPageRequestKind.of(BitbucketPageRequest.none());

        assertThat(kind).isEqualTo(BitbucketPageRequestKind.NONE);
    }

    @Test
    void of_shouldBePage_whenTheRequestIsPaged() {
        final BitbucketPageRequestKind kind = BitbucketPageRequestKind.of(BitbucketPageRequest.byPage(10));

        assertThat(kind).isEqualTo(BitbucketPageRequestKind.PAGE);
    }

    @Test
    void of_shouldThrow_whenTheRequestIsNull() {
        final Throwable thrown = catchThrowable(() -> BitbucketPageRequestKind.of(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("request");
    }
}
