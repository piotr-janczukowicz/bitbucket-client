package io.github.piotr_janczukowicz.bitbucket.pagination;

import io.github.piotr_janczukowicz.bitbucket.client.internal.BitbucketPageAccess;
import io.github.piotr_janczukowicz.pagination.AbstractPage;
import io.github.piotr_janczukowicz.pagination.PageWalk;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * One page of a list that Bitbucket hands out in pages, and the way to the next one. The next page is requested when it
 * is asked for, never earlier, so {@code stream().limit(n)} stops further requests.
 *
 * <p>On Bitbucket Cloud the walk follows the {@code next} link of each page exactly as Bitbucket sent it, and a page
 * without one is the last. On Bitbucket Data Center the walk asks for the same URI with {@code start} set to the
 * {@code nextPageStart} of the page until a page has {@code isLastPage} set; a page that leaves {@code isLastPage} out,
 * or names no {@code nextPageStart}, is the last as well. A Data Center administrator may cap the page size below the
 * requested {@code limit}; the walk still reads every item, in more requests. A 204 No Content answer is an empty last
 * page on both. The page limit of the client configuration ends the walk with an exception instead of stopping
 * silently.
 *
 * <p>A page is not thread-safe to advance, and it can only advance while it is the latest page of its walk.
 *
 * @param <T> type of an item
 */
public final class BitbucketPage<T> extends AbstractPage<T, BitbucketPage<T>> {

    static {
        BitbucketPageAccess.register(BitbucketPage::new);
    }

    /**
     * Describes a page.
     *
     * @param items the items of this page; copied
     * @param walk how to reach the next page
     * @param pageCount the number of this page in its walk, counted from one
     * @param totalCount the total number of items that Bitbucket reports, or {@code null} if it does not
     * @throws NullPointerException if {@code items} or {@code walk} is {@code null}
     * @throws IllegalArgumentException if {@code pageCount} is below one
     */
    BitbucketPage(
            final List<T> items,
            final PageWalk<BitbucketPage<T>> walk,
            final int pageCount,
            final @Nullable Integer totalCount) {
        super(items, totalCount, walk, pageCount);
    }

    @Override
    protected BitbucketPage<T> self() {
        return this;
    }
}
