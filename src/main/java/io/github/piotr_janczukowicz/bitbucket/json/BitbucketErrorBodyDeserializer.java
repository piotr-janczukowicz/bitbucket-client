package io.github.piotr_janczukowicz.bitbucket.json;

import io.github.piotr_janczukowicz.bitbucket.client.internal.BitbucketErrorBody;
import io.github.piotr_janczukowicz.bitbucket.client.internal.BitbucketErrorBody.FieldError;
import io.github.piotr_janczukowicz.json.jackson.internal.JsonNodes;
import io.github.piotr_janczukowicz.util.StringUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.deser.std.StdDeserializer;

/**
 * Reads the body of a Bitbucket error response, whose shape depends on the flavor: Cloud has an {@code error} object,
 * Data Center an {@code errors} array. Values of any other shape are left out, because an error body must never make
 * the error itself fail. A body that is not a JSON object is refused.
 */
final class BitbucketErrorBodyDeserializer extends StdDeserializer<BitbucketErrorBody> {

    private static final String MESSAGE = "message";
    private static final String CONTEXT = "context";

    BitbucketErrorBodyDeserializer() {
        super(BitbucketErrorBody.class);
    }

    @Override
    public BitbucketErrorBody deserialize(final JsonParser parser, final DeserializationContext context) {
        final JsonNode tree = context.readValue(parser, JsonNode.class);
        if (!tree.isObject()) {
            throw DatabindException.from(parser, "Bitbucket error body must be a JSON object");
        }
        final JsonNode error = tree.get("error");
        if (error != null && error.isObject()) {
            return cloud(error);
        }
        final JsonNode errors = tree.get("errors");
        if (errors != null && errors.isArray()) {
            return dataCenter(errors);
        }
        return new BitbucketErrorBody(List.of(), null, List.of());
    }

    private static BitbucketErrorBody cloud(final JsonNode error) {
        final String message = JsonNodes.text(error, MESSAGE);
        return new BitbucketErrorBody(
                message == null ? List.of() : List.of(message), JsonNodes.text(error, "detail"), cloudFields(error));
    }

    private static List<FieldError> cloudFields(final JsonNode error) {
        final JsonNode fields = error.get("fields");
        if (fields == null || !fields.isObject()) {
            return List.of();
        }
        return fields.properties().stream()
                .map(property -> new FieldError(property.getKey(), texts(property.getValue())))
                .filter(fieldError -> !fieldError.messages().isEmpty())
                .toList();
    }

    private static List<String> texts(final JsonNode value) {
        if (value.isString()) {
            return List.of(value.asString());
        }
        if (!value.isArray()) {
            return List.of();
        }
        final List<String> texts = new ArrayList<>();
        for (final JsonNode item : value) {
            if (item.isString()) {
                texts.add(item.asString());
            }
        }
        return texts;
    }

    private static BitbucketErrorBody dataCenter(final JsonNode errors) {
        final List<JsonNode> withMessage = StreamSupport.stream(errors.spliterator(), false)
                .filter(error -> error.isObject() && JsonNodes.text(error, MESSAGE) != null)
                .toList();
        final List<String> messages = withMessage.stream()
                .map(BitbucketErrorBodyDeserializer::messageOf)
                .toList();
        final List<FieldError> fieldErrors = withMessage.stream()
                .filter(error -> isContextNamed(JsonNodes.text(error, CONTEXT)))
                .collect(Collectors.groupingBy(
                        error -> Objects.requireNonNull(JsonNodes.text(error, CONTEXT)),
                        LinkedHashMap::new,
                        Collectors.mapping(BitbucketErrorBodyDeserializer::messageOf, Collectors.toList())))
                .entrySet()
                .stream()
                .map(entry -> new FieldError(entry.getKey(), entry.getValue()))
                .toList();
        return new BitbucketErrorBody(messages, null, fieldErrors);
    }

    private static boolean isContextNamed(final @Nullable String context) {
        return context != null && !StringUtils.isBlank(context);
    }

    private static String messageOf(final JsonNode error) {
        return Objects.requireNonNull(JsonNodes.text(error, MESSAGE));
    }
}
