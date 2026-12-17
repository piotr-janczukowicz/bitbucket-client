package io.github.piotr_janczukowicz.bitbucket.json;

import io.github.piotr_janczukowicz.bitbucket.client.internal.BitbucketErrorBody;
import io.github.piotr_janczukowicz.json.jackson.JsonMappers;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

final class BitbucketJsonMappers {

    private static final JsonMapper CLOUD = withErrorBody(JsonMappers.snakeCase());

    private static final JsonMapper DATA_CENTER = withErrorBody(JsonMappers.camelCase());

    private BitbucketJsonMappers() {
        throw new UnsupportedOperationException("Utility class");
    }

    static JsonMapper cloud() {
        return CLOUD;
    }

    static JsonMapper dataCenter() {
        return DATA_CENTER;
    }

    private static JsonMapper withErrorBody(final JsonMapper.Builder builder) {
        return builder.addModule(new SimpleModule("BitbucketCore")
                        .addDeserializer(BitbucketErrorBody.class, new BitbucketErrorBodyDeserializer()))
                .build();
    }
}
