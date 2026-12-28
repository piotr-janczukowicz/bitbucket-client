package io.github.piotr_janczukowicz.bitbucket.client.internal;

import io.github.piotr_janczukowicz.http.HttpHeaderNames;
import java.util.Set;

/**
 * The headers in which Bitbucket accepts credentials. Exported only to the modules that build clients; it is not part
 * of the API.
 */
public final class BitbucketCredentialHeaders {

    /** {@code Authorization}. */
    public static final Set<String> NAMES = Set.of(HttpHeaderNames.AUTHORIZATION);

    private BitbucketCredentialHeaders() {
        throw new UnsupportedOperationException("Utility class");
    }
}
