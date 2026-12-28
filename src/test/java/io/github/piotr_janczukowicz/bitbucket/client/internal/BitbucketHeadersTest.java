package io.github.piotr_janczukowicz.bitbucket.client.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.lang.reflect.Constructor;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketHeadersTest {

    @Test
    void names_shouldBeTheDocumentedHeaders_whenRead() {
        assertSoftly(softly -> {
            softly.assertThat(BitbucketHeaders.RATE_LIMIT_LIMIT).isEqualTo("X-RateLimit-Limit");
            softly.assertThat(BitbucketHeaders.RATE_LIMIT_RESOURCE).isEqualTo("X-RateLimit-Resource");
            softly.assertThat(BitbucketHeaders.RATE_LIMIT_NEAR_LIMIT).isEqualTo("X-RateLimit-NearLimit");
            softly.assertThat(BitbucketHeaders.ATLASSIAN_TOKEN).isEqualTo("X-Atlassian-Token");
        });
    }

    @Test
    void constructor_shouldRejectInstantiation_whenCalledViaReflection() throws Exception {
        final Constructor<BitbucketHeaders> constructor = BitbucketHeaders.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }
}
