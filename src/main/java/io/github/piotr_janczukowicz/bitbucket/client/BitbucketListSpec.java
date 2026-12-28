package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.internal.BitbucketPageAccess;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPage;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequest;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequestKind;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.http.client.HttpClientExecutor;
import io.github.piotr_janczukowicz.json.JsonCodec;
import io.github.piotr_janczukowicz.json.JsonType;
import io.github.piotr_janczukowicz.pagination.PageWalk;
import io.github.piotr_janczukowicz.pagination.PaginationConfiguration;
import io.github.piotr_janczukowicz.pagination.internal.ListShape;
import io.github.piotr_janczukowicz.pagination.internal.ListWalks;
import io.github.piotr_janczukowicz.pagination.internal.NextPage;
import io.github.piotr_janczukowicz.pagination.internal.NextPages;
import io.github.piotr_janczukowicz.pagination.internal.PageBody;
import io.github.piotr_janczukowicz.pagination.internal.PageDecoder;
import io.github.piotr_janczukowicz.util.ListUtils;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * What one list endpoint returns: the flavor it belongs to, the JSON object of a page and where in it the items and the
 * way to the next page are, and up to which page size it is asked for. Every list accepts a request for the first page
 * with a page size and a request without page parameters.
 *
 * <p>A Bitbucket Cloud list follows the {@code next} link of each page exactly as Bitbucket sent it and never builds a
 * URL of its own; a page without one is the last. A Bitbucket Data Center list asks for the URI of the page just read
 * with {@code start} set to the {@code nextPageStart} of that page, every other parameter kept, until a page has
 * {@code isLastPage} set; a page that leaves {@code isLastPage} out, or names no {@code nextPageStart}, is the last as
 * well. A Data Center administrator may cap the page size below the requested {@code limit}; that only costs more
 * requests. A 204 No Content answer is an empty last page on both. Pages are requested when they are asked for, every
 * one with the headers of the first, and the page limit of the client configuration ends a walk with an exception.
 *
 * @param <T> type of an item
 */
public final class BitbucketListSpec<T> {

    private static final String START_PARAM = "start";
    private static final PageMarks LAST = new PageMarks(null, true, null);

    private final BitbucketFlavor flavor;
    private final ListShape<BitbucketPageRequestKind, T, PageMarks> shape;
    private final NextPage<PageBody<T, PageMarks>> next;

    private BitbucketListSpec(
            final BitbucketFlavor flavor,
            final ListShape<BitbucketPageRequestKind, T, PageMarks> shape,
            final NextPage<PageBody<T, PageMarks>> next) {
        this.flavor = flavor;
        this.shape = shape;
        this.next = next;
    }

    /**
     * A Bitbucket Cloud list: each page is a JSON object that holds the items, the link to the next page and, on some
     * endpoints, the total number of items.
     *
     * @param wrapperType the type of the JSON object of a page
     * @param items takes the items out of the object; {@code null} stands for an empty list
     * @param next takes the link to the next page out of the object; {@code null} marks the last page
     * @param size takes the total number of items out of the object, or {@code null} if the list reports none; it may
     *     return {@code null} when a page leaves the total out
     * @return the spec
     * @param <T> type of an item
     * @param <W> type of the object
     * @throws NullPointerException if {@code wrapperType}, {@code items} or {@code next} is {@code null}
     */
    // A page may leave the total out, so the extractor returns null; ToIntFunction cannot express that.
    @SuppressWarnings("java:S4276")
    public static <T, W> BitbucketListSpec<T> cloud(
            final JsonType<W> wrapperType,
            final Function<W, @Nullable List<T>> items,
            final Function<W, @Nullable String> next,
            final @Nullable Function<W, @Nullable Integer> size) {
        requireNonNull(wrapperType, "wrapperType");
        requireNonNull(items, "items");
        requireNonNull(next, "next");
        final PageDecoder<T, PageMarks> decoder = (response, codec) -> {
            final W wrapper = codec.decode(response.requireBodyBytes(), wrapperType);
            final Integer total = size == null ? null : size.apply(wrapper);
            return new PageBody<>(
                    ListUtils.orEmpty(items.apply(wrapper)), total, new PageMarks(next.apply(wrapper), true, null));
        };
        final NextPage<PageBody<T, PageMarks>> rule = NextPages.bodyLink(BitbucketListSpec::nextLink);
        return new BitbucketListSpec<>(BitbucketFlavor.CLOUD, shape(decoder), rule);
    }

