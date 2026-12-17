package io.github.piotr_janczukowicz.bitbucket.pagination;

import org.jspecify.annotations.Nullable;

/** A request that sends no page parameter, so the server's defaults apply. */
record BitbucketNoneRequest() implements BitbucketPageRequest {

    @Override
    public @Nullable Integer pageSize() {
        return null;
    }
}
