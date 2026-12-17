package io.github.piotr_janczukowicz.bitbucket.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPage;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequest;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequestKind;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.json.JsonTypes;
import io.github.piotr_janczukowicz.test.TestClients;
import io.github.piotr_janczukowicz.test.TestHosts;
import io.github.piotr_janczukowicz.test.TestLists;
import io.github.piotr_janczukowicz.test.http.HttpResponses;
import io.github.piotr_janczukowicz.test.http.ScriptedTransport;
import io.github.piotr_janczukowicz.test.model.TestItem;
import io.github.piotr_janczukowicz.test.model.TestRepository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@UnitTest
class BitbucketCallerListTest {

    private static final String ITEMS = "/items";
    private static final String REPOSITORY = "/repositories/w/r";

    @Test
    void list_shouldRefuseTheSpec_whenItIsOfTheOtherFlavor() {
        final ScriptedTransport cloudScript = ScriptedTransport.replying();
        final ScriptedTransport dataCenterScript = ScriptedTransport.replying();

        final Throwable dataCenterSpec;
        final Throwable cloudSpec;
        try (BitbucketClient cloud = client(cloudScript, TestHosts.CLOUD, BitbucketFlavor.CLOUD);
                BitbucketClient dataCenter =
                        client(dataCenterScript, TestHosts.DATA_CENTER, BitbucketFlavor.DATA_CENTER)) {
            dataCenterSpec = catchThrowable(() -> BitbucketCaller.of(cloud)
                    .list(HttpCall.get(ITEMS), BitbucketPageRequest.byPage(), TestLists.DATA_CENTER));
            cloudSpec = catchThrowable(() -> BitbucketCaller.of(dataCenter)
                    .list(HttpCall.get(ITEMS), BitbucketPageRequest.byPage(), TestLists.CLOUD));
        }

        assertSoftly(softly -> {
            softly.assertThat(dataCenterSpec)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("a Data Center list cannot be read through a Cloud client");
            softly.assertThat(cloudSpec)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("a Cloud list cannot be read through a Data Center client");
            softly.assertThat(cloudScript.calls() + dataCenterScript.calls()).isZero();
        });
    }

    @Test
    void list_shouldRefuseThePageSize_whenItIsAboveTheMaximum() {
        final ScriptedTransport script = ScriptedTransport.replying();

        final Throwable thrown;
        try (BitbucketClient client = client(script, TestHosts.CLOUD, BitbucketFlavor.CLOUD)) {
            thrown = catchThrowable(() -> BitbucketCaller.of(client)
                    .list(HttpCall.get(ITEMS), BitbucketPageRequest.byPage(101), TestLists.CLOUD));
        }

        assertSoftly(softly -> {
            softly.assertThat(thrown)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("100");
            softly.assertThat(script.calls()).isZero();
        });
    }

    @Test
    void list_shouldRefuse_whenAnArgumentIsNull() {
        final ScriptedTransport script = ScriptedTransport.replying();

        final Throwable noCall;
        final Throwable noRequest;
        final Throwable noSpec;
        try (BitbucketClient client = client(script, TestHosts.CLOUD, BitbucketFlavor.CLOUD)) {
            final BitbucketCaller caller = BitbucketCaller.of(client);
            noCall = catchThrowable(() -> caller.list(null, BitbucketPageRequest.byPage(), TestLists.CLOUD));
            noRequest = catchThrowable(() -> caller.list(HttpCall.get(ITEMS), null, TestLists.CLOUD));
            noSpec = catchThrowable(() -> caller.list(HttpCall.get(ITEMS), BitbucketPageRequest.byPage(), null));
        }

        assertSoftly(softly -> {
            softly.assertThat(noCall).isInstanceOf(NullPointerException.class).hasMessageContaining("call");
            softly.assertThat(noRequest)
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("request");
            softly.assertThat(noSpec).isInstanceOf(NullPointerException.class).hasMessageContaining("spec");
        });
    }

