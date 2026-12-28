package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.http.HttpMethod;
import io.github.piotr_janczukowicz.http.client.HttpOriginViolationException;
import io.github.piotr_janczukowicz.http.client.internal.HttpOriginGuard;
import io.github.piotr_janczukowicz.http.uri.ParsedUrl;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.net.URI;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketApiBaseOriginGuardTest {

    @Test
    void originGuard_shouldAcceptAPathBelowTheApiRoot_whenTheFlavorIsDataCenter() {
        final HttpOriginGuard guard = BitbucketApiBase.of(URI.create("https://host.example.test/bitbucket"), null)
                .originGuard();
        final ParsedUrl url = ParsedUrl.of(URI.create("https://host.example.test/bitbucket/rest/api/1.0/projects"));

        final ParsedUrl allowed = guard.requireTarget(HttpMethod.GET, url);

        assertThat(allowed).isSameAs(url);
    }

    @Test
    void originGuard_shouldRefuseAPathOutsideRest_whenTheFlavorIsDataCenter() {
        final HttpOriginGuard guard = BitbucketApiBase.of(URI.create("https://host.example.test/bitbucket"), null)
                .originGuard();
        final ParsedUrl url = ParsedUrl.of(URI.create("https://host.example.test/bitbucket/plugins/servlet/x"));

        final Throwable thrown = catchThrowable(() -> guard.requireTarget(HttpMethod.GET, url));

        assertThat(thrown).isInstanceOf(HttpOriginViolationException.class);
    }

    @Test
    void originGuard_shouldRefuseAnotherHost_whenTheFlavorIsCloud() {
        final HttpOriginGuard guard = BitbucketApiBase.of(
                        URI.create("https://api.bitbucket.org"), BitbucketFlavor.CLOUD)
                .originGuard();
        final ParsedUrl url = ParsedUrl.of(URI.create("https://evil.example.test/2.0/repositories"));

        final Throwable thrown = catchThrowable(() -> guard.requireTarget(HttpMethod.GET, url));

        assertThat(thrown).isInstanceOf(HttpOriginViolationException.class);
    }
}
