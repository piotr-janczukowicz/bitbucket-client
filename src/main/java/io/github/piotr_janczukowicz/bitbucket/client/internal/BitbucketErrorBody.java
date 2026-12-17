package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.util.ListUtils;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The body of a Bitbucket error response, in whichever of the two shapes Bitbucket uses: Cloud wraps one {@code error}
 * object with a {@code message}, an optional {@code detail} and optional {@code fields}; Data Center sends an
 * {@code errors} array whose entries carry a {@code message} and an optional {@code context}. A {@code null} list is
 * refused with a {@link NullPointerException}.
 *
 * @param messages the message of the Cloud error, or the message of every Data Center error; a copy that cannot be
 *     changed
 * @param detail the {@code detail} of a Cloud error, or {@code null} if there is none
 * @param fieldErrors the fields that the body names, in body order; a copy that cannot be changed
 */
public record BitbucketErrorBody(
        List<String> messages, @Nullable String detail, List<FieldError> fieldErrors) {

    public BitbucketErrorBody {
        messages = ListUtils.copyOf(messages, "messages");
        fieldErrors = ListUtils.copyOf(fieldErrors, "fieldErrors");
    }

    /**
     * The messages of one field.
     *
     * @param field name of the field: a key of the Cloud {@code fields} object, or the {@code context} of Data Center
     *     errors
     * @param messages what is wrong with it; a copy that cannot be changed
     */
    public record FieldError(String field, List<String> messages) {

        public FieldError {
            requireNonNull(field, "field");
            messages = List.copyOf(requireNonNull(messages, "messages"));
        }
    }
}