    @Test
    void list_shouldReportNoTotal_whenTheCloudSpecReadsNoSize() throws IOException {
        final ScriptedTransport script =
                ScriptedTransport.replying(HttpResponses.ok("{\"size\":5,\"values\":[{\"id\":4}]}"));
        final BitbucketListSpec<TestItem> spec = BitbucketListSpec.cloud(
                JsonTypes.of(TestItem.CloudItems.class), TestItem.CloudItems::values, TestItem.CloudItems::next, null);

        final BitbucketPage<TestItem> page;
        try (BitbucketClient client = client(script, TestHosts.CLOUD, BitbucketFlavor.CLOUD)) {
            page = BitbucketCaller.of(client).list(HttpCall.get(ITEMS), BitbucketPageRequest.byPage(), spec);
        }

        assertSoftly(softly -> {
            softly.assertThat(page.items()).extracting(TestItem::id).containsExactly(4L);
            softly.assertThat(page.totalCount()).isNull();
            softly.assertThat(script.request(0).uri().getRawQuery()).isEqualTo("pagelen=100");
        });
    }

    @ParameterizedTest
    @CsvSource({"CLOUD, pagelen", "DATA_CENTER, limit"})
    void pageParameters_shouldAddTheSizeOfTheFlavor_whenTheRequestIsPaged(
            final BitbucketFlavor flavor, final String parameter) {
        final ScriptedTransport script = ScriptedTransport.replying();

        final HttpCall call;
        try (BitbucketClient client = client(script, host(flavor), flavor)) {
            call = BitbucketCaller.of(client)
                    .pageParameters(
                            HttpCall.get(ITEMS),
                            BitbucketPageRequest.byPage(30),
                            Set.of(BitbucketPageRequestKind.PAGE));
        }

        assertThat(call.query()).containsExactly(Map.entry(parameter, List.of("30")));
    }

    @Test
    void fetch_shouldReadSnakeCase_whenTheClientIsCloud() throws IOException {
        final ScriptedTransport script = ScriptedTransport.replying(HttpResponses.ok("{\"full_name\":\"w/r\"}"));

        final TestRepository repository;
        try (BitbucketClient client = client(script, TestHosts.CLOUD, null)) {
            repository = BitbucketCaller.of(client).fetch(HttpCall.get(REPOSITORY), TestRepository.class);
        }

        assertThat(repository.fullName()).isEqualTo("w/r");
    }

    @Test
    void fetch_shouldReadCamelCase_whenTheClientIsDataCenter() throws IOException {
        final ScriptedTransport script = ScriptedTransport.replying(HttpResponses.ok("{\"fullName\":\"P/r\"}"));

        final TestRepository repository;
        try (BitbucketClient client = client(script, TestHosts.DATA_CENTER, null)) {
            repository = BitbucketCaller.of(client).fetch(HttpCall.get(REPOSITORY), TestRepository.class);
        }

        assertThat(repository.fullName()).isEqualTo("P/r");
    }

    @Test
    void of_shouldUseTheConfiguredFlavor_whenItOverridesTheOneTheHostImplies() throws IOException {
        final ScriptedTransport script = ScriptedTransport.replying(HttpResponses.ok("{\"full_name\":\"w/r\"}"));

        final BitbucketFlavor flavor;
        final TestRepository repository;
        try (BitbucketClient client = client(script, TestHosts.DATA_CENTER, BitbucketFlavor.CLOUD)) {
            flavor = client.flavor();
            repository = BitbucketCaller.of(client).fetch(HttpCall.get(REPOSITORY), TestRepository.class);
        }

        assertSoftly(softly -> {
            softly.assertThat(flavor).isEqualTo(BitbucketFlavor.CLOUD);
            softly.assertThat(repository.fullName()).isEqualTo("w/r");
        });
    }

    private static URI host(final BitbucketFlavor flavor) {
        return flavor == BitbucketFlavor.CLOUD ? TestHosts.CLOUD : TestHosts.DATA_CENTER;
    }

    private static BitbucketClient client(
            final ScriptedTransport script, final URI baseUri, final @Nullable BitbucketFlavor flavor) {
        return TestClients.client(
                script.transport(),
                TestClients.configurationBuilder(baseUri).flavor(flavor).build());
    }
}
