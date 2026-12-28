package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketForbiddenException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketNotFoundException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketRateLimitException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketUnauthorizedException;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketValidationError;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketValidationException;
import io.github.piotr_janczukowicz.bitbucket.client.ratelimit.BitbucketRateLimitSnapshot;
import io.github.piotr_janczukowicz.bitbucket.json.BitbucketJsonCodecs;
import io.github.piotr_janczukowicz.http.HttpErrorBodies;
import io.github.piotr_janczukowicz.http.HttpMethod;
import io.github.piotr_janczukowicz.http.HttpResponse;
import io.github.piotr_janczukowicz.http.client.HttpErrorMapper;
import io.github.piotr_janczukowicz.http.client.internal.ErrorBodyReader;
import io.github.piotr_janczukowicz.http.client.internal.ErrorBodyReader.ErrorBody;
import io.github.piotr_janczukowicz.json.JsonCodec;
import io.github.piotr_janczukowicz.util.ListUtils;
import io.github.piotr_janczukowicz.util.StringUtils;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Turns a failed Bitbucket response into the exception of its status. The status decides the type and never the
 * message, which Bitbucket may reword. The body only supplies the message, the fields at fault, and the raw text.
 *
 * <p>A 422, and a 400 whose body names fields (the {@code fields} of a Cloud error, or Data Center errors with a
 * {@code context}), are {@link BitbucketValidationException}; any other 400 stays a plain
 * {@link BitbucketApiException}.
 *
 * <p>The message is the Cloud {@code message}, followed by {@code ": "} and the {@code detail} when there is one, or
 * the messages of the Data Center errors joined with {@code "; "}; a Cloud {@code detail} without a {@code message} is
 * the message on its own. Without any of these, it describes the field errors, and without those it is the fallback of
 * the status.
 *
 * <p>An instance maps the failed responses of one client and reads time from the clock that stamps the rate-limit quota
 * of that client.
 */
final class BitbucketErrors implements HttpErrorMapper {

    private static final JsonCodec CODEC = BitbucketJsonCodecs.cloud();

    private static final String SEPARATOR = "; ";

    private final Clock clock;

    /**
     * Mapper that reads time from {@code clock}.
     *
     * @param clock time source of the rate-limit data
     * @throws NullPointerException if {@code clock} is {@code null}
     */
    BitbucketErrors(final Clock clock) {
        this.clock = requireNonNull(clock, "clock");
    }

    @Override
    public RuntimeException map(final HttpMethod method, final HttpResponse response, final URI requestUri) {
        return toException(method, response, requestUri, clock);
    }

    @Override
    public RuntimeException redirectFailure(
            final HttpResponse response,
            final String message,
            final @Nullable String rawBody,
            final @Nullable HttpMethod method,
            final URI uri) {
        return new BitbucketApiException(response.statusCode(), message, rawBody, response.headers(), method, uri);
    }

    static BitbucketApiException toException(
            final HttpMethod method, final HttpResponse response, final URI requestUri, final Clock clock) {
        requireNonNull(method, "method");
        requireNonNull(response, "response");
        requireNonNull(requestUri, "requestUri");
        requireNonNull(clock, "clock");

        final ErrorBody<BitbucketErrorBody> read =
                ErrorBodyReader.read(response, CODEC, BitbucketErrorBody.class, "Bitbucket");
        final BitbucketErrorBody body = read.body();
        final ParsedError parsed = body == null
                ? new ParsedError(read.fallbackMessage(), List.of(), read.rawBody())
                : fromBody(body, read.fallbackMessage(), read.rawBody());
        final Failure failure = new Failure(response, parsed, method, requestUri, clock);
        return switch (response.status().orElse(null)) {
            case UNAUTHORIZED -> failure.unauthorized();
            case FORBIDDEN -> failure.forbidden();
            case NOT_FOUND -> failure.notFound();
            case TOO_MANY_REQUESTS -> failure.rateLimited();
            case UNPROCESSABLE_ENTITY -> failure.invalid();
            case BAD_REQUEST -> parsed.errors().isEmpty() ? failure.generic() : failure.invalid();
            case null, default -> failure.generic();
        };
    }

    private static ParsedError fromBody(
            final BitbucketErrorBody body, final String fallbackMessage, final @Nullable String rawBody) {
        final List<BitbucketValidationError> errors = body.fieldErrors().stream()
                .map(field -> new BitbucketValidationError(
                        scrubbed(field.field()),
                        field.messages().stream().map(BitbucketErrors::scrubbed).toList()))
                .toList();
        return new ParsedError(scrubbed(messageOf(body, errors, fallbackMessage)), errors, rawBody);
    }

    private static String scrubbed(final String text) {
        return Objects.requireNonNull(HttpErrorBodies.scrubbed(text));
    }

    private static String messageOf(
            final BitbucketErrorBody body, final List<BitbucketValidationError> errors, final String fallbackMessage) {
        final String message = body.messages().stream()
                .filter(text -> !StringUtils.isBlank(text))
                .collect(Collectors.joining(SEPARATOR));
        final String detail = body.detail();
        final String usableDetail = detail == null || StringUtils.isBlank(detail) ? "" : detail;
        if (!message.isEmpty()) {
            return usableDetail.isEmpty() ? message : message + ": " + usableDetail;
        }
        if (!usableDetail.isEmpty()) {
            return usableDetail;
        }
        if (!errors.isEmpty()) {
            return errors.stream().map(BitbucketErrors::describe).collect(Collectors.joining(SEPARATOR));
        }
        return fallbackMessage;
    }

    private static String describe(final BitbucketValidationError error) {
        return error.field() + " " + String.join(", ", error.messages());
    }

    private record ParsedError(
            String message,
            List<BitbucketValidationError> errors,
            @Nullable String rawBody) {

        ParsedError {
            requireNonNull(message, "message");
            errors = ListUtils.copyOf(errors, "errors");
        }
    }

    private record Failure(HttpResponse response, ParsedError parsed, HttpMethod method, URI uri, Clock clock) {

        BitbucketApiException generic() {
            return new BitbucketApiException(
                    response.statusCode(), parsed.message(), parsed.rawBody(), response.headers(), method, uri);
        }

        BitbucketApiException unauthorized() {
            return new BitbucketUnauthorizedException(
                    response.statusCode(), parsed.message(), parsed.rawBody(), response.headers(), method, uri);
        }

        BitbucketApiException forbidden() {
            return new BitbucketForbiddenException(
                    response.statusCode(), parsed.message(), parsed.rawBody(), response.headers(), method, uri);
        }

        BitbucketApiException notFound() {
            return new BitbucketNotFoundException(
                    response.statusCode(), parsed.message(), parsed.rawBody(), response.headers(), method, uri);
        }

        BitbucketApiException rateLimited() {
            final Instant now = clock.instant();
            final BitbucketRateLimitSnapshot rateLimit =
                    BitbucketRateLimitReading.read(response.headers(), now).orElse(null);
            final Instant retryAt = response.retryAfter(clock)
                    .filter(delay -> delay.compareTo(Duration.ZERO) > 0)
                    .map(now::plus)
                    .orElse(null);
            return new BitbucketRateLimitException(
                    parsed.message(),
                    new BitbucketRateLimitException.ResponseDetails(
                            response.statusCode(), parsed.rawBody(), response.headers(), method, uri),
                    rateLimit,
                    retryAt);
        }

        BitbucketApiException invalid() {
            return new BitbucketValidationException(
                    response.statusCode(),
                    parsed.message(),
                    parsed.rawBody(),
                    parsed.errors(),
                    response.headers(),
                    method,
                    uri);
        }
    }
}
