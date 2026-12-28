package io.github.piotr_janczukowicz.bitbucket.pagination;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

/** The kinds of page request that a list endpoint can accept. */
public enum BitbucketPageRequestKind {
    /** No page parameter: the server's defaults apply. */
    NONE,

    /** The first page, with a page size. */
    PAGE;

    /**
     * The kind of a request.
     *
     * @param request the request
     * @return its kind
     * @throws NullPointerException if {@code request} is {@code null}
     */
    public static BitbucketPageRequestKind of(final BitbucketPageRequest request) {
        requireNonNull(request, "request");
        return switch (request) {
            case final BitbucketNoneRequest ignored -> NONE;
            case final BitbucketPagedRequest ignored -> PAGE;
        };
    }
}
