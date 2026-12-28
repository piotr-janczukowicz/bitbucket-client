package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.http.HttpBody;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpMethod;
import io.github.piotr_janczukowicz.http.HttpRequest;
import io.github.piotr_janczukowicz.http.uri.ParsedUrl;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@UnitTest
class DataCenterRequestsTest {

    private static final URI TARGET = URI.create("https://bitbucket.example.test/rest/api/latest/x");
    private static final String CONTENT_TYPE = "Content-Type";
    private static final String ATLASSIAN_TOKEN = "X-Atlassian-Token";
    private static final String MULTIPART = "Multipart/Form-Data; boundary=b";

    @ParameterizedTest
    @EnumSource(
            value = HttpMethod.class,
            names = {"POST", "PUT", "PATCH"})
    void apply_shouldAddJsonContentType_whenAWriteHasNoBodyAndNoContentType(final HttpMethod method) {
        final HttpRequest request = new HttpRequest(method, TARGET, HttpHeaders.empty(), HttpBody.absent());

        final HttpRequest applied = DataCenterRequests.INSTANCE.apply(request);

        assertThat(applied.headers().get(CONTENT_TYPE)).contains("application/json");
    }

    @Test
    void apply_shouldKeepTheContentType_whenTheRequestSetsOne() {
        final HttpRequest request =
                new HttpRequest(HttpMethod.POST, TARGET, HttpHeaders.of(CONTENT_TYPE, "text/plain"), HttpBody.absent());

        final HttpRequest applied = DataCenterRequests.INSTANCE.apply(request);

        assertThat(applied.headers().get(CONTENT_TYPE)).contains("text/plain");
    }

    @Test
    void apply_shouldAddNoContentType_whenAWriteHasABody() {
        final HttpRequest request = new HttpRequest(
                HttpMethod.POST, TARGET, HttpHeaders.empty(), HttpBody.of("x".getBytes(StandardCharsets.UTF_8)));

        final HttpRequest applied = DataCenterRequests.INSTANCE.apply(request);

        assertThat(applied.headers().get(CONTENT_TYPE)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(
            value = HttpMethod.class,
            names = {"GET", "DELETE"})
    void apply_shouldAddNoContentType_whenTheMethodIsAReadOrDelete(final HttpMethod method) {
        final HttpRequest request = new HttpRequest(method, TARGET, HttpHeaders.empty(), HttpBody.absent());

        final HttpRequest applied = DataCenterRequests.INSTANCE.apply(request);

        assertThat(applied.headers().get(CONTENT_TYPE)).isEmpty();
    }

    @Test
    void apply_shouldAddTheAtlassianToken_whenTheBodyIsMultipart() {
        final HttpRequest request = new HttpRequest(
                HttpMethod.POST,
                TARGET,
                HttpHeaders.of(CONTENT_TYPE, MULTIPART),
                HttpBody.of("--b--".getBytes(StandardCharsets.UTF_8)));

        final HttpRequest applied = DataCenterRequests.INSTANCE.apply(request);

        assertThat(applied.headers().get(ATLASSIAN_TOKEN)).contains("no-check");
    }

    @Test
    void apply_shouldKeepTheAtlassianToken_whenTheRequestSetsOne() {
        final HttpRequest request = new HttpRequest(
                HttpMethod.POST,
                TARGET,
                HttpHeaders.of(CONTENT_TYPE, MULTIPART, ATLASSIAN_TOKEN, "nocheck"),
                HttpBody.of("--b--".getBytes(StandardCharsets.UTF_8)));

        final HttpRequest applied = DataCenterRequests.INSTANCE.apply(request);

        assertThat(applied.headers().get(ATLASSIAN_TOKEN)).contains("nocheck");
    }

    @Test
    void apply_shouldReturnTheSameRequest_whenNothingIsAdded() {
        final HttpRequest request = new HttpRequest(HttpMethod.GET, TARGET, HttpHeaders.empty(), HttpBody.absent());

        final HttpRequest applied = DataCenterRequests.INSTANCE.apply(request);

        assertThat(applied).isSameAs(request);
    }

    @Test
    void apply_shouldKeepTheRequestOtherwise_whenHeadersAreAdded() {
        final HttpRequest request = new HttpRequest(
                HttpMethod.PUT,
                ParsedUrl.of(TARGET),
                HttpHeaders.of("Accept", "application/json"),
                HttpBody.absent(),
                "basic:alice",
                true);

        final HttpRequest applied = DataCenterRequests.INSTANCE.apply(request);

        assertSoftly(softly -> {
            softly.assertThat(applied.method()).isEqualTo(HttpMethod.PUT);
            softly.assertThat(applied.url()).isEqualTo(request.url());
            softly.assertThat(applied.body()).isEqualTo(request.body());
            softly.assertThat(applied.credentialId()).isEqualTo("basic:alice");
            softly.assertThat(applied.readOnly()).isTrue();
            softly.assertThat(applied.headers().get("Accept")).contains("application/json");
        });
    }
}
