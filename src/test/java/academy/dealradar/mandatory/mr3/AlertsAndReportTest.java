package academy.dealradar.mandatory.mr3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import academy.dealradar.history.PriceHistory;
import academy.dealradar.mock.MockPartnerServer;
import academy.dealradar.model.Alert;
import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import academy.dealradar.service.AlertService;
import academy.dealradar.support.CliRunner;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("MR3. Алерты, история, отчёты")
class AlertsAndReportTest {

    private static final String PRODUCT_ID = "headphones-x";
    private static final String PROVIDER_ID = "provider-c";
    private static final String CURRENCY = "RUB";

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
    @DisplayName("Цена не выше целевой поднимает алерт target_price_reached")
    void targetPriceAlertIsRaised() {
        var bestOffer = offer(739_000L);

        var expected = new Alert("target_price_reached", PRODUCT_ID, PROVIDER_ID, bestOffer.price());

        var alerts = AlertService.evaluate(bestOffer, 739_000L, Optional.empty());

        assertEquals(List.of(expected), alerts);

        assertEquals(List.of(expected), AlertService.evaluate(bestOffer, 740_000L, Optional.empty()));

        assertTrue(AlertService.evaluate(bestOffer, 700_000L, Optional.empty()).isEmpty());
    }

    @Test
    @DisplayName("Цена ниже предыдущей поднимает алерт price_drop")
    void priceDropAlertIsRaised() {
        var bestOffer = offer(739_000L);

        var alerts = AlertService.evaluate(bestOffer, 700_000L, Optional.of(new Money(749_000L, CURRENCY)));

        var expected = new Alert("price_drop", PRODUCT_ID, PROVIDER_ID, bestOffer.price());

        assertEquals(List.of(expected), alerts);

        assertTrue(AlertService.evaluate(bestOffer, 700_000L, Optional.of(new Money(739_000L, CURRENCY)))
                .isEmpty());

        assertTrue(AlertService.evaluate(bestOffer, 700_000L, Optional.of(new Money(700_000L, CURRENCY)))
                .isEmpty());

        assertTrue(AlertService.evaluate(bestOffer, 700_000L, Optional.of(new Money(749_000L, "USD")))
                .isEmpty());
    }

    @Test
    @DisplayName("История цен создаётся, дополняется и отдаёт предыдущую лучшую цену")
    void priceHistoryIsPersisted(@TempDir Path tempDir) throws IOException {

        var path = tempDir.resolve("history.json");

        var history = new PriceHistory(path);

        assertTrue(history.previousPrice(PRODUCT_ID, CURRENCY).isEmpty());

        history.add(offer(749_000L), "2026-09-01T12:00:00+03:00");

        history.save();

        assertTrue(Files.exists(path));

        var reloaded = new PriceHistory(path);

        assertEquals(Optional.of(new Money(749_000L, CURRENCY)), reloaded.previousPrice(PRODUCT_ID, CURRENCY));

        reloaded.add(offer(739_000L), "2026-09-02T12:00:00+03:00");

        reloaded.save();

        var updated = new PriceHistory(path);

        assertEquals(Optional.of(new Money(739_000L, CURRENCY)), updated.previousPrice(PRODUCT_ID, CURRENCY));

        assertTrue(updated.previousPrice("laptop-pro", CURRENCY).isEmpty());

        var json = new ObjectMapper().readTree(path.toFile());

        assertEquals(2, json.size());
    }

    @Test
    @DisplayName("JSON-отчёт содержит все обязательные поля")
    void jsonReportIsComplete(@TempDir Path tempDir) throws IOException {

        var config = writeConfig(tempDir, "", "?mode=500", "");

        var output = tempDir.resolve("report.json");

        var result = run(config, "--all", "--format", "json", "--output", output.toString());

        assertEquals(0, result.exitCode());
        assertTrue(Files.exists(output));

        var report = new ObjectMapper().readTree(output.toFile());

        assertTrue(report.hasNonNull("generatedAt"));
        assertFalse(report.path("generatedAt").asText().isBlank());

        assertEquals("PARTIAL_FAILURE", report.path("status").asText());

        var products = report.path("products");

        assertTrue(products.isArray());
        assertEquals(3, products.size());

        for (var product : products) {
            assertTrue(product.hasNonNull("productId"));
            assertTrue(product.path("offers").isArray());
            assertEquals(2, product.path("offers").size());

            assertTrue(product.hasNonNull("bestOffer"));
            assertTrue(product.path("alerts").isArray());
            assertTrue(product.path("providerErrors").has("provider-b"));

            assertTrue(
                    product.path("providerErrors").path("provider-b").asText().contains("500"));
        }

        var headphones = products.get(0);

        assertEquals(PRODUCT_ID, headphones.path("productId").asText());

        assertEquals(
                PROVIDER_ID, headphones.path("bestOffer").path("providerId").asText());

        assertEquals(
                739_000L,
                headphones.path("bestOffer").path("price").path("amountMinor").asLong());

        assertEquals(
                "target_price_reached",
                headphones.path("alerts").get(0).path("type").asText());
    }

