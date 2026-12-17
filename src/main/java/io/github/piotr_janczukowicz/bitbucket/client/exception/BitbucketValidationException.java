package io.github.piotr_janczukowicz.bitbucket.client.exception;

import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpMethod;
import java.io.Serial;
import java.net.URI;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Bitbucket refused the request because of its content: a 422, or a 400 whose body names the fields at fault. A 400
 * that names none is a plain {@link BitbucketApiException}.
 */
public final class BitbucketValidationException extends BitbucketApiException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final List<BitbucketValidationError> errors;

    /**
     * Describes a failed response.
     *
     * @param statusCode HTTP status of the response
     * @param message what went wrong, from the body or the status; cut to a readable length
     * @param rawBody the body as text, cut to a limit, or {@code null} if there was none
     * @param errors the fields at fault; empty if the body named none, as for a 422 with a text message
     * @param headers headers of the response; secrets in them are hidden when the exception is printed
     * @param method method of the request, or {@code null} if unknown
     * @param uri URI of the request, or {@code null} if unknown
     */
    public BitbucketValidationException(
            final int statusCode,
            final String message,
            final @Nullable String rawBody,
            final List<BitbucketValidationError> errors,
            final HttpHeaders headers,
            final @Nullable HttpMethod method,
            final @Nullable URI uri) {
        super(statusCode, message, rawBody, headers, method, uri);
        this.errors = List.copyOf(errors);
    }

    /**
     * The fields at fault.
     *
     * @return the errors, in the order of the body; a copy that cannot be changed
     */
    public List<BitbucketValidationError> errors() {
        return errors;
    }
}
