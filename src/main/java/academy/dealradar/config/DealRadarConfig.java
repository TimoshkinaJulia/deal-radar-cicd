package academy.dealradar.config;

import java.util.List;

public record DealRadarConfig(
        long timeoutMs, int retryCount, String currency, List<ProviderConfig> providers, List<ProductConfig> products) {

    public DealRadarConfig {
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("Timeout must be positive");
        }
        if (retryCount < 0) {
            throw new IllegalArgumentException("Retry count must be non-negative");
        }
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency must not be blank");
        }
        if (providers == null || providers.isEmpty()) {
            throw new IllegalArgumentException("Providers must not be empty");
        }
        if (products == null || products.isEmpty()) {
            throw new IllegalArgumentException("Products must not be empty");
        }

        providers = List.copyOf(providers);
        products = List.copyOf(products);
    }
}
