package academy.dealradar.client;

import academy.dealradar.adapter.ProviderAAdapter;
import academy.dealradar.adapter.ProviderAdapter;
import academy.dealradar.adapter.ProviderBAdapter;
import academy.dealradar.adapter.ProviderCAdapter;
import academy.dealradar.config.ProviderConfig;
import academy.dealradar.model.Offer;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

public final class ProviderClient implements AutoCloseable {

    private static final int HTTP_OK = 200;
    private static final int HTTP_TOO_MANY_REQUESTS = 429;
    private static final int HTTP_SERVER_ERROR_MIN = 500;
    private static final int HTTP_SERVER_ERROR_MAX = 599;

    private final HttpClient httpClient;
    private final Duration timeout;
    private final int retryCount;

    private final Map<String, ProviderAdapter> adapters = Map.of(
            "provider-a", new ProviderAAdapter(),
            "provider-b", new ProviderBAdapter(),
            "provider-c", new ProviderCAdapter());

    public ProviderClient(Duration timeout, int retryCount) {
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("Timeout must be positive");
        }
        if (retryCount < 0) {
            throw new IllegalArgumentException("Retry count must be non-negative");
        }

        this.timeout = timeout;
        this.retryCount = retryCount;

        this.httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public List<Offer> fetchOffers(ProviderConfig provider, String productId) throws IOException, InterruptedException {

        var adapter = adapters.get(provider.id());

        if (adapter == null) {
            throw new IllegalArgumentException("Unknown provider: " + provider.id());
        }

        var request = HttpRequest.newBuilder()
                .uri(buildUri(provider, productId))
                .timeout(timeout)
                .header("Accept", "application/json")
                .GET()
                .build();

        var body = sendWithRetry(request);

        try {
            return adapter.adapt(body, productId, provider.id());
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid offer from provider", e);
        }
    }

    private String sendWithRetry(HttpRequest request) throws IOException, InterruptedException {

        int retriesLeft = retryCount;

        while (true) {
            HttpResponse<String> response;

            try {
                response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            } catch (HttpTimeoutException e) {
                throw new IOException("timeout: " + timeout.toMillis() + " ms", e);
            }

            int status = response.statusCode();

            if (status == HTTP_OK) {
                return response.body();
            }

            if (!isRetryable(status) || retriesLeft == 0) {
                throw new IOException("HTTP status: " + status);
            }

            retriesLeft--;
        }
    }

    private boolean isRetryable(int status) {
        return status == HTTP_TOO_MANY_REQUESTS || (status >= HTTP_SERVER_ERROR_MIN && status <= HTTP_SERVER_ERROR_MAX);
    }

    private URI buildUri(ProviderConfig provider, String productId) {
        var endpoint = URI.create(provider.url());

        var separator = endpoint.getRawQuery() == null ? "?" : "&";

        var encodedProduct = URLEncoder.encode(productId, StandardCharsets.UTF_8);

        return URI.create(provider.url() + separator + "product=" + encodedProduct);
    }

    @Override
    public void close() {
        httpClient.close();
    }
}
