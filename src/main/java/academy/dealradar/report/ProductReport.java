package academy.dealradar.report;

import academy.dealradar.model.Alert;
import academy.dealradar.model.Offer;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public record ProductReport(
        String productId,
        List<Offer> offers,
        @Nullable Offer bestOffer,
        List<String> successfulProviders,
        Map<String, String> providerErrors,
        List<Alert> alerts) {

    public ProductReport {
        offers = List.copyOf(offers);
        successfulProviders = List.copyOf(successfulProviders);
        providerErrors = Map.copyOf(providerErrors);
        alerts = List.copyOf(alerts);
    }
}
