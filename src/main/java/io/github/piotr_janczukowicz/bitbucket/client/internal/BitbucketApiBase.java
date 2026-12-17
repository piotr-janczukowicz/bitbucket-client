package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.http.client.internal.HttpOriginGuard;
import io.github.piotr_janczukowicz.http.uri.HttpUris;
import java.net.URI;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * Where the REST API of a Bitbucket service lives. The root of Bitbucket Cloud is
 * {@code https://api.bitbucket.org/2.0/} (<a href="https://developer.atlassian.com/cloud/bitbucket/rest/intro/">Cloud
 * REST API</a>); a base URI without a path gets {@code /2.0}, and one with a path keeps it. The root of Bitbucket Data
 * Center is the instance root, its context path kept, followed by {@code /rest} (<a
 * href="https://developer.atlassian.com/server/bitbucket/rest/">Data Center REST API</a>); a base URI that already ends
 * in {@code /rest} is not extended again.
 *
 * <p>{@link #of(URI, BitbucketFlavor)} refuses a base that is not an absolute {@code http} or {@code https} URI with a
 * host that Java can parse (a name with an underscore is not one), or that carries user info, a query or a fragment,
 * with an {@link IllegalArgumentException} that names the URI without them; {@code null} is a
 * {@link NullPointerException}. It also refuses the web hosts {@code bitbucket.org} and {@code www.bitbucket.org}, and
 * the Data Center flavor on {@code api.bitbucket.org}.
 */
// S1075: these paths are fixed parts of Bitbucket's API, not deployment settings.
@SuppressWarnings("java:S1075")
public final class BitbucketApiBase {

    private static final String CLOUD_API_HOST = "api.bitbucket.org";
    private static final String CLOUD_VERSION_PATH = "/2.0";
    private static final String DATA_CENTER_REST_PATH = "/rest";

    private final URI uri;
    private final BitbucketFlavor flavor;

    private BitbucketApiBase(final URI uri, final BitbucketFlavor flavor) {
        this.uri = uri;
        this.flavor = flavor;
    }

    /**
     * Creates the base of a Bitbucket service.
     *
     * @param baseUri root URI of the service
     * @param flavor the kind of service; {@code null} to take the one the host implies: {@link BitbucketFlavor#CLOUD}
     *     for {@code api.bitbucket.org} in any case, {@link BitbucketFlavor#DATA_CENTER} for any other host
     * @return the base
     * @throws NullPointerException if {@code baseUri} is {@code null}
     * @throws IllegalArgumentException if {@code baseUri} is not an acceptable root, see {@link BitbucketApiBase}; if
     *     its host is {@code bitbucket.org} or {@code www.bitbucket.org}; or if {@code flavor} is
     *     {@link BitbucketFlavor#DATA_CENTER} and the host is {@code api.bitbucket.org}
     */
    public static BitbucketApiBase of(final URI baseUri, final @Nullable BitbucketFlavor flavor) {
        final URI root = HttpUris.withTrailingSlash(requireNonNull(baseUri, "baseUri"), "baseUri");
        final String host = root.getHost().toLowerCase(Locale.ROOT);
        if ("bitbucket.org".equals(host) || "www.bitbucket.org".equals(host)) {
            throw new IllegalArgumentException("baseUri " + HttpUris.describeSafe(root)
                    + " is the web site of Bitbucket Cloud; its REST API is https://api.bitbucket.org/2.0/");
        }
        final boolean cloudHost = CLOUD_API_HOST.equals(host);
        if (flavor == BitbucketFlavor.DATA_CENTER && cloudHost) {
            throw new IllegalArgumentException(
                    "api.bitbucket.org is Bitbucket Cloud: it cannot be a Data Center instance");
        }
        final BitbucketFlavor effective =
                flavor != null ? flavor : cloudHost ? BitbucketFlavor.CLOUD : BitbucketFlavor.DATA_CENTER;
        return new BitbucketApiBase(root, effective);
    }

    /**
     * The flavor of the service.
     *
     * @return the flavor given to {@link #of(URI, BitbucketFlavor)}, else the one the host implies
     */
    BitbucketFlavor flavor() {
        return flavor;
    }

    /**
     * The URI that request paths are resolved against.
     *
     * @return the API root, with a trailing slash, as described in {@link BitbucketApiBase}
     */
    URI apiUri() {
        final String path = withoutTrailingSlashes(uri.getRawPath());
        final String apiPath =
                switch (flavor) {
                    case CLOUD -> path.isEmpty() ? CLOUD_VERSION_PATH : path;
                    case DATA_CENTER -> path.endsWith(DATA_CENTER_REST_PATH) ? path : path + DATA_CENTER_REST_PATH;
                };
        return URI.create(uri.getScheme() + "://" + uri.getRawAuthority() + apiPath + "/");
    }

    /**
     * The origin guard of a client of this service: it accepts only targets below {@link #apiUri()}.
     *
     * @return the guard
     */
    HttpOriginGuard originGuard() {
        return new HttpOriginGuard(apiUri());
    }

    private static String withoutTrailingSlashes(final String path) {
        int end = path.length();
        while (end > 0 && path.charAt(end - 1) == '/') {
            end--;
        }
        return path.substring(0, end);
    }
}
