package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.http.HttpHeaderNames;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpRequest;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Adds the headers that Bitbucket Data Center needs on a request that changes state. Its XSRF check refuses a
 * {@code POST}, {@code PUT} or {@code PATCH} without a JSON {@code Content-Type}, and a multipart upload without
 * {@code X-Atlassian-Token: no-check}. So a {@code POST}, {@code PUT} or {@code PATCH} without a body and without a
 * {@code Content-Type} gets {@code Content-Type: application/json}, and a {@code multipart/form-data} request (in any
 * case) gets {@code X-Atlassian-Token: no-check}. A header the request already sets is kept. No credentials are added.
 */
final class DataCenterRequests implements UnaryOperator<HttpRequest> {

    static final DataCenterRequests INSTANCE = new DataCenterRequests();

    private static final String JSON = "application/json";
    private static final String MULTIPART = "multipart/form-data";
    private static final String NO_CHECK = "no-check";

    private DataCenterRequests() {}

    /**
     * The request with the Data Center headers added.
     *
     * @param request the request about to be sent
     * @return {@code request} itself when it needs no header, else a copy that differs only in the added headers
     * @throws NullPointerException if {@code request} is {@code null}
     */
    @Override
    public HttpRequest apply(final HttpRequest request) {
        requireNonNull(request, "request");
        final HttpHeaders headers = request.headers();
        final Optional<String> contentType = headers.get(HttpHeaderNames.CONTENT_TYPE);
        final boolean isJsonMissing = contentType.isEmpty()
                && request.body().isAbsent()
                && request.method().expectsBody();
        final boolean isTokenMissing =
                contentType.filter(DataCenterRequests::isMultipart).isPresent()
                        && headers.get(BitbucketHeaders.ATLASSIAN_TOKEN).isEmpty();
        if (!isJsonMissing && !isTokenMissing) {
            return request;
        }
        final HttpHeaders added = isJsonMissing
                ? headers.with(HttpHeaderNames.CONTENT_TYPE, JSON)
                : headers.with(BitbucketHeaders.ATLASSIAN_TOKEN, NO_CHECK);
        return new HttpRequest(
                request.method(), request.url(), added, request.body(), request.credentialId(), request.readOnly());
    }

    private static boolean isMultipart(final String contentType) {
        return contentType.strip().regionMatches(true, 0, MULTIPART, 0, MULTIPART.length());
    }
}
