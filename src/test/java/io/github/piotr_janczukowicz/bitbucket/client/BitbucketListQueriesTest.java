package io.github.piotr_janczukowicz.bitbucket.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequest;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequestKind;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

@UnitTest
class BitbucketListQueriesTest {

    @ParameterizedTest
    @CsvSource({"CLOUD, pagelen", "DATA_CENTER, limit"})
    void pageSizeParameter_shouldBeTheFlavorName_whenAsked(final BitbucketListQueries queries, final String name) {
        assertThat(queries.pageSizeParameter()).isEqualTo(name);
    }

    @Test
    void addQuery_shouldAddNothing_whenTheRequestIsPaged() {
        final Map<String, String> query = new LinkedHashMap<>();

        BitbucketListQueries.CLOUD.addQuery(BitbucketPageRequest.byPage(10), query);

        assertThat(query).isEmpty();
    }

    @Test
    void firstPage_shouldBeOne_whenAsked() {
        final int page = BitbucketListQueries.DATA_CENTER.firstPage(BitbucketPageRequest.byPage());

        assertThat(page).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource(BitbucketFlavor.class)
    void of_shouldReturnTheConstantOfTheFlavor_whenAFlavorIsGiven(final BitbucketFlavor flavor) {
        final BitbucketListQueries queries = BitbucketListQueries.of(flavor);

        assertThat(queries.name()).isEqualTo(flavor.name());
    }

    @Test
    void kinds_shouldFollowTheRequest_whenAsked() {
        final BitbucketListQueries queries = BitbucketListQueries.CLOUD;

        assertSoftly(softly -> {
            softly.assertThat(queries.none()).isEqualTo(BitbucketPageRequestKind.NONE);
            softly.assertThat(queries.kindOf(BitbucketPageRequest.byPage())).isEqualTo(BitbucketPageRequestKind.PAGE);
            softly.assertThat(queries.kindOf(BitbucketPageRequest.none())).isEqualTo(BitbucketPageRequestKind.NONE);
        });
    }

    @Test
    void pageSize_shouldBeTheSizeOfTheRequest_whenAsked() {
        final OptionalInt named = BitbucketListQueries.CLOUD.pageSize(BitbucketPageRequest.byPage(30));
        final OptionalInt unnamed = BitbucketListQueries.CLOUD.pageSize(BitbucketPageRequest.byPage());

        assertSoftly(softly -> {
            softly.assertThat(named).hasValue(30);
            softly.assertThat(unnamed).isEmpty();
        });
    }
}
