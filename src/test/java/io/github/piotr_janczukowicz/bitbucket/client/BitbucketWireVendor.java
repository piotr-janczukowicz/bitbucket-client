package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.http.HttpHeaderNames.CONTENT_TYPE;
import static io.github.piotr_janczukowicz.test.http.StubHttpServer.status;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketForbiddenException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketNotFoundException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketRateLimitException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketUnauthorizedException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketValidationException;
import io.github.piotr_janczukowicz.http.client.AbstractHttpCaller;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.http.client.HttpException;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProvider;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProviders;
import io.github.piotr_janczukowicz.http.testsupport.CredentialCase;
import io.github.piotr_janczukowicz.http.testsupport.ErrorCase;
import io.github.piotr_janczukowicz.http.testsupport.WireList;
import io.github.piotr_janczukowicz.http.testsupport.WireOptions;
import io.github.piotr_janczukowicz.http.testsupport.WireVendor;
import io.github.piotr_janczukowicz.test.http.StubHttpServer.StubResponse;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.stream.Stream;
import tools.jackson.core.io.JsonStringEncoder;

public final class BitbucketWireVendor implements WireVendor<BitbucketClient> {

    public static final BitbucketWireVendor CLOUD = new BitbucketWireVendor(BitbucketFlavor.CLOUD);

    public static final BitbucketWireVendor DATA_CENTER = new BitbucketWireVendor(BitbucketFlavor.DATA_CENTER);

    public static final String USER_AGENT = "bitbucket-test/1.0";

    private static final String JSON = "application/json";
    private static final String AUTHORIZATION = "Authorization";
    private static final String FIELD = "title";
    private static final String FIELD_MESSAGE = "is missing";
    private static final String NO_GRAPHQL = "Bitbucket has no GraphQL endpoint";
    private static final String NO_REMAINING =
            "Bitbucket reports no count of requests left: Cloud sends only the limit, Data Center nothing";
    private static final String NO_LIST =
            "Bitbucket reads its lists from the body, which BitbucketListWalkIntegrationTest covers";

    private final BitbucketFlavor flavor;

    private BitbucketWireVendor(final BitbucketFlavor flavor) {
        this.flavor = flavor;
    }

    @Override
    public BitbucketClient client(final URI server, final WireOptions options) {
        return client(server, options, AuthenticationProviders.bearer(options.token()));
    }

    private BitbucketClient client(
            final URI server, final WireOptions options, final AuthenticationProvider authentication) {
        return BitbucketClients.create(
                authentication,
                USER_AGENT,
                BitbucketClientConfiguration.builder()
                        .settings(options.settings(server))
                        .flavor(flavor)
                        .build());
    }

    @Override
    public AbstractHttpCaller caller(final BitbucketClient client) {
        return BitbucketCaller.of(client);
    }

    @Override
    public String apiRoot() {
        return flavor == BitbucketFlavor.CLOUD ? "/2.0" : "/rest";
    }

    @Override
    public List<CredentialCase<BitbucketClient>> credentialCases() {
        final String token = WireOptions.defaults().token();
        final String user = flavor == BitbucketFlavor.CLOUD ? "dev@example.test" : "dev";
        final AuthenticationProvider basic = flavor == BitbucketFlavor.CLOUD
                ? BitbucketAuthenticationProviders.apiToken(user, token)
                : BitbucketAuthenticationProviders.basic(user, token);
        final String encoded =
                Base64.getEncoder().encodeToString((user + ":" + token).getBytes(StandardCharsets.UTF_8));
        return List.of(
                credential("bearer", BitbucketAuthenticationProviders.accessToken(token), "Bearer " + token),
                credential("basic", basic, "Basic " + encoded));
    }

    private CredentialCase<BitbucketClient> credential(
            final String name, final AuthenticationProvider authentication, final String authorization) {
        return new CredentialCase<>(
                name,
                server -> client(server, WireOptions.defaults(), authentication),
                Map.of(AUTHORIZATION, authorization));
    }

    @Override
    public String graphqlPath() {
        throw new UnsupportedOperationException(NO_GRAPHQL);
    }

    @Override
    public HttpCall graphqlCall(final BitbucketClient client) {
        throw new UnsupportedOperationException(NO_GRAPHQL);
    }

