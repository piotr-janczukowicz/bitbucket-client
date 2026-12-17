package io.github.piotr_janczukowicz.bitbucket.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPage;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequest;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpRequest;
import io.github.piotr_janczukowicz.test.TestClients;
import io.github.piotr_janczukowicz.test.TestHosts;
import io.github.piotr_janczukowicz.test.TestLists;
import io.github.piotr_janczukowicz.test.http.HttpResponses;
import io.github.piotr_janczukowicz.test.http.ScriptedTransport;
import io.github.piotr_janczukowicz.test.model.TestItem;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import io.github.piotr_janczukowicz.uri.PathTemplate;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketResourceApiTest {

    private static final PathTemplate COMMITS = PathTemplate.of("/repositories/{workspace}/{repo}/commits");
    private static final String COMMITS_PATH = "/2.0/repositories/my%20team/r/commits";
    private static final String PAGE = "{\"values\":[{\"id\":1}]}";

    @Test
    void list_shouldSendTheQueryAndPathValues_whenThePlainOverloadIsUsed() throws IOException {
        final ScriptedTransport script = ScriptedTransport.replying(HttpResponses.ok(PAGE));

        final BitbucketPage<TestItem> page;
        try (BitbucketClient client = TestClients.client(TestHosts.CLOUD, script.transport())) {
            page = new CommitsApi(BitbucketCaller.of(client)).commits(Map.of("q", "a"));
        }

        final HttpRequest sent = script.request(0);
        assertSoftly(softly -> {
            softly.assertThat(page.items()).extracting(TestItem::id).containsExactly(1L);
            softly.assertThat(sent.uri().getRawPath()).isEqualTo(COMMITS_PATH);
            softly.assertThat(sent.uri().getRawQuery()).isEqualTo("q=a&pagelen=100");
        });
    }

    @Test
    void list_shouldSendTheQueryAndHeaders_whenTheOverlayOverloadIsUsed() throws IOException {
        final ScriptedTransport script = ScriptedTransport.replying(HttpResponses.ok(PAGE));

        try (BitbucketClient client = TestClients.client(TestHosts.CLOUD, script.transport())) {
            new CommitsApi(BitbucketCaller.of(client))
                    .commits(Map.of("q", "a"), HttpHeaders.of("Accept", "application/vnd.test+json"));
        }

        final HttpRequest sent = script.request(0);
        assertSoftly(softly -> {
            softly.assertThat(sent.uri().getRawQuery()).isEqualTo("q=a&pagelen=100");
            softly.assertThat(sent.headers().get("Accept")).hasValue("application/vnd.test+json");
        });
    }

    @Test
    void listValues_shouldRepeatTheParameter_whenAValueListIsGiven() throws IOException {
        final ScriptedTransport script = ScriptedTransport.replying(HttpResponses.ok(PAGE));

        try (BitbucketClient client = TestClients.client(TestHosts.CLOUD, script.transport())) {
            new CommitsApi(BitbucketCaller.of(client)).commitsOf(Map.of("include", List.of("main", "dev")));
        }

        final HttpRequest sent = script.request(0);
        assertSoftly(softly -> {
            softly.assertThat(sent.uri().getRawPath()).isEqualTo(COMMITS_PATH);
            softly.assertThat(sent.uri().getRawQuery()).isEqualTo("include=main&include=dev&pagelen=100");
        });
    }

    @Test
    void constructor_shouldRefuseTheCaller_whenItsFlavorIsTheOtherOne() {
        final ScriptedTransport cloudScript = ScriptedTransport.replying();
        final ScriptedTransport dataCenterScript = ScriptedTransport.replying();

        final Throwable cloudApi;
        final Throwable dataCenterApi;
        try (BitbucketClient cloud = TestClients.client(TestHosts.CLOUD, cloudScript.transport());
                BitbucketClient dataCenter = TestClients.client(TestHosts.DATA_CENTER, dataCenterScript.transport())) {
            dataCenterApi = catchThrowable(() -> new CommitsApi(BitbucketCaller.of(dataCenter)));
            cloudApi = catchThrowable(() -> new FlavoredApi(BitbucketCaller.of(cloud), BitbucketFlavor.DATA_CENTER));
        }

        assertSoftly(softly -> {
            softly.assertThat(dataCenterApi)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("this API is for Bitbucket Cloud; the client is configured for Bitbucket Data Center");
            softly.assertThat(cloudApi)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("this API is for Bitbucket Data Center; the client is configured for Bitbucket Cloud");
            softly.assertThat(cloudScript.calls()).isZero();
            softly.assertThat(dataCenterScript.calls()).isZero();
        });
    }

    @Test
    void constructor_shouldKeepTheCaller_whenTheFlavorsMatch() {
        final ScriptedTransport script = ScriptedTransport.replying();

        final Throwable thrown;
        try (BitbucketClient client = TestClients.client(TestHosts.CLOUD, script.transport())) {
            thrown = catchThrowable(() -> new CommitsApi(BitbucketCaller.of(client)));
        }

        assertThat(thrown).isNull();
    }

    @Test
    void constructor_shouldRejectNull_whenTheFlavorIsNull() {
        final ScriptedTransport script = ScriptedTransport.replying();

        final Throwable thrown;
        try (BitbucketClient client = TestClients.client(TestHosts.CLOUD, script.transport())) {
            thrown = catchThrowable(() -> new FlavoredApi(BitbucketCaller.of(client), null));
        }

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessage("flavor must not be null");
    }

    private static final class FlavoredApi extends BitbucketResourceApi {

        @SuppressWarnings("NullAway")
        FlavoredApi(final BitbucketCaller caller, final @Nullable BitbucketFlavor flavor) {
            super(caller, flavor);
        }
    }

    private static final class CommitsApi extends BitbucketResourceApi {

        CommitsApi(final BitbucketCaller caller) {
            super(caller, BitbucketFlavor.CLOUD);
        }

        BitbucketPage<TestItem> commits(final Map<String, String> query) throws IOException {
            return list(COMMITS, query, BitbucketPageRequest.byPage(), TestLists.CLOUD, "my team", "r");
        }

        BitbucketPage<TestItem> commits(final Map<String, String> query, final HttpHeaders headers) throws IOException {
            return list(COMMITS, query, BitbucketPageRequest.byPage(), TestLists.CLOUD, headers, "my team", "r");
        }

        BitbucketPage<TestItem> commitsOf(final Map<String, List<String>> query) throws IOException {
            return listValues(COMMITS, query, BitbucketPageRequest.byPage(), TestLists.CLOUD, "my team", "r");
        }
    }
}
