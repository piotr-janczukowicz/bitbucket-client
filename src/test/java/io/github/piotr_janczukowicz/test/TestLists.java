package io.github.piotr_janczukowicz.test;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketListSpec;
import io.github.piotr_janczukowicz.json.JsonTypes;
import io.github.piotr_janczukowicz.test.model.TestItem;

public final class TestLists {

    public static final BitbucketListSpec<TestItem> CLOUD = BitbucketListSpec.cloud(
            JsonTypes.of(TestItem.CloudItems.class),
            TestItem.CloudItems::values,
            TestItem.CloudItems::next,
            TestItem.CloudItems::size);

    public static final BitbucketListSpec<TestItem> DATA_CENTER = BitbucketListSpec.dataCenter(
            JsonTypes.of(TestItem.DataCenterItems.class),
            TestItem.DataCenterItems::values,
            TestItem.DataCenterItems::isLastPage,
            TestItem.DataCenterItems::nextPageStart);

    private TestLists() {
        throw new UnsupportedOperationException("Utility class");
    }
}
