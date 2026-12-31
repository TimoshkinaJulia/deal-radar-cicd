package academy.dealradar.mandatory.mr2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import academy.dealradar.client.ProviderClient;
import academy.dealradar.config.ProviderConfig;
import academy.dealradar.mock.MockPartnerServer;
import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import academy.dealradar.service.ProviderBatchService;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("MR2. Адаптеры форматов")
class AdapterTest {

    private static final String PRODUCT_ID = "headphones-x";

    private HttpServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = MockPartnerServer.start(0);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
        ((ExecutorService) server.getExecutor()).close();
    }

    @Test
    @DisplayName("Формат провайдера A превращается в Offer")
    void adapterAProducesOffer() throws IOException, InterruptedException {

        try (var client = new ProviderClient(Duration.ofSeconds(2), 0)) {

            var offers = client.fetchOffers(provider("provider-a", ""), PRODUCT_ID);

            var expected = new Offer(
                    PRODUCT_ID,
                    "provider-a",
                    "Наушники X (a)",
                    new Money(749_000L, "RUB"),
                    "https://partner-a.example/headphones-x",
                    true,
                    2);

            assertEquals(List.of(expected), offers);
        }
    }

    @Test
    @DisplayName("Формат провайдера B превращается в Offer")
    void adapterBProducesOffer() throws IOException, InterruptedException {

        try (var client = new ProviderClient(Duration.ofSeconds(2), 0)) {

            var offers = client.fetchOffers(provider("provider-b", ""), PRODUCT_ID);

            var expected = new Offer(
                    PRODUCT_ID,
                    "provider-b",
                    "Наушники X (b)",
                    new Money(739_000L, "RUB"),
                    "https://partner-b.example/headphones-x",
                    true,
                    5);

            assertEquals(List.of(expected), offers);
        }
    }

    @Test
    @DisplayName("Формат провайдера C превращается в Offer")
    void adapterCProducesOffer() throws IOException, InterruptedException {

        try (var client = new ProviderClient(Duration.ofSeconds(2), 0)) {

            var offers = client.fetchOffers(provider("provider-c", ""), PRODUCT_ID);

            var expected = new Offer(
                    PRODUCT_ID,
                    "provider-c",
                    "Наушники X (c)",
                    new Money(739_000L, "RUB"),
                    "https://partner-c.example/headphones-x",
                    true,
                    3);

            assertEquals(List.of(expected), offers);
        }
    }

    @Test
    @DisplayName("Битый JSON от провайдера не роняет программу")
    void invalidJsonDoesNotCrash() throws InterruptedException {

        try (var client = new ProviderClient(Duration.ofSeconds(2), 0)) {

            var service = new ProviderBatchService(client);

            var result = service.scan(
                    List.of(provider("provider-a", "?mode=invalid-json"), provider("provider-b", "")), PRODUCT_ID);

            assertEquals(1, result.offers().size());

            assertEquals("provider-b", result.offers().getFirst().providerId());

            assertEquals(List.of("provider-b"), result.successfulProviders());

            assertTrue(result.providerErrors().containsKey("provider-a"));
        }
    }

    private ProviderConfig provider(String id, String query) {
        return new ProviderConfig(
                id, "http://localhost:" + server.getAddress().getPort() + "/" + id + "/offers" + query);
    }
}
