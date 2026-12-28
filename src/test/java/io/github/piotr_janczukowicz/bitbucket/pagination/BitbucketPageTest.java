package io.github.piotr_janczukowicz.bitbucket.pagination;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.pagination.PageWalk;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketPageTest {

    private final List<Integer> checked = new ArrayList<>();

    @Test
    void next_shouldBeEmpty_whenTheWalkEnds() throws IOException {
        final BitbucketPage<String> page = new BitbucketPage<>(List.of("a"), endingWalk(), 1, null);

        final Optional<BitbucketPage<String>> next = page.next();

        assertSoftly(softly -> {
            softly.assertThat(next).isEmpty();
            softly.assertThat(checked).containsExactly(1);
        });
    }

    @Test
    void totalCount_shouldBeTheGivenTotal_whenBuilt() {
        final BitbucketPage<String> page = new BitbucketPage<>(List.of("a", "b"), endingWalk(), 2, 9);

        assertSoftly(softly -> {
            softly.assertThat(page.totalCount()).isEqualTo(9);
            softly.assertThat(page.pageCount()).isEqualTo(2);
            softly.assertThat(page.items()).containsExactly("a", "b");
        });
    }

    private PageWalk<BitbucketPage<String>> endingWalk() {
        return new PageWalk<>() {
            @Override
            public Optional<BitbucketPage<String>> loadNext(final BitbucketPage<String> current) {
                return Optional.empty();
            }

            @Override
            public void requireLatest(final BitbucketPage<String> page) {
                checked.add(page.pageCount());
            }
        };
    }
}
