package io.github.piotr_janczukowicz.bitbucket.client;

import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProvider;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProviders;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Credentials for Bitbucket's token types. All of them go in the {@code Authorization} header, never in the query
 * string, and none shows its secret in {@code toString}.
 *
 * <p>Bitbucket Cloud (<a href="https://developer.atlassian.com/cloud/bitbucket/rest/intro/#authentication">Cloud
 * authentication</a>) takes an API token with the Atlassian account email, {@link #apiToken(String, String)}; a
 * repository, project or workspace access token, {@link #accessToken(String)}; and an OAuth 2.0 access token,
 * {@link #oauth(Supplier, Predicate)}. App passwords are not supported. Bitbucket Data Center (<a
 * href="https://developer.atlassian.com/server/bitbucket/rest/">Data Center REST API</a>) takes an HTTP access token,
 * {@link #accessToken(String)}, and a username with its password, {@link #basic(String, String)}.
 */
public final class BitbucketAuthenticationProviders {

    private BitbucketAuthenticationProviders() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * A Bitbucket Cloud API token, sent with the email of the Atlassian account it belongs to.
     *
     * @param email the email of the Atlassian account; not blank and without {@code :}
     * @param token the API token
     * @return provider that always sends {@code Authorization: Basic} with the Base64 of {@code email:token}
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code email} is blank or contains {@code :}, or {@code token} is blank
     */
    public static AuthenticationProvider apiToken(final String email, final String token) {
        return AuthenticationProviders.basic(email, token);
    }

    /**
     * An access token: a repository, project or workspace access token of Bitbucket Cloud, or an HTTP access token of
     * Bitbucket Data Center.
     *
     * @param token the token
     * @return provider that always sends {@code Authorization: Bearer <token>}
     * @throws NullPointerException if {@code token} is {@code null}
     * @throws IllegalArgumentException if {@code token} is blank
     */
    public static AuthenticationProvider accessToken(final String token) {
        return AuthenticationProviders.bearer(token);
    }

    /**
     * An OAuth 2.0 access token of Bitbucket Cloud, which expires and is then refreshed by the caller. The token is
     * read from {@code tokens} for every request. After a 401 the client asks {@code canRenew} with the refused token
     * and, if it answers {@code true}, sends the request once more with the token {@code tokens} returns then.
     *
     * @param tokens supplies the current access token
     * @param canRenew receives the refused token; {@code true} once {@code tokens} returns a new one
     * @return provider that sends {@code Authorization: Bearer} with the token of {@code tokens}
     * @throws NullPointerException if an argument is {@code null}
     */
    public static AuthenticationProvider oauth(final Supplier<String> tokens, final Predicate<String> canRenew) {
        return AuthenticationProviders.bearer(tokens, canRenew);
    }

    /**
     * A Bitbucket Data Center username and password.
     *
     * @param user the username; not blank and without {@code :}
     * @param password the password
     * @return provider that always sends {@code Authorization: Basic} with the Base64 of {@code user:password}
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code user} is blank or contains {@code :}, or {@code password} is blank
     */
    public static AuthenticationProvider basic(final String user, final String password) {
        return AuthenticationProviders.basic(user, password);
    }
}
