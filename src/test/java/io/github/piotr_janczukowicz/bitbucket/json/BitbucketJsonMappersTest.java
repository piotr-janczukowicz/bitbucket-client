package io.github.piotr_janczukowicz.bitbucket.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.internal.BitbucketErrorBody;
import io.github.piotr_janczukowicz.bitbucket.client.internal.BitbucketErrorBody.FieldError;
import io.github.piotr_janczukowicz.test.model.TestRepository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.json.JsonMapper;

@UnitTest
class BitbucketJsonMappersTest {

    @Test
    void cloud_shouldReadTheErrorBody_whenTheBodyIsACloudError() throws IOException {
        final String json = fixture("cloud-error-fields.json");

        final BitbucketErrorBody body = BitbucketJsonMappers.cloud().readValue(json, BitbucketErrorBody.class);

        assertSoftly(softly -> {
            softly.assertThat(body.messages()).containsExactly("Bad request");
            softly.assertThat(body.detail()).isNull();
            softly.assertThat(body.fieldErrors())
                    .containsExactly(
                            new FieldError("name", List.of("is required", "is too short")),
                            new FieldError("scm", List.of("must be git or hg")));
        });
    }

    @Test
    void cloud_shouldReadTheDetail_whenTheErrorHasOne() throws IOException {
        final String json = fixture("cloud-error-detail.json");

        final BitbucketErrorBody body = BitbucketJsonMappers.cloud().readValue(json, BitbucketErrorBody.class);

        assertSoftly(softly -> {
            softly.assertThat(body.messages()).containsExactly("Repository not found");
            softly.assertThat(body.detail()).isEqualTo("There is no repository named r");
        });
    }

    @Test
    void dataCenter_shouldReadTheErrorBody_whenTheBodyIsADataCenterError() throws IOException {
        final String json = fixture("data-center-errors.json");

        final BitbucketErrorBody body = BitbucketJsonMappers.dataCenter().readValue(json, BitbucketErrorBody.class);

        assertSoftly(softly -> {
            softly.assertThat(body.messages()).containsExactly("a", "b");
            softly.assertThat(body.fieldErrors()).isEmpty();
        });
    }

    @Test
    void dataCenter_shouldGroupFieldErrorsByContext_whenErrorsNameOne() throws IOException {
        final String json = fixture("data-center-error-context.json");

        final BitbucketErrorBody body = BitbucketJsonMappers.dataCenter().readValue(json, BitbucketErrorBody.class);

        assertSoftly(softly -> {
            softly.assertThat(body.messages()).containsExactly("is required", "general", "is too short");
            softly.assertThat(body.fieldErrors())
                    .containsExactly(new FieldError("name", List.of("is required", "is too short")));
        });
    }

    @Test
    void cloud_shouldReadAOneStringField_whenAFieldHasNoArray() {
        final String json = "{\"error\":{\"fields\":{\"name\":\"required\"}}}";

        final BitbucketErrorBody body = BitbucketJsonMappers.cloud().readValue(json, BitbucketErrorBody.class);

        assertThat(body.fieldErrors()).containsExactly(new FieldError("name", List.of("required")));
    }

    @Test
    void cloud_shouldLeaveOutValuesOfOtherShapes_whenTheBodyHasThem() {
        final String json = "{\"error\":{\"message\":5,\"fields\":{\"a\":[1,{\"x\":1}]}}}";

        final BitbucketErrorBody body = BitbucketJsonMappers.cloud().readValue(json, BitbucketErrorBody.class);

        assertSoftly(softly -> {
            softly.assertThat(body.messages()).isEmpty();
            softly.assertThat(body.fieldErrors()).isEmpty();
        });
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"error\":{\"message\":\"m\",\"fields\":[1]}}",
                "{\"error\":{\"message\":\"m\",\"fields\":{\"a\":5}}}"
            })
    void cloud_shouldLeaveOutTheFields_whenTheyHaveAnotherShape(final String json) {
        final BitbucketErrorBody body = BitbucketJsonMappers.cloud().readValue(json, BitbucketErrorBody.class);

        assertSoftly(softly -> {
            softly.assertThat(body.messages()).containsExactly("m");
            softly.assertThat(body.fieldErrors()).isEmpty();
        });
    }

    @Test
    void cloud_shouldReadAnEmptyBody_whenNeitherErrorNorErrorsHasItsShape() {
        final String json = "{\"error\":\"x\",\"errors\":{\"message\":\"y\"}}";

        final BitbucketErrorBody body = BitbucketJsonMappers.cloud().readValue(json, BitbucketErrorBody.class);

        assertThat(body).isEqualTo(new BitbucketErrorBody(List.of(), null, List.of()));
    }

    @Test
    void cloud_shouldRefuseTheBody_whenItIsNotAJsonObject() {
        final JsonMapper mapper = BitbucketJsonMappers.cloud();

        final Throwable thrown = catchThrowable(() -> mapper.readValue("[1]", BitbucketErrorBody.class));

        assertThat(thrown).isInstanceOf(DatabindException.class).hasMessageContaining("must be a JSON object");
    }

    @Test
    void dataCenter_shouldLeaveOutEntriesWithoutAMessageAndBlankContexts_whenTheArrayHasThem() {
        final String json = "{\"errors\":[\"x\",{\"context\":\"a\"},{\"context\":\" \",\"message\":\"m\"}]}";

        final BitbucketErrorBody body = BitbucketJsonMappers.dataCenter().readValue(json, BitbucketErrorBody.class);

        assertSoftly(softly -> {
            softly.assertThat(body.messages()).containsExactly("m");
            softly.assertThat(body.fieldErrors()).isEmpty();
        });
    }

    @Test
    void cloud_shouldReadSnakeCaseNames_whenARecordIsDecoded() {
        final String json = "{\"full_name\":\"a\"}";

        final TestRepository repository = BitbucketJsonMappers.cloud().readValue(json, TestRepository.class);

        assertThat(repository.fullName()).isEqualTo("a");
    }

    @Test
    void dataCenter_shouldReadCamelCaseNames_whenARecordIsDecoded() {
        final String json = "{\"fullName\":\"a\"}";

        final TestRepository repository = BitbucketJsonMappers.dataCenter().readValue(json, TestRepository.class);

        assertThat(repository.fullName()).isEqualTo("a");
    }

    @Test
    void constructor_shouldRejectInstantiation_whenCalledViaReflection() throws Exception {
        final Constructor<BitbucketJsonMappers> constructor = BitbucketJsonMappers.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    private static String fixture(final String name) throws IOException {
        try (InputStream stream = BitbucketJsonMappersTest.class.getResourceAsStream(name)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
