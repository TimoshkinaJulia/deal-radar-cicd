package academy.dealradar.mandatory.mr2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import academy.dealradar.client.ProviderClient;
import academy.dealradar.config.ProviderConfig;
import academy.dealradar.mock.MockPartnerServer;
import academy.dealradar.service.ProviderBatchService;
import academy.dealradar.support.CliRunner;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("MR2. Устойчивость")
class ResilienceTest {

    private static final String PRODUCT_ID = "headphones-x";

    private static final String RESPONSE_A = """
            {
              "title": "Наушники X (a)",
              "price": 749000,
              "currency": "RUB",
              "deliveryDays": 2,
              "inStock": true,
              "link": "https://partner-a.example/headphones-x"
            }
            """;

    private static final String RESPONSE_B = """
            {
              "items": [
                {
                  "name": "Наушники X (b)",
                  "cost": {
                    "amount": 739000,
                    "currencyCode": "RUB"
                  },
                  "shipping": {
                    "days": 5
                  },
                  "available": true,
                  "url": "https://partner-b.example/headphones-x"
                }
              ]
            }
            """;

    private static final String RESPONSE_C = """
            {
              "offers": [
                {
                  "caption": "Наушники X (c)",
                  "price_rub_minor": 739000,
                  "in_stock": true,
                  "delivery_days": 3,
                  "deeplink": "https://partner-c.example/headphones-x"
                }
              ]
            }
            """;

    private HttpServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = MockPartnerServer.start(0);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
            ((ExecutorService) server.getExecutor()).close();
        }
    }

    @Test
    @DisplayName("Долгий ответ обрывается по timeout, остальные провайдеры обработаны")
    void slowProviderIsTimedOut() throws InterruptedException {

        try (var client = new ProviderClient(Duration.ofSeconds(2), 0)) {

            var service = new ProviderBatchService(client);

            var result = service.scan(
                    List.of(
                            provider("provider-a", ""),
                            provider("provider-b", ""),
                            provider("provider-c", "?mode=slow")),
                    PRODUCT_ID);

            assertEquals(2, result.offers().size());

            assertEquals(List.of("provider-a", "provider-b"), result.successfulProviders());

            assertTrue(result.providerErrors().containsKey("provider-c"));

            assertTrue(result.providerErrors().get("provider-c").contains("timeout"));
        }
    }

    @Test
    @DisplayName("Retry: первый ответ 500, второй 200 — оффер попадает в результат")
    void retryRecoversFromServerError() throws InterruptedException {

        var attempts = new AtomicInteger();

        server.createContext("/retry-a", exchange -> {
            if (attempts.incrementAndGet() == 1) {
                respond(exchange, 500, "{\"error\":\"temporary\"}");
            } else {
                respond(exchange, 200, RESPONSE_A);
            }
        });

        try (var client = new ProviderClient(Duration.ofSeconds(2), 1)) {

            var service = new ProviderBatchService(client);

            var result = service.scan(List.of(customProvider("provider-a", "/retry-a")), PRODUCT_ID);

            assertEquals(2, attempts.get());
            assertEquals(1, result.offers().size());

            assertEquals("provider-a", result.offers().getFirst().providerId());

            assertEquals(749_000L, result.offers().getFirst().price().amountMinor());

            assertTrue(result.providerErrors().isEmpty());
        }
    }

    @Test
    @DisplayName("Ошибка 429 не теряется и попадает в отчёт")
    void tooManyRequestsIsReported() throws InterruptedException {

        var attempts = new AtomicInteger();

        server.createContext("/retry-b", exchange -> {
            attempts.incrementAndGet();

            respond(exchange, 429, "{\"error\":\"too many requests\"}");
        });

        try (var client = new ProviderClient(Duration.ofSeconds(2), 2)) {

            var service = new ProviderBatchService(client);

            var result = service.scan(
                    List.of(provider("provider-a", ""), customProvider("provider-b", "/retry-b")), PRODUCT_ID);

            assertEquals(3, attempts.get());

            assertEquals(1, result.offers().size());

            assertTrue(result.providerErrors().containsKey("provider-b"));

            assertTrue(result.providerErrors().get("provider-b").contains("429"));

            assertEquals(List.of("provider-a"), result.successfulProviders());
        }
    }

    @Test
    @DisplayName("Деградация: A и C работают, B отвечает 500 — запуск успешен")
    void partialDegradationStillSucceeds(@TempDir Path tempDir) throws IOException {

        var config = Files.writeString(tempDir.resolve("config.json"), configJson());

        var result = CliRunner.run(
                "--config",
                config.toString(),
                "--product",
                PRODUCT_ID,
                "--history-file",
                tempDir.resolve("history.json").toString());

        assertEquals(0, result.exitCode());

        assertTrue(result.stdout().contains("provider-a -> OK"));
        assertTrue(result.stdout().contains("provider-c -> OK"));
        assertTrue(result.stdout().contains("provider-b -> ERROR"));
        assertTrue(result.stdout().contains("500"));

        assertTrue(result.stdout().contains("Лучшее предложение: provider-c"));
    }

    @Test
    @DisplayName("Провайдеры опрашиваются параллельно, а не по очереди")
    void providersAreQueriedInParallel() throws InterruptedException {

        var ready = new CountDownLatch(3);

        registerParallelProvider("/parallel-a", RESPONSE_A, ready);

        registerParallelProvider("/parallel-b", RESPONSE_B, ready);

        registerParallelProvider("/parallel-c", RESPONSE_C, ready);

        try (var client = new ProviderClient(Duration.ofSeconds(8), 0)) {

            var service = new ProviderBatchService(client);

            var result = service.scan(
                    List.of(
                            customProvider("provider-a", "/parallel-a"),
                            customProvider("provider-b", "/parallel-b"),
                            customProvider("provider-c", "/parallel-c")),
                    PRODUCT_ID);

            assertEquals(0L, ready.getCount());
            assertEquals(3, result.offers().size());
            assertEquals(3, result.successfulProviders().size());

            assertTrue(result.providerErrors().isEmpty());
        }
    }

    private void registerParallelProvider(String path, String body, CountDownLatch ready) {

        server.createContext(path, exchange -> {
            ready.countDown();

            try {
                if (ready.await(5, TimeUnit.SECONDS)) {
                    respond(exchange, 200, body);
                } else {
                    respond(exchange, 500, "{\"error\":\"not parallel\"}");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();

                respond(exchange, 500, "{\"error\":\"interrupted\"}");
            }
        });
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {

        var bytes = body.getBytes(StandardCharsets.UTF_8);

        try {
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");

            exchange.sendResponseHeaders(status, bytes.length);

            try (var output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        } finally {
            exchange.close();
        }
    }

    private ProviderConfig provider(String id, String query) {
        return customProvider(id, "/" + id + "/offers" + query);
    }

    private ProviderConfig customProvider(String id, String path) {

        return new ProviderConfig(id, "http://localhost:" + server.getAddress().getPort() + path);
    }

    private String configJson() {
        return """
                {
                  "timeoutMs": 2000,
                  "retryCount": 1,
                  "currency": "RUB",
                  "providers": [
                    {
                      "id": "provider-a",
                      "url": "%s"
                    },
                    {
                      "id": "provider-b",
                      "url": "%s"
                    },
                    {
                      "id": "provider-c",
                      "url": "%s"
                    }
                  ],
                  "products": [
                    {
                      "id": "headphones-x",
                      "targetPriceMinor": 700000
                    }
                  ]
                }
                """.formatted(
                        provider("provider-a", "").url(),
                        provider("provider-b", "?mode=500").url(),
                        provider("provider-c", "").url());
    }
}
