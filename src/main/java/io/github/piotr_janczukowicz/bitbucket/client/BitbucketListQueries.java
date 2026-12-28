package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequest;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequestKind;
import io.github.piotr_janczukowicz.pagination.internal.PageRequestBinding;
import java.util.Map;
import java.util.OptionalInt;

/**
 * How a Bitbucket page request becomes a page kind and the query parameters of a list call. A request names only the
 * page size, sent as {@code pagelen} on Bitbucket Cloud and as {@code limit} on Bitbucket Data Center; the first page
 * needs no parameter of its own.
 */
enum BitbucketListQueries implements PageRequestBinding<BitbucketPageRequest, BitbucketPageRequestKind> {
    CLOUD("pagelen"),
    DATA_CENTER("limit");

    private final String pageSizeParameter;

    BitbucketListQueries(final String pageSizeParameter) {
        this.pageSizeParameter = pageSizeParameter;
    }

    @Override
    public BitbucketPageRequestKind none() {
        return BitbucketPageRequestKind.NONE;
    }

    @Override
    public BitbucketPageRequestKind kindOf(final BitbucketPageRequest request) {
        return BitbucketPageRequestKind.of(request);
    }

    @Override
    public OptionalInt pageSize(final BitbucketPageRequest request) {
        final Integer size = request.pageSize();
        return size == null ? OptionalInt.empty() : OptionalInt.of(size);
    }

    @Override
    public void addQuery(final BitbucketPageRequest request, final Map<String, String> query) {
        // A request names only its page size, which the walk sends under pageSizeParameter().
    }

    @Override
    public int firstPage(final BitbucketPageRequest request) {
        return 1;
    }

    @Override
    public String pageSizeParameter() {
        return pageSizeParameter;
    }

    /**
     * The binding of a flavor.
     *
     * @param flavor the flavor of the client
     * @return the binding
     * @throws NullPointerException if {@code flavor} is {@code null}
     */
    static BitbucketListQueries of(final BitbucketFlavor flavor) {
        return switch (requireNonNull(flavor, "flavor")) {
            case CLOUD -> CLOUD;
            case DATA_CENTER -> DATA_CENTER;
        };
    }
}
