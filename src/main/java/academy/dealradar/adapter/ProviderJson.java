package academy.dealradar.adapter;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;

final class ProviderJson {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT);

    private ProviderJson() {}

    static JsonNode readObject(String body) throws IOException {
        var node = MAPPER.readTree(body);

        if (node == null || !node.isObject()) {
            throw new IOException("Invalid provider response");
        }

        return node;
    }

    static <T> T toDto(JsonNode node, Class<T> type) throws IOException {
        var result = MAPPER.treeToValue(node, type);

        if (result == null) {
            throw new IOException("Provider response must not be null");
        }

        return result;
    }
}