    @Override
    public Map<String, String> standardHeaders() {
        return Map.of("Accept", JSON, "User-Agent", USER_AGENT);
    }

    @Override
    public String errorBody(final String message) {
        final String quoted = "\"" + new String(JsonStringEncoder.getInstance().quoteAsCharArray(message)) + "\"";
        return flavor == BitbucketFlavor.CLOUD
                ? "{\"type\":\"error\",\"error\":{\"message\":" + quoted + "}}"
                : "{\"errors\":[{\"message\":" + quoted + "}]}";
    }

    @Override
    public List<ErrorCase> errorCases() {
        return Stream.of(400, 401, 403, 404, 409, 410, 422, 429, 500, 502, 503)
                .flatMap(code -> Stream.of(withBody(code), withoutBody(code)))
                .toList();
    }

    private ErrorCase withBody(final int code) {
        if (code != 422) {
            return new ErrorCase(
                    code + " with a body",
                    code,
                    Map.of(CONTENT_TYPE, JSON),
                    errorBody("failed-" + code),
                    typeOf(code),
                    "failed-" + code);
        }
        final boolean cloud = flavor == BitbucketFlavor.CLOUD;
        final String body = cloud
                ? "{\"type\":\"error\",\"error\":{\"fields\":{\"" + FIELD + "\":[\"" + FIELD_MESSAGE + "\"]}}}"
                : "{\"errors\":[{\"context\":\"" + FIELD + "\",\"message\":\"" + FIELD_MESSAGE + "\"}]}";
        return new ErrorCase(
                code + " with field errors",
                code,
                Map.of(CONTENT_TYPE, JSON),
                body,
                typeOf(code),
                cloud ? FIELD + " " + FIELD_MESSAGE : FIELD_MESSAGE,
                failure -> assertThat(((BitbucketValidationException) failure).errors())
                        .singleElement()
                        .satisfies(error -> {
                            assertThat(error.field()).isEqualTo(FIELD);
                            assertThat(error.messages()).containsExactly(FIELD_MESSAGE);
                        }));
    }

    private static ErrorCase withoutBody(final int code) {
        return new ErrorCase(code + " without a body", code, Map.of(), "", typeOf(code), "HTTP " + code);
    }

    private static Class<? extends BitbucketApiException> typeOf(final int code) {
        return switch (code) {
            case 401 -> BitbucketUnauthorizedException.class;
            case 403 -> BitbucketForbiddenException.class;
            case 404 -> BitbucketNotFoundException.class;
            case 422 -> BitbucketValidationException.class;
            case 429 -> BitbucketRateLimitException.class;
            default -> BitbucketApiException.class;
        };
    }

    @Override
    public StubResponse rateLimited(final Duration retryAfter, final Instant reset, final int remaining) {
        final StubResponse response = status(429)
                .header(CONTENT_TYPE, JSON)
                .body(errorBody("Rate limit exceeded").getBytes(StandardCharsets.UTF_8));
        if (flavor == BitbucketFlavor.CLOUD) {
            response.header("X-RateLimit-Limit", "1000").header("X-RateLimit-Resource", "api-repositories");
        }
        return retryAfter.isZero() ? response : response.header("Retry-After", String.valueOf(retryAfter.toSeconds()));
    }

    @Override
    public StubResponse quota(final int remaining, final Instant reset) {
        throw new UnsupportedOperationException(NO_REMAINING);
    }

    @Override
    public OptionalInt lastRemaining(final BitbucketClient client) {
        throw new UnsupportedOperationException(NO_REMAINING);
    }

    @Override
    public WireList list(final BitbucketClient client, final HttpCall call) {
        throw new UnsupportedOperationException(NO_LIST);
    }

    @Override
    public void checkRateLimitException(final HttpException thrown, final Instant reset) {
        throw new UnsupportedOperationException(NO_REMAINING);
    }

    @Override
    public Class<BitbucketRateLimitException> rateLimitException() {
        return BitbucketRateLimitException.class;
    }

    @Override
    public Class<BitbucketApiException> apiException() {
        return BitbucketApiException.class;
    }

    @Override
    public Class<BitbucketNotFoundException> notFoundException() {
        return BitbucketNotFoundException.class;
    }
}
