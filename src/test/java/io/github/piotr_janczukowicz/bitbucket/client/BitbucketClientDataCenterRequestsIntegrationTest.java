package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;

import io.github.piotr_janczukowicz.http.MultipartFormData;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@IntegrationTest
class BitbucketClientDataCenterRequestsIntegrationTest {

    private static final String AGENT = "bitbucket-test/1.0";
    private static final String CONTENT_TYPE = "Content-Type";
    private static final String MERGE = "/rest/api/latest/projects/P/repos/r/pull-requests/1/merge";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    @Test
    void execute_shouldSendJsonContentType_whenADataCenterPostHasNoBody() throws IOException {
        HTTP.stub(POST, MERGE, 200);

        try (BitbucketClient client = client(BitbucketFlavor.DATA_CENTER)) {
            client.execute(HttpCall.post("api/latest/projects/P/repos/r/pull-requests/1/merge"));
        }

        HTTP.verifyHeader(POST, MERGE, CONTENT_TYPE, "application/json");
    }

    @Test
    void execute_shouldSendNoContentType_whenACloudPostHasNoBody() throws IOException {
        final String path = "/2.0/repositories/w/r/pullrequests/1/approve";
        HTTP.stub(POST, path, 200);

        try (BitbucketClient client = client(BitbucketFlavor.CLOUD)) {
            client.execute(HttpCall.post("repositories/w/r/pullrequests/1/approve"));
        }

        HTTP.verifyNoHeader(POST, path, CONTENT_TYPE);
    }

    @Test
    void multipart_shouldSendTheAtlassianToken_whenADataCenterUploadIsSent() throws IOException {
        final String path = "/rest/api/latest/projects/P/repos/r/browse/README.md";
        HTTP.stub(PUT, path, 200);
        final MultipartFormData form = MultipartFormData.builder()
                .text("message", "Update the readme")
                .file("content", "README.md", "text/markdown", "# r".getBytes(StandardCharsets.UTF_8))
                .build();

        try (BitbucketClient client = client(BitbucketFlavor.DATA_CENTER)) {
            final BitbucketCaller caller = BitbucketCaller.of(client);
            caller.send(caller.multipart(HttpCall.put("api/latest/projects/P/repos/r/browse/README.md"), form));
        }

        HTTP.verifyHeader(PUT, path, "X-Atlassian-Token", "no-check");
    }

    private static BitbucketClient client(final BitbucketFlavor flavor) {
        return BitbucketClients.create(
                BitbucketAuthenticationProviders.accessToken("token"),
                AGENT,
                BitbucketClientConfiguration.builder()
                        .settings(s -> s.baseUri(HTTP.baseUri()))
                        .flavor(flavor)
                        .build());
    }
}
