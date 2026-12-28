package io.github.piotr_janczukowicz.bitbucket.pagination;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireAtLeast;

import org.jspecify.annotations.Nullable;

/**
 * A request for the first page with a page size. A page size below one is refused with an
 * {@link IllegalArgumentException}.
 *
 * @param pageSize the page size, or {@code null} to use the configured one
 */
record BitbucketPagedRequest(@Nullable Integer pageSize) implements BitbucketPageRequest {

    BitbucketPagedRequest {
        requireAtLeast(pageSize, 1, "pageSize");
    }
}
