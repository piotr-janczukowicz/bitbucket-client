package io.github.piotr_janczukowicz.bitbucket.client.exception;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * What Bitbucket found wrong with one field of a request. A {@code null} argument is refused with a
 * {@link NullPointerException}.
 *
 * @param field name of the field as Bitbucket gives it; for Data Center, the context of the error
 * @param messages what is wrong with it, as Bitbucket words it; a copy that cannot be changed
 */
public record BitbucketValidationError(String field, List<String> messages) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public BitbucketValidationError {
        requireNonNull(field, "field");
        messages = List.copyOf(requireNonNull(messages, "messages"));
    }
}