    /**
     * A Bitbucket Data Center list: each page is a JSON object that holds the items, whether it is the last page and
     * the offset of the next one. A page reports no total.
     *
     * @param wrapperType the type of the JSON object of a page
     * @param items takes the items out of the object; {@code null} stands for an empty list
     * @param isLastPage takes {@code isLastPage} out of the object; anything but {@code false} marks the last page
     * @param nextPageStart takes {@code nextPageStart} out of the object; {@code null} marks the last page
     * @return the spec
     * @param <T> type of an item
     * @param <W> type of the object
     * @throws NullPointerException if an argument is {@code null}
     */
    public static <T, W> BitbucketListSpec<T> dataCenter(
            final JsonType<W> wrapperType,
            final Function<W, @Nullable List<T>> items,
            final Function<W, @Nullable Boolean> isLastPage,
            final Function<W, @Nullable Integer> nextPageStart) {
        requireNonNull(wrapperType, "wrapperType");
        requireNonNull(items, "items");
        requireNonNull(isLastPage, "isLastPage");
        requireNonNull(nextPageStart, "nextPageStart");
        final PageDecoder<T, PageMarks> decoder = (response, codec) -> {
            final W wrapper = codec.decode(response.requireBodyBytes(), wrapperType);
            final boolean lastPage = !Boolean.FALSE.equals(isLastPage.apply(wrapper));
            return new PageBody<>(
                    ListUtils.orEmpty(items.apply(wrapper)),
                    null,
                    new PageMarks(null, lastPage, nextPageStart.apply(wrapper)));
        };
        final NextPage<PageBody<T, PageMarks>> rule =
                NextPages.bodyOffset(BitbucketListSpec::isLastPage, BitbucketListSpec::nextOffset, START_PARAM);
        return new BitbucketListSpec<>(BitbucketFlavor.DATA_CENTER, shape(decoder), rule);
    }

    /**
     * Copy that never sends a page size and refuses a request that names one.
     *
     * @return the spec
     */
    public BitbucketListSpec<T> withoutPerPage() {
        return new BitbucketListSpec<>(flavor, shape.withoutPerPage(), next);
    }

    /**
     * Copy with a lower limit of the page size, for an endpoint that documents one.
     *
     * @param maxPerPage the largest page size the endpoint accepts
     * @return the spec
     * @throws IllegalArgumentException if {@code maxPerPage} is outside
     *     {@code 1..}{@value PaginationConfiguration#MAX_PER_PAGE}
     */
    public BitbucketListSpec<T> withMaxPerPage(final int maxPerPage) {
        return new BitbucketListSpec<>(flavor, shape.withMaxPerPage(maxPerPage), next);
    }

    /**
     * The flavor whose clients can read this list.
     *
     * @return the flavor
     */
    BitbucketFlavor flavor() {
        return flavor;
    }

    /**
     * Requests the first page of a list and so starts a walk. The other pages are requested as they are asked for.
     *
     * @param executor sends the requests, with the credentials of the client
     * @param codec reads the body of each page
     * @param pagination the page size and the limit of pages
     * @param call the {@code GET} of the list, without a body; its query and headers apply to every page
     * @param request the page request
     * @return the first page
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code call} has no API path (checked first), is not a {@code GET} or has a
     *     body; otherwise if the request names a page size and the list takes none, the request names a page size above
     *     the maximum of the list, or the query already holds a parameter that the request sets
     * @throws IOException if a request fails
     */
    BitbucketPage<T> firstPage(
            final HttpClientExecutor executor,
            final JsonCodec codec,
            final PaginationConfiguration pagination,
            final HttpCall call,
            final BitbucketPageRequest request)
            throws IOException {
        return ListWalks.start(
                executor, codec, pagination, call, request, BitbucketListQueries.of(flavor), shape, next, this::page);
    }

    private BitbucketPage<T> page(
            final PageBody<T, PageMarks> body, final PageWalk<BitbucketPage<T>> walk, final int pageCount) {
        return BitbucketPageAccess.list(body.items(), walk, pageCount, body.totalCount());
    }

    private static <T> ListShape<BitbucketPageRequestKind, T, PageMarks> shape(
            final PageDecoder<T, PageMarks> decoder) {
        return ListShape.of(
                BitbucketPageRequestKind.NONE,
                Set.of(BitbucketPageRequestKind.PAGE),
                decoder,
                PaginationConfiguration.MAX_PER_PAGE);
    }

    private static <T> @Nullable URI nextLink(final PageBody<T, PageMarks> body) {
        final String link = marks(body).next();
        return link == null ? null : URI.create(link);
    }

    private static <T> boolean isLastPage(final PageBody<T, PageMarks> body) {
        return marks(body).lastPage();
    }

    private static <T> OptionalInt nextOffset(final PageBody<T, PageMarks> body) {
        final Integer start = marks(body).nextPageStart();
        return start == null ? OptionalInt.empty() : OptionalInt.of(start);
    }

    private static <T> PageMarks marks(final PageBody<T, PageMarks> body) {
        final PageMarks marks = body.detail();
        return marks == null ? LAST : marks;
    }

    /**
     * Where a page says the walk goes next.
     *
     * @param next the link to the next Cloud page, or {@code null} if there is none
     * @param lastPage whether a Data Center page is the last one
     * @param nextPageStart the offset of the next Data Center page, or {@code null} if there is none
     */
    private record PageMarks(
            @Nullable String next,
            boolean lastPage,
            @Nullable Integer nextPageStart) {}
}
