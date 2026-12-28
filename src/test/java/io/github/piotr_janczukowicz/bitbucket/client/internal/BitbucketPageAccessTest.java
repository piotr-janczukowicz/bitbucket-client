package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPage;
import io.github.piotr_janczukowicz.pagination.PageWalk;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketPageAccessTest {

    private final List<Integer> checked = new ArrayList<>();

    @Test
    void constructor_shouldRejectInstantiation_whenCalledViaReflection() throws Exception {
        final Constructor<BitbucketPageAccess> constructor = BitbucketPageAccess.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void list_shouldBuildAPageWithTheGivenParts_whenCalled() {
        final PageWalk<BitbucketPage<String>> walk = new PageWalk<>() {
            @Override
            public Optional<BitbucketPage<String>> loadNext(final BitbucketPage<String> current) {
                return Optional.empty();
            }

            @Override
            public void requireLatest(final BitbucketPage<String> page) {
                checked.add(page.pageCount());
            }
        };

        final BitbucketPage<String> page = BitbucketPageAccess.list(List.of("a", "b"), walk, 3, 7);

        assertSoftly(softly -> {
            softly.assertThat(page.items()).containsExactly("a", "b");
            softly.assertThat(page.pageCount()).isEqualTo(3);
            softly.assertThat(page.totalCount()).isEqualTo(7);
        });
    }

    @Test
    void initialize_shouldInitializeTheType_whenItIsAccessible() {
        final Throwable thrown = catchThrowable(() -> BitbucketPageAccess.initialize(BitbucketPage.class));

        assertThat(thrown).isNull();
    }

    @Test
    void initializePage_shouldInitializeThePageType_whenCalled() {
        final Throwable thrown = catchThrowable(BitbucketPageAccess::initializePage);

        assertThat(thrown).isNull();
    }

    @Test
    void initialize_shouldThrowIllegalState_whenTheTypeIsNotAccessible() throws Exception {
        final Class<?> inaccessible = Class.forName("jdk.internal.misc.Unsafe");

        final Throwable thrown = catchThrowable(() -> BitbucketPageAccess.initialize(inaccessible));

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("jdk.internal.misc.Unsafe");
    }
}
