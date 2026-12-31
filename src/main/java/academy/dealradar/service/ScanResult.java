package academy.dealradar.service;

import academy.dealradar.model.Offer;
import java.util.List;
import java.util.Map;

public record ScanResult(List<Offer> offers, List<String> successfulProviders, Map<String, String> providerErrors) {

    public ScanResult {
        offers = List.copyOf(offers);
        successfulProviders = List.copyOf(successfulProviders);
        providerErrors = Map.copyOf(providerErrors);
    }
}
