package academy.dealradar.config;

import java.net.URI;

public record ProviderConfig(String id, String url) {

    public ProviderConfig {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Provider ID must not be blank");
        }
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Provider URL must not be blank");
        }

        var uri = URI.create(url);

        if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalArgumentException("Provider URL must use HTTP or HTTPS");
        }

        if (uri.getHost() == null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("Invalid provider URL");
        }
    }
}
