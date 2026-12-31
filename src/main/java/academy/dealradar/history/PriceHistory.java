package academy.dealradar.history;

import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class PriceHistory {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT);

    private final Path path;
    private final List<Entry> entries;
    private boolean dirty;

    public PriceHistory(Path path) throws IOException {
        this.path = path;
        this.entries = new ArrayList<>(load(path));
    }

    public Optional<Money> previousPrice(String productId, String currency) {

        for (int i = entries.size() - 1; i >= 0; i--) {
            var entry = entries.get(i);

            if (entry.productId().equals(productId) && entry.price().currency().equals(currency)) {

                return Optional.of(entry.price());
            }
        }

        return Optional.empty();
    }

    public void add(Offer offer, String generatedAt) {
        entries.add(new Entry(generatedAt, offer.productId(), offer.providerId(), offer.price()));

        dirty = true;
    }

    public void save() throws IOException {
        if (dirty) {
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), entries);
            dirty = false;
        }
    }

    private static List<Entry> load(Path path) throws IOException {
        if (Files.notExists(path)) {
            return List.of();
        }

        List<Entry> loaded = MAPPER.readValue(path.toFile(), new TypeReference<List<Entry>>() {});

        if (loaded == null) {
            throw new IOException("Некорректная история цен");
        }

        return List.copyOf(loaded);
    }

    public record Entry(String generatedAt, String productId, String providerId, Money price) {}
}
