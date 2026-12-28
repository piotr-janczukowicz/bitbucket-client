package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class BitbucketApiBaseTest {

    @Test
    void of_shouldImplyCloud_whenTheHostIsApiBitbucketOrgInAnyCase() {
        final URI baseUri = URI.create("HTTPS://API.Bitbucket.org/2.0");

        final BitbucketApiBase base = BitbucketApiBase.of(baseUri, null);

        assertSoftly(softly -> {
            softly.assertThat(base.flavor()).isEqualTo(BitbucketFlavor.CLOUD);
            softly.assertThat(base.apiUri()).hasToString("https://api.bitbucket.org/2.0/");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://api.bitbucket.org", "https://api.bitbucket.org/"})
    void of_shouldAddTheVersionPath_whenACloudBaseHasNoPath(final String baseUri) {
        final BitbucketApiBase base = BitbucketApiBase.of(URI.create(baseUri), null);

        final URI apiUri = base.apiUri();

        assertThat(apiUri).hasToString("https://api.bitbucket.org/2.0/");
    }

    @Test
    void of_shouldKeepTheCloudPath_whenTheBaseHasOne() {
        final URI baseUri = URI.create("http://127.0.0.1:8080/proxy");

        final BitbucketApiBase base = BitbucketApiBase.of(baseUri, BitbucketFlavor.CLOUD);

        assertThat(base.apiUri()).hasToString("http://127.0.0.1:8080/proxy/");
    }

    @Test
    void of_shouldImplyDataCenter_whenTheHostIsAnyOther() {
        final URI baseUri = URI.create("https://bitbucket.example.test");

        final BitbucketApiBase base = BitbucketApiBase.of(baseUri, null);

        assertSoftly(softly -> {
            softly.assertThat(base.flavor()).isEqualTo(BitbucketFlavor.DATA_CENTER);
            softly.assertThat(base.apiUri()).hasToString("https://bitbucket.example.test/rest/");
        });
    }

    @Test
    void of_shouldKeepTheContextPath_whenADataCenterRootHasOne() {
        final URI baseUri = URI.create("https://example.test/bitbucket");

        final BitbucketApiBase base = BitbucketApiBase.of(baseUri, null);

        assertThat(base.apiUri()).hasToString("https://example.test/bitbucket/rest/");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.test/bitbucket/rest", "https://example.test/bitbucket/rest/"})
    void of_shouldNotRepeatRest_whenTheRootEndsInRest(final String baseUri) {
        final BitbucketApiBase base = BitbucketApiBase.of(URI.create(baseUri), null);

        final URI apiUri = base.apiUri();

        assertThat(apiUri).hasToString("https://example.test/bitbucket/rest/");
    }

    @Test
    void of_shouldUseTheGivenFlavor_whenTheHostImpliesTheOther() {
        final URI baseUri = URI.create("http://127.0.0.1:8080");

        final BitbucketApiBase base = BitbucketApiBase.of(baseUri, BitbucketFlavor.CLOUD);

        assertSoftly(softly -> {
            softly.assertThat(base.flavor()).isEqualTo(BitbucketFlavor.CLOUD);
            softly.assertThat(base.apiUri()).hasToString("http://127.0.0.1:8080/2.0/");
        });
    }

    @Test
    void of_shouldRefuseDataCenter_whenTheHostIsApiBitbucketOrg() {
        final URI baseUri = URI.create("https://api.bitbucket.org");

        final Throwable thrown = catchThrowable(() -> BitbucketApiBase.of(baseUri, BitbucketFlavor.DATA_CENTER));

        assertThat(thrown)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("api.bitbucket.org is Bitbucket Cloud: it cannot be a Data Center instance");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://bitbucket.org", "https://WWW.bitbucket.org/"})
    void of_shouldRefuseTheWebSite_whenTheHostIsBitbucketOrg(final String baseUri) {
        final URI uri = URI.create(baseUri);

        final Throwable thrown = catchThrowable(() -> BitbucketApiBase.of(uri, null));

        assertThat(thrown)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("https://api.bitbucket.org/2.0/");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "ftp://x.test/",
                "https://u:p@x.test/",
                "https://x.test/?a=1",
                "https://x.test/#f",
                "https://a_b.test/"
            })
    void of_shouldRefuseTheBaseUri_whenItIsNotAnHttpRoot(final String baseUri) {
        final URI uri = URI.create(baseUri);

        final Throwable thrown = catchThrowable(() -> BitbucketApiBase.of(uri, null));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void of_shouldRefuseNull_whenTheBaseUriIsNull() {
        final Throwable thrown = catchThrowable(() -> BitbucketApiBase.of(null, null));

        assertThat(thrown).isInstanceOf(NullPointerException.class);
    }
}
