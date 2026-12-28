package io.github.piotr_janczukowicz.bitbucket.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.json.JsonType;
import io.github.piotr_janczukowicz.json.JsonTypes;
import io.github.piotr_janczukowicz.test.TestLists;
import io.github.piotr_janczukowicz.test.model.TestItem;
import io.github.piotr_janczukowicz.test.model.TestItem.CloudItems;
import io.github.piotr_janczukowicz.test.model.TestItem.DataCenterItems;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class BitbucketListSpecTest {

    private static final JsonType<CloudItems> CLOUD_TYPE = JsonTypes.of(CloudItems.class);
    private static final JsonType<DataCenterItems> DATA_CENTER_TYPE = JsonTypes.of(DataCenterItems.class);

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void withMaxPerPage_shouldRefuseTheSize_whenItIsOutsideTheRange(final int maxPerPage) {
        final Throwable thrown = catchThrowable(() -> TestLists.CLOUD.withMaxPerPage(maxPerPage));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("maxPerPage");
    }

    @Test
    void cloud_shouldRefuseNull_whenAnArgumentOtherThanSizeIsNull() {
        final Throwable noType = catchThrowable(
                () -> BitbucketListSpec.<TestItem, CloudItems>cloud(null, CloudItems::values, CloudItems::next, null));
        final Throwable noItems =
                catchThrowable(() -> BitbucketListSpec.cloud(CLOUD_TYPE, null, CloudItems::next, null));
        final Throwable noNext =
                catchThrowable(() -> BitbucketListSpec.cloud(CLOUD_TYPE, CloudItems::values, null, null));
        final Throwable noSize =
                catchThrowable(() -> BitbucketListSpec.cloud(CLOUD_TYPE, CloudItems::values, CloudItems::next, null));

        assertSoftly(softly -> {
            softly.assertThat(noType).isInstanceOf(NullPointerException.class).hasMessageContaining("wrapperType");
            softly.assertThat(noItems).isInstanceOf(NullPointerException.class).hasMessageContaining("items");
            softly.assertThat(noNext).isInstanceOf(NullPointerException.class).hasMessageContaining("next");
            softly.assertThat(noSize).isNull();
        });
    }

    @Test
    void dataCenter_shouldRefuseNull_whenAnArgumentIsNull() {
        final Throwable noType = catchThrowable(() -> BitbucketListSpec.<TestItem, DataCenterItems>dataCenter(
                null, DataCenterItems::values, DataCenterItems::isLastPage, DataCenterItems::nextPageStart));
        final Throwable noItems = catchThrowable(() -> BitbucketListSpec.dataCenter(
                DATA_CENTER_TYPE, null, DataCenterItems::isLastPage, DataCenterItems::nextPageStart));
        final Throwable noLastPage = catchThrowable(() -> BitbucketListSpec.dataCenter(
                DATA_CENTER_TYPE, DataCenterItems::values, null, DataCenterItems::nextPageStart));
        final Throwable noStart = catchThrowable(() -> BitbucketListSpec.dataCenter(
                DATA_CENTER_TYPE, DataCenterItems::values, DataCenterItems::isLastPage, null));

        assertSoftly(softly -> {
            softly.assertThat(noType).isInstanceOf(NullPointerException.class).hasMessageContaining("wrapperType");
            softly.assertThat(noItems).isInstanceOf(NullPointerException.class).hasMessageContaining("items");
            softly.assertThat(noLastPage)
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("isLastPage");
            softly.assertThat(noStart).isInstanceOf(NullPointerException.class).hasMessageContaining("nextPageStart");
        });
    }

    @Test
    void flavor_shouldBeKept_whenTheSpecIsCopied() {
        final BitbucketListSpec<?> cloud = TestLists.CLOUD.withoutPerPage();
        final BitbucketListSpec<?> dataCenter = TestLists.DATA_CENTER.withMaxPerPage(50);

        assertSoftly(softly -> {
            softly.assertThat(cloud.flavor()).isEqualTo(BitbucketFlavor.CLOUD);
            softly.assertThat(dataCenter.flavor()).isEqualTo(BitbucketFlavor.DATA_CENTER);
        });
    }
}
