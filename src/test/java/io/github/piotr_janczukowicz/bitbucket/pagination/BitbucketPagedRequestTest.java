package io.github.piotr_janczukowicz.bitbucket.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.piotr_janczukowicz.testsupport.UnitTest;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketPagedRequestTest {

    @Test
    void constructor_shouldRefuseThePageSize_whenItIsBelowOne() {
        final Throwable thrown = catchThrowable(() -> new BitbucketPagedRequest(0));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("pageSize");
    }

    @Test
    void byPage_shouldNameNoSize_whenNoneIsGiven() {
        final BitbucketPageRequest request = BitbucketPageRequest.byPage();

        assertThat(request.pageSize()).isNull();
    }

    @Test
    void byPage_shouldNameTheSize_whenOneIsGiven() {
        final BitbucketPageRequest request = BitbucketPageRequest.byPage(25);

        assertThat(request.pageSize()).isEqualTo(25);
    }

    @Test
    void none_shouldNameNoSize_whenCreated() {
        final BitbucketPageRequest request = BitbucketPageRequest.none();

        assertThat(request.pageSize()).isNull();
    }
}
