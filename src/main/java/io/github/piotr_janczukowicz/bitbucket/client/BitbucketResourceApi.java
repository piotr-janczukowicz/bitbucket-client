package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPage;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequest;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.client.HttpResourceApi;
import io.github.piotr_janczukowicz.uri.PathTemplate;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Base of the generated Bitbucket API classes, one per resource. A subclass builds a call from a path template with
 * {@code get}, {@code post}, {@code put}, {@code patch} and {@code delete}, which encode each value as one path
 * segment, and sends it through {@link #caller}.
 */
public abstract class BitbucketResourceApi extends HttpResourceApi {

    private static final String PARAM_REQUEST = "request";
    private static final String PARAM_SPEC = "spec";

    protected final BitbucketCaller caller;

    /**
     * Creates the API over {@code caller} for the Bitbucket product {@code flavor} describes.
     *
     * @param caller the caller that sends this API's calls
     * @param flavor the product this API is written for
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code caller} sends to the other product
     */
    protected BitbucketResourceApi(final BitbucketCaller caller, final BitbucketFlavor flavor) {
        super(caller);
        requireNonNull(flavor, "flavor");
        if (caller.flavor() != flavor) {
            throw new IllegalArgumentException("this API is for Bitbucket " + BitbucketCaller.name(flavor)
                    + "; the client is configured for Bitbucket " + BitbucketCaller.name(caller.flavor()));
        }
        this.caller = caller;
    }

    /**
     * Requests the first page of a list.
     *
     * @param path template of the path of the list
     * @param query the query parameters of every page; it must not hold the page size parameter of the flavor
     * @param request the page request
     * @param spec what the list returns; it must be of the client's flavor
     * @param values the values of the path template, each encoded as one path segment
     * @return the first page; the others are requested when they are asked for
     * @param <T> type of an item
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code spec} is of another flavor than the client, or the request names a
     *     page size above the maximum of the list
     * @throws IOException if the request fails
     */
    protected final <T> BitbucketPage<T> list(
            final PathTemplate path,
            final Map<String, String> query,
            final BitbucketPageRequest request,
            final BitbucketListSpec<T> spec,
            final Object... values)
            throws IOException {
        requireNonNull(path, "path");
        requireNonNull(request, PARAM_REQUEST);
        requireNonNull(spec, PARAM_SPEC);
        return caller.list(get(path, values).withQuery(query), request, spec);
    }

    /**
     * Requests the first page of a list with headers of its own.
     *
     * @param path template of the path of the list
     * @param query the query parameters of every page; it must not hold the page size parameter of the flavor
     * @param request the page request
     * @param spec what the list returns; it must be of the client's flavor
     * @param overlayHeaders headers of every page request
     * @param values the values of the path template, each encoded as one path segment
     * @return the first page; the others are requested when they are asked for
     * @param <T> type of an item
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code spec} is of another flavor than the client, or the request names a
     *     page size above the maximum of the list
     * @throws IOException if the request fails
     */
    protected final <T> BitbucketPage<T> list(
            final PathTemplate path,
            final Map<String, String> query,
            final BitbucketPageRequest request,
            final BitbucketListSpec<T> spec,
            final HttpHeaders overlayHeaders,
            final Object... values)
            throws IOException {
        requireNonNull(path, "path");
        requireNonNull(request, PARAM_REQUEST);
        requireNonNull(spec, PARAM_SPEC);
        return caller.list(get(path, values).withQuery(query).withHeaders(overlayHeaders), request, spec);
    }

    /**
     * Requests the first page of a list whose query repeats a parameter.
     *
     * @param path template of the path of the list
     * @param query the query parameters of every page; it must not hold the page size parameter of the flavor
     * @param request the page request
     * @param spec what the list returns; it must be of the client's flavor
     * @param values the values of the path template, each encoded as one path segment
     * @return the first page; the others are requested when they are asked for
     * @param <T> type of an item
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code spec} is of another flavor than the client, or the request names a
     *     page size above the maximum of the list
     * @throws IOException if the request fails
     */
    protected final <T> BitbucketPage<T> listValues(
            final PathTemplate path,
            final Map<String, List<String>> query,
            final BitbucketPageRequest request,
            final BitbucketListSpec<T> spec,
            final Object... values)
            throws IOException {
        requireNonNull(path, "path");
        requireNonNull(request, PARAM_REQUEST);
        requireNonNull(spec, PARAM_SPEC);
        return caller.list(get(path, values).withQueryValues(query), request, spec);
    }
}
