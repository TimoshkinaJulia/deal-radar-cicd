package academy.dealradar.mandatory.mr1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import academy.dealradar.client.ProviderClient;
import academy.dealradar.config.ConfigLoader;
import academy.dealradar.config.DealRadarConfig;
import academy.dealradar.config.ProductConfig;
import academy.dealradar.config.ProviderConfig;
import academy.dealradar.mock.MockPartnerServer;
import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import academy.dealradar.service.BestOfferSelector;
import academy.dealradar.support.CliRunner;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("MR1. Конфиг и один провайдер")
class ConfigAndProviderTest {

    private static final String PRODUCT_ID = "headphones-x";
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
    @DisplayName("Пустой список товаров или провайдеров отклоняется")
    void emptyProductsOrProvidersAreRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new DealRadarConfig(2000, 2, CURRENCY, List.of(), List.of(product())));

        assertThrows(
                IllegalArgumentException.class,
                () -> new DealRadarConfig(2000, 2, CURRENCY, List.of(provider("")), List.of()));
    }

    @Test
    @DisplayName("timeoutMs <= 0 и retryCount < 0 отклоняются")
    void invalidTimeoutOrRetryIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new DealRadarConfig(0, 2, CURRENCY, List.of(provider("")), List.of(product())));

        assertThrows(
                IllegalArgumentException.class,
                () -> new DealRadarConfig(-100, 2, CURRENCY, List.of(provider("")), List.of(product())));

        assertThrows(
                IllegalArgumentException.class,
                () -> new DealRadarConfig(2000, -1, CURRENCY, List.of(provider("")), List.of(product())));
    }

    @Test
    @DisplayName("Отрицательная цена и пустая валюта отклоняются")
    void invalidMoneyIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Money(-100, CURRENCY));

        assertThrows(IllegalArgumentException.class, () -> new Money(100, ""));

        assertThrows(IllegalArgumentException.class, () -> new Money(100, " "));

        assertThrows(IllegalArgumentException.class, () -> new Money(100, null));

        assertThrows(IllegalArgumentException.class, () -> new ProductConfig(PRODUCT_ID, -100));

        assertThrows(
                IllegalArgumentException.class,
                () -> new DealRadarConfig(2000, 2, "", List.of(provider("")), List.of(product())));
    }

    @Test
    @DisplayName("Конфигурация загружается из JSON")
    void configIsLoadedFromJson(@TempDir Path tempDir) throws IOException {

        var path = Files.writeString(tempDir.resolve("config.json"), configJson());

        var config = new ConfigLoader().load(path);

        assertEquals(2000L, config.timeoutMs());
        assertEquals(2, config.retryCount());
        assertEquals(CURRENCY, config.currency());
        assertEquals(List.of(provider("")), config.providers());
        assertEquals(List.of(product()), config.products());
    }

    @Test
    @DisplayName("Отсутствующая целевая цена отклоняется")
    void missingTargetPriceIsRejected(@TempDir Path tempDir) throws IOException {

        var json = configJson().replace(", \"targetPriceMinor\": 700000", "");

        var path = Files.writeString(tempDir.resolve("config.json"), json);

        assertThrows(IOException.class, () -> new ConfigLoader().load(path));
    }

    @Test
    @DisplayName("Запрос к одному провайдеру выполняется, ответ превращается в Offer")
    void singleProviderResponseBecomesOffer() throws IOException, InterruptedException {

        try (var client = new ProviderClient(Duration.ofSeconds(2), 0)) {

            var offers = client.fetchOffers(provider(""), PRODUCT_ID);

            var expected = new Offer(
                    PRODUCT_ID,
                    "provider-a",
                    "Наушники X (a)",
                    new Money(749_000L, CURRENCY),
                    "https://partner-a.example/headphones-x",
                    true,
                    2);

            assertEquals(List.of(expected), offers);
        }
    }

    @Test
    @DisplayName("Пустой ответ провайдера не создаёт фиктивный оффер")
    void emptyResponseDoesNotCreateOffer() throws IOException, InterruptedException {

        try (var client = new ProviderClient(Duration.ofSeconds(2), 0)) {

            var offers = client.fetchOffers(provider("?mode=empty"), PRODUCT_ID);

            assertTrue(offers.isEmpty());
        }
    }

    @Test
    @DisplayName("Некорректный JSON и HTTP-ошибка отклоняются")
    void invalidJsonAndHttpErrorAreRejected() {
        try (var client = new ProviderClient(Duration.ofSeconds(2), 0)) {

            assertThrows(IOException.class, () -> client.fetchOffers(provider("?mode=invalid-json"), PRODUCT_ID));

            assertThrows(IOException.class, () -> client.fetchOffers(provider("?mode=500"), PRODUCT_ID));
        }
    }

    @Test
    @DisplayName("Выбирается минимальная доступная цена нужной валюты")
    void cheapestAvailableOfferInCurrencyIsSelected() {
        var offerA = offer("provider-a", 749_000L, CURRENCY, true);
        var offerB = offer("provider-b", 739_000L, CURRENCY, true);
        var offerC = offer("provider-c", 700_000L, CURRENCY, false);
        var offerD = offer("provider-d", 100L, "USD", true);

        var result = BestOfferSelector.select(List.of(offerA, offerB, offerC, offerD), CURRENCY);

        assertEquals(Optional.of(offerB), result);
    }

    @Test
    @DisplayName("При отсутствии подходящих предложений результат пустой")
    void noSuitableOffersProducesEmptyResult() {
        var offerA = offer("provider-a", 749_000L, CURRENCY, false);
        var offerB = offer("provider-b", 100L, "USD", true);

        assertTrue(BestOfferSelector.select(List.of(offerA, offerB), CURRENCY).isEmpty());

        assertTrue(BestOfferSelector.select(List.of(), CURRENCY).isEmpty());
    }

    @Test
    @DisplayName("CLI получает предложение и выводит лучшую цену")
    void cliPrintsBestOffer(@TempDir Path tempDir) throws IOException {

        var path = Files.writeString(tempDir.resolve("config.json"), configJson());

        var result = CliRunner.run(
                "--config",
                path.toString(),
                "--product",
                PRODUCT_ID,
                "--history-file",
                tempDir.resolve("history.json").toString());

        assertEquals(0, result.exitCode());
        assertTrue(result.stdout().contains(PRODUCT_ID));
        assertTrue(result.stdout().contains("provider-a"));
        assertTrue(result.stdout().contains("749000"));
        assertTrue(result.stdout().contains(CURRENCY));
    }

    private ProviderConfig provider(String query) {
        return new ProviderConfig(
                "provider-a", "http://localhost:" + server.getAddress().getPort() + "/provider-a/offers" + query);
    }

    private ProductConfig product() {
        return new ProductConfig(PRODUCT_ID, 700_000L);
    }

    private Offer offer(String providerId, long price, String currency, boolean available) {

        return new Offer(
                PRODUCT_ID,
                providerId,
                "Наушники X",
                new Money(price, currency),
                "https://example.com/headphones-x",
                available,
                2);
    }

    private String configJson() {
        return """
                {
                  "timeoutMs": 2000,
                  "retryCount": 2,
                  "currency": "RUB",
                  "providers": [
                    {
                      "id": "provider-a",
                      "url": "%s"
                    }
                  ],
                  "products": [
                    {
                      "id": "headphones-x", "targetPriceMinor": 700000
                    }
                  ]
                }
                """.formatted(provider("").url());
    }
}
