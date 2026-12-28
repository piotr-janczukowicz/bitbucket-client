package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPage;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequest;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.pagination.PaginationException;
import io.github.piotr_janczukowicz.test.TestLists;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.test.http.StubHttpServer.RecordedRequest;
import io.github.piotr_janczukowicz.test.http.StubHttpServer.StubResponse;
import io.github.piotr_janczukowicz.test.model.TestItem;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@IntegrationTest
class BitbucketListWalkIntegrationTest {

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    @RegisterExtension
    static final StubHttpServer OTHER = HTTP.secondOrigin();

    private static final String CLOUD_PATH = "/2.0/items";
    private static final String DATA_CENTER_CALL = "/api/latest/items";
    private static final String DATA_CENTER_PATH = "/rest/api/latest/items";
    private static final String CLOUD_CALL = "/items";
    private static final String PAGELEN = "pagelen";
    private static final String LIMIT = "limit";
    private static final String START = "start";

    @Test
    void list_shouldSendPagelen_whenTheFirstCloudPageIsRequested() throws IOException {
        HTTP.stub(GET, CLOUD_PATH, json("{\"values\":[{\"id\":1}]}"));

        try (BitbucketClient client = client(BitbucketFlavor.CLOUD)) {
            cloudList(client, BitbucketPageRequest.byPage());
        }

        HTTP.verifyQueryParam(GET, CLOUD_PATH, PAGELEN, "100");
        HTTP.verifyNoQueryParam(GET, CLOUD_PATH, LIMIT);
        HTTP.verifyNoQueryParam(GET, CLOUD_PATH, "per_page");
    }

    @Test
    void list_shouldFollowTheNextLinkAsSent_whenACloudPageNamesOne() throws IOException {
        final String next =
                HTTP.uri(CLOUD_PATH + "?pagelen=2&ctx=Zm9v%2Fbar%3D").toString();
        HTTP.stub(
                GET,
                CLOUD_PATH,
                json("{\"size\":3,\"pagelen\":2,\"next\":\"" + next + "\",\"values\":[{\"id\":1},{\"id\":2}]}"),
                json("{\"size\":3,\"pagelen\":2,\"values\":[{\"id\":3}]}"));

        final List<TestItem> items;
        final Integer total;
        try (BitbucketClient client = client(BitbucketFlavor.CLOUD)) {
            final BitbucketPage<TestItem> first = cloudList(client, BitbucketPageRequest.byPage(2));
            total = first.totalCount();
            items = first.all();
        }

        final List<RecordedRequest> sent = HTTP.requests();
        assertSoftly(softly -> {
            softly.assertThat(items).extracting(TestItem::id).containsExactly(1L, 2L, 3L);
            softly.assertThat(total).isEqualTo(3);
            softly.assertThat(sent).hasSize(2);
            softly.assertThat(sent.get(1).rawQuery()).isEqualTo("pagelen=2&ctx=Zm9v%2Fbar%3D");
        });
    }

