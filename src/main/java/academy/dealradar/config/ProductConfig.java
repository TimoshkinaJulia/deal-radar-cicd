package academy.dealradar.config;

public record ProductConfig(String id, long targetPriceMinor) {

    public ProductConfig {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Product ID must not be blank");
        }
        if (targetPriceMinor < 0) {
            throw new IllegalArgumentException("Target price must be non-negative");
        }
    }
}
