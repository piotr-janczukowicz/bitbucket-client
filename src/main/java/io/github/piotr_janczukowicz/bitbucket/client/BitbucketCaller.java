package io.github.piotr_janczukowicz.bitbucket.client;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.json.BitbucketJsonCodecs;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPage;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequest;
import io.github.piotr_janczukowicz.bitbucket.pagination.BitbucketPageRequestKind;
import io.github.piotr_janczukowicz.http.client.AbstractHttpCaller;
import io.github.piotr_janczukowicz.http.client.HttpCall;
import io.github.piotr_janczukowicz.json.JsonCodec;
import io.github.piotr_janczukowicz.pagination.internal.ListWalks;
import java.io.IOException;
import java.util.Set;

/**
 * Sends the calls of the generated Bitbucket APIs through a {@link BitbucketClient} and reads the JSON of the answers
 * with the codec of the client's flavor: {@link BitbucketJsonCodecs#cloud()} or
 * {@link BitbucketJsonCodecs#dataCenter()}. It has the methods of {@link AbstractHttpCaller}: {@code send},
 * {@code fetch}, {@code fetchOptional} and the rest.
 */
public final class BitbucketCaller extends AbstractHttpCaller {

    private final BitbucketClient client;
    private final JsonCodec jsonCodec;

    BitbucketCaller(final BitbucketClient client, final JsonCodec jsonCodec) {
        super(client, jsonCodec);
        this.client = client;
        this.jsonCodec = jsonCodec;
    }

    /**
     * A caller over {@code client} with the JSON codec of its flavor.
     *
     * @param client the client that sends the calls
     * @return the caller; it only holds the client and the codec, so create as many as needed
     * @throws NullPointerException if {@code client} is {@code null}
     */
    public static BitbucketCaller of(final BitbucketClient client) {
        requireNonNull(client, "client");
        final JsonCodec codec =
                switch (client.flavor()) {
                    case CLOUD -> BitbucketJsonCodecs.cloud();
                    case DATA_CENTER -> BitbucketJsonCodecs.dataCenter();
                };
        return new BitbucketCaller(client, codec);
    }

    /**
     * The flavor of the client this caller sends through.
     *
     * @return the flavor of the client
     */
    public BitbucketFlavor flavor() {
        return client.flavor();
    }

    /**
     * Requests the first page of a list and returns it with the way to the others. Every page is a plain {@code GET} of
     * the path, query and headers of {@code call}, so a call that asks for anything else is refused instead of being
     * sent as a different request.
     *
     * @param call the {@code GET} of the list, without a body; its query and headers apply to every page
     * @param request the page request
     * @param spec what the list returns; it must be of the client's flavor
     * @return the first page
     * @param <T> type of an item
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code spec} is of another flavor than the client, {@code call} is not a
     *     {@code GET} or has a body, the request names a page size above the maximum of the list, or the query already
     *     holds the page size parameter of the flavor; nothing is sent then
     * @throws IOException if a request fails
     */
    public <T> BitbucketPage<T> list(
            final HttpCall call, final BitbucketPageRequest request, final BitbucketListSpec<T> spec)
            throws IOException {
        requireNonNull(call, "call");
        requireNonNull(request, "request");
        requireNonNull(spec, "spec");
        final BitbucketFlavor flavor = flavor();
        if (spec.flavor() != flavor) {
            throw new IllegalArgumentException(
                    "a " + name(spec.flavor()) + " list cannot be read through a " + name(flavor) + " client");
        }
        return spec.firstPage(client, jsonCodec, client.pagination(), call, request);
    }

    /**
     * {@code call} with the page size parameter of {@code request}, under the name of the client's flavor:
     * {@code pagelen} on Bitbucket Cloud and {@code limit} on Bitbucket Data Center. It is for an endpoint that answers
     * one page and is not walked.
     *
     * @param call call to extend
     * @param request the page request
     * @param kinds the kinds of request the endpoint accepts besides one without parameters
     * @return new call
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the endpoint does not accept this kind of request, the request names a page
     *     size above 100, or the query already holds the page size parameter
     */
    public HttpCall pageParameters(
            final HttpCall call, final BitbucketPageRequest request, final Set<BitbucketPageRequestKind> kinds) {
        return ListWalks.pageParameters(
                call, request, BitbucketListQueries.of(client.flavor()), kinds, client.pagination());
    }

    static String name(final BitbucketFlavor flavor) {
        return switch (flavor) {
            case CLOUD -> "Cloud";
            case DATA_CENTER -> "Data Center";
        };
    }
}
