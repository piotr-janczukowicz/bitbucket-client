package io.github.piotr_janczukowicz.test;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketCaller;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClientConfiguration;
import io.github.piotr_janczukowicz.bitbucket.client.internal.ClientStacks;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProvider;
import io.github.piotr_janczukowicz.http.client.authentication.AuthenticationProviders;
import io.github.piotr_janczukowicz.http.transport.HttpTransport;
import java.net.URI;

public final class TestClients {

    public static final URI CLOUD_BASE = TestHosts.CLOUD;

    public static final String TOKEN = "bb-token";

    public static final String USER_AGENT = "test-agent/1.0";

    private TestClients() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static AuthenticationProvider auth() {
        return AuthenticationProviders.bearer(TOKEN);
    }

    public static BitbucketClientConfiguration.Builder configurationBuilder(final URI baseUri) {
        return BitbucketClientConfiguration.builder().settings(s -> s.baseUri(baseUri));
    }

    public static BitbucketClientConfiguration configuration(final URI baseUri) {
        return configurationBuilder(baseUri).build();
    }

    public static BitbucketClient client(final HttpTransport transport) {
        return client(CLOUD_BASE, transport);
    }

    public static BitbucketClient client(final URI baseUri, final HttpTransport transport) {
        return client(transport, configuration(baseUri));
    }

    public static BitbucketClient client(
            final HttpTransport transport, final BitbucketClientConfiguration configuration) {
        return ClientStacks.assemble(
                        transport, auth(), USER_AGENT, configuration, (delegate, retry, detector) -> delegate)
                .build();
    }

    public static BitbucketCaller caller(final BitbucketClient client) {
        return BitbucketCaller.of(client);
    }

    public static BitbucketCaller caller(final URI baseUri, final HttpTransport transport) {
        return caller(client(baseUri, transport));
    }
}
