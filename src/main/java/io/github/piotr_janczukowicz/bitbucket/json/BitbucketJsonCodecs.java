package io.github.piotr_janczukowicz.bitbucket.json;

import io.github.piotr_janczukowicz.json.JsonCodec;
import io.github.piotr_janczukowicz.json.jackson.JacksonJsonCodec;

/** The JSON codecs of the Bitbucket client, one for each flavor. */
public final class BitbucketJsonCodecs {

    private static final JsonCodec CLOUD = new JacksonJsonCodec(BitbucketJsonMappers.cloud());

    private static final JsonCodec DATA_CENTER = new JacksonJsonCodec(BitbucketJsonMappers.dataCenter());

    private BitbucketJsonCodecs() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * The shared codec of Bitbucket Cloud: the {@link io.github.piotr_janczukowicz.json.jackson.JsonMappers#snakeCase()
     * snake_case mapper} of the common core, with the reader of Bitbucket's error body added.
     *
     * @return the shared, thread-safe codec; the same instance on every call
     */
    public static JsonCodec cloud() {
        return CLOUD;
    }

    /**
     * The shared codec of Bitbucket Data Center: the
     * {@link io.github.piotr_janczukowicz.json.jackson.JsonMappers#camelCase() camelCase mapper} of the common core,
     * with the reader of Bitbucket's error body added.
     *
     * @return the shared, thread-safe codec; the same instance on every call
     */
    public static JsonCodec dataCenter() {
        return DATA_CENTER;
    }
}