    @Test
    @DisplayName("Алерт с --notify-file: файл создан или дополнен, в нём товар, цена и провайдер")
    void notificationFileIsWritten(@TempDir Path tempDir) throws IOException {

        var config = writeConfig(tempDir, "", "", "");
        var notification = tempDir.resolve("alerts.log");

        var result = run(config, "--product", PRODUCT_ID, "--notify-file", notification.toString());

        assertEquals(0, result.exitCode());
        assertTrue(Files.exists(notification));

        var text = Files.readString(notification);

        assertTrue(text.contains("target_price_reached"));
        assertTrue(text.contains(PRODUCT_ID));
        assertTrue(text.contains(PROVIDER_ID));
        assertTrue(text.contains("739000"));
        assertTrue(text.contains(CURRENCY));

        var secondResult = run(config, "--product", PRODUCT_ID, "--notify-file", notification.toString());

        assertEquals(0, secondResult.exitCode());

        assertEquals(2, Files.readAllLines(notification).size());
    }

    @Test
    @DisplayName("Коды возврата: 0 при частичной деградации, 2 при некорректном вызове")
    void exitCodesFollowTheContract(@TempDir Path tempDir) throws IOException {

        var config = writeConfig(tempDir, "", "?mode=500", "");

        assertEquals(0, run(config, "--product", PRODUCT_ID).exitCode());

        assertEquals(2, run(config, "--product", "unknown-product").exitCode());

        assertEquals(2, run(config).exitCode());

        assertEquals(2, run(config, "--product", PRODUCT_ID, "--all").exitCode());

        var failedConfig = writeConfig(tempDir, "?mode=500", "?mode=500", "?mode=500");

        assertEquals(1, run(failedConfig, "--product", PRODUCT_ID).exitCode());

        assertEquals(2, CliRunner.run().exitCode());

        var invalidConfig = Files.writeString(tempDir.resolve("invalid.json"), "{");

        assertEquals(2, run(invalidConfig, "--product", PRODUCT_ID).exitCode());
    }

    private Offer offer(long amountMinor) {
        return new Offer(
                PRODUCT_ID,
                PROVIDER_ID,
                "Наушники X (c)",
                new Money(amountMinor, CURRENCY),
                "https://partner-c.example/headphones-x",
                true,
                3);
    }

    private CliRunner.Result run(Path config, String... args) {

        var arguments = new ArrayList<>(List.of(
                "--config",
                config.toString(),
                "--history-file",
                config.resolveSibling("history.json").toString()));

        arguments.addAll(List.of(args));

        return CliRunner.run(arguments.toArray(String[]::new));
    }

    private Path writeConfig(Path tempDir, String modeA, String modeB, String modeC) throws IOException {

        var json = """
                {
                  "timeoutMs": 2000,
                  "retryCount": 0,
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
                      "targetPriceMinor": 740000
                    },
                    {
                      "id": "laptop-pro",
                      "targetPriceMinor": 12000000
                    },
                    {
                      "id": "coffee-machine",
                      "targetPriceMinor": 3500000
                    }
                  ]
                }
                """.formatted(
                providerUrl("provider-a", modeA), providerUrl("provider-b", modeB), providerUrl("provider-c", modeC));

        return Files.writeString(tempDir.resolve("config.json"), json);
    }

    private String providerUrl(String providerId, String mode) {
        return "http://localhost:" + server.getAddress().getPort() + "/" + providerId + "/offers" + mode;
    }
}
