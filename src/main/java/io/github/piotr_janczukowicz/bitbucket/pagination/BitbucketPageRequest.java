package io.github.piotr_janczukowicz.bitbucket.pagination;

import org.jspecify.annotations.Nullable;

/**
 * How big the pages of a list are, or that no page parameter is sent. Create one with {@link #byPage()},
 * {@link #byPage(int)} or {@link #none()}. A walk always starts at the first page and then follows what Bitbucket names
 * as the next one; a caller that resumes elsewhere sets the endpoint's own {@code page} or {@code start} query
 * parameter.
 */
public sealed interface BitbucketPageRequest permits BitbucketNoneRequest, BitbucketPagedRequest {

    /**
     * The page size that this request asks for.
     *
     * @return the size, or {@code null} to use the configured page size
     */
    @Nullable Integer pageSize();

    /**
     * The first page, with the configured page size.
     *
     * @return the request
     */
    static BitbucketPageRequest byPage() {
        return new BitbucketPagedRequest(null);
    }

    /**
     * The first page, with pages of {@code pageSize} items.
     *
     * @param pageSize the page size; Bitbucket accepts at most 100, and a Data Center administrator may set a lower cap
     * @return the request
     * @throws IllegalArgumentException if {@code pageSize} is below one
     */
    static BitbucketPageRequest byPage(final int pageSize) {
        return new BitbucketPagedRequest(pageSize);
    }

    /**
     * No page parameter at all: the server's default page size. The configured page size is not sent either, so the
     * query may carry its own {@code pagelen} or {@code limit}.
     *
     * @return the request
     */
    static BitbucketPageRequest none() {
        return new BitbucketNoneRequest();
    }
}