    @Test
    void list_shouldRefuseTheNextLink_whenItLeavesTheOrigin() throws IOException {
        final String next = OTHER.uri(CLOUD_PATH + "?pagelen=2&page=2").toString();
        HTTP.stub(GET, CLOUD_PATH, json("{\"next\":\"" + next + "\",\"values\":[{\"id\":1}]}"));
        OTHER.stub(GET, CLOUD_PATH, json("{\"values\":[{\"id\":2}]}"));

        final Throwable thrown;
        try (BitbucketClient client = client(BitbucketFlavor.CLOUD)) {
            final BitbucketPage<TestItem> first = cloudList(client, BitbucketPageRequest.byPage());
            thrown = catchThrowable(first::next);
        }

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(PaginationException.class);
            softly.assertThat(OTHER.requests()).isEmpty();
            softly.assertThat(HTTP.requests()).hasSize(1);
        });
    }

    @Test
    void list_shouldEnd_whenACloudPageIs204() throws IOException {
        HTTP.stub(GET, CLOUD_PATH, 204);

        final BitbucketPage<TestItem> first;
        final Optional<BitbucketPage<TestItem>> next;
        try (BitbucketClient client = client(BitbucketFlavor.CLOUD)) {
            first = cloudList(client, BitbucketPageRequest.byPage());
            next = first.next();
        }

        assertSoftly(softly -> {
            softly.assertThat(first.items()).isEmpty();
            softly.assertThat(next).isEmpty();
            softly.assertThat(HTTP.requests()).hasSize(1);
        });
    }

    @Test
    void list_shouldSendLimit_whenTheFirstDataCenterPageIsRequested() throws IOException {
        HTTP.stub(GET, DATA_CENTER_PATH, json("{\"isLastPage\":true,\"values\":[{\"id\":1}]}"));

        try (BitbucketClient client = client(BitbucketFlavor.DATA_CENTER)) {
            dataCenterList(client, HttpCall.get(DATA_CENTER_CALL), BitbucketPageRequest.byPage());
        }

        HTTP.verifyQueryParam(GET, DATA_CENTER_PATH, LIMIT, "100");
        HTTP.verifyNoQueryParam(GET, DATA_CENTER_PATH, START);
        HTTP.verifyNoQueryParam(GET, DATA_CENTER_PATH, PAGELEN);
    }

    @Test
    void list_shouldAskForNextPageStart_whenADataCenterPageIsNotTheLast() throws IOException {
        HTTP.stub(
                GET,
                DATA_CENTER_PATH,
                json("{\"isLastPage\":false,\"start\":0,\"nextPageStart\":2,\"values\":[{\"id\":1},{\"id\":2}]}"),
                json("{\"isLastPage\":true,\"start\":2,\"values\":[{\"id\":3}]}"));

        final List<TestItem> items;
        final Integer total;
        try (BitbucketClient client = client(BitbucketFlavor.DATA_CENTER)) {
            final BitbucketPage<TestItem> first = dataCenterList(
                    client,
                    HttpCall.get(DATA_CENTER_CALL).withQuery(Map.of("filter", "a")),
                    BitbucketPageRequest.byPage());
            total = first.totalCount();
            items = first.all();
        }

        final List<RecordedRequest> sent = HTTP.requests();
        assertSoftly(softly -> {
            softly.assertThat(items).extracting(TestItem::id).containsExactly(1L, 2L, 3L);
            softly.assertThat(total).isNull();
            softly.assertThat(sent).hasSize(2);
            softly.assertThat(sent.get(1).rawQuery().split("&"))
                    .containsExactlyInAnyOrder("filter=a", "limit=100", "start=2");
        });
    }

    @Test
    void list_shouldEnd_whenTheDataCenterBodyLeavesIsLastPageOut() throws IOException {
        HTTP.stub(GET, DATA_CENTER_PATH, json("{\"nextPageStart\":1,\"values\":[{\"id\":1}]}"));

        final List<TestItem> items;
        try (BitbucketClient client = client(BitbucketFlavor.DATA_CENTER)) {
            items = dataCenterList(client, HttpCall.get(DATA_CENTER_CALL), BitbucketPageRequest.byPage())
                    .all();
        }

        assertSoftly(softly -> {
            softly.assertThat(items).extracting(TestItem::id).containsExactly(1L);
            softly.assertThat(HTTP.requests()).hasSize(1);
        });
    }

    @Test
    void list_shouldEnd_whenTheDataCenterBodyNamesNoNextPageStart() throws IOException {
        HTTP.stub(GET, DATA_CENTER_PATH, json("{\"isLastPage\":false,\"values\":[{\"id\":1}]}"));

        final List<TestItem> items;
        try (BitbucketClient client = client(BitbucketFlavor.DATA_CENTER)) {
            items = dataCenterList(client, HttpCall.get(DATA_CENTER_CALL), BitbucketPageRequest.byPage())
                    .all();
        }

        assertSoftly(softly -> {
            softly.assertThat(items).extracting(TestItem::id).containsExactly(1L);
            softly.assertThat(HTTP.requests()).hasSize(1);
        });
    }

    @Test
    void list_shouldEnd_whenADataCenterPageIs204() throws IOException {
        HTTP.stub(GET, DATA_CENTER_PATH, 204);

        final BitbucketPage<TestItem> first;
        final Optional<BitbucketPage<TestItem>> next;
        try (BitbucketClient client = client(BitbucketFlavor.DATA_CENTER)) {
            first = dataCenterList(client, HttpCall.get(DATA_CENTER_CALL), BitbucketPageRequest.byPage());
            next = first.next();
        }

        assertSoftly(softly -> {
            softly.assertThat(first.items()).isEmpty();
            softly.assertThat(next).isEmpty();
            softly.assertThat(HTTP.requests()).hasSize(1);
        });
    }

    @ParameterizedTest
    @EnumSource(BitbucketFlavor.class)
    void list_shouldSendNoPageParameter_whenTheRequestIsNone(final BitbucketFlavor flavor) throws IOException {
        final String path = flavor == BitbucketFlavor.CLOUD ? CLOUD_PATH : DATA_CENTER_PATH;
        HTTP.stub(GET, path, json("{\"values\":[]}"));

        try (BitbucketClient client = client(flavor)) {
            if (flavor == BitbucketFlavor.CLOUD) {
                cloudList(client, BitbucketPageRequest.none());
            } else {
                dataCenterList(client, HttpCall.get(DATA_CENTER_CALL), BitbucketPageRequest.none());
            }
        }

        final List<RecordedRequest> sent = HTTP.requests();
        assertSoftly(softly -> {
            softly.assertThat(sent).hasSize(1);
            softly.assertThat(sent.getFirst().rawQuery()).isNullOrEmpty();
        });
    }

    private static BitbucketPage<TestItem> cloudList(final BitbucketClient client, final BitbucketPageRequest request)
            throws IOException {
        return BitbucketCaller.of(client).list(HttpCall.get(CLOUD_CALL), request, TestLists.CLOUD);
    }

    private static BitbucketPage<TestItem> dataCenterList(
            final BitbucketClient client, final HttpCall call, final BitbucketPageRequest request) throws IOException {
        return BitbucketCaller.of(client).list(call, request, TestLists.DATA_CENTER);
    }

    private static StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(StandardCharsets.UTF_8));
    }

    private static BitbucketClient client(final BitbucketFlavor flavor) {
        return BitbucketClients.create(
                BitbucketAuthenticationProviders.accessToken("token"),
                "bitbucket-test/1.0",
                BitbucketClientConfiguration.builder()
                        .settings(s -> s.baseUri(HTTP.baseUri()))
                        .flavor(flavor)
                        .build());
    }
}
