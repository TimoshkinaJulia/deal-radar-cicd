package academy.dealradar.cli;

import academy.dealradar.client.ProviderClient;
import academy.dealradar.config.ConfigLoader;
import academy.dealradar.config.DealRadarConfig;
import academy.dealradar.config.ProductConfig;
import academy.dealradar.history.PriceHistory;
import academy.dealradar.notification.FileNotifier;
import academy.dealradar.report.JsonReportWriter;
import academy.dealradar.report.MarkdownReportWriter;
import academy.dealradar.report.RunReport;
import academy.dealradar.service.DealRadarService;
import academy.dealradar.service.ProviderBatchService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import org.jspecify.annotations.Nullable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
        name = "deal-radar",
        mixinStandardHelpOptions = true,
        description = "Поиск лучшего предложения",
        exitCodeOnInvalidInput = 2,
        exitCodeOnExecutionException = 1)
public final class DealRadarCommand implements Callable<Integer> {

    @Option(names = "--config", required = true)
    private Path configPath = Path.of("config/config.example.json");

    @Option(names = "--product")
    private @Nullable String productId;

    @Option(names = "--all")
    private boolean all;

    @Option(names = "--format", defaultValue = "markdown")
    private String format = "markdown";

    @Option(names = "--output")
    private @Nullable Path outputPath;

    @Option(names = "--history-file", defaultValue = "history.json")
    private Path historyPath = Path.of("history.json");

    @Option(names = "--notify-file")
    private @Nullable Path notifyPath;

    @Override
    public Integer call() {
        DealRadarConfig config;
        List<ProductConfig> products;

        try {
            validateFormat();
            config = new ConfigLoader().load(configPath);
            products = selectProducts(config);

        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Ошибка параметров или конфигурации: " + e.getMessage());

            return 2;
        }

        try (var client = new ProviderClient(Duration.ofMillis(config.timeoutMs()), config.retryCount())) {

            var history = new PriceHistory(historyPath);
            var batchService = new ProviderBatchService(client);

            var service = new DealRadarService(batchService, history);

            var report = service.run(config, products);

            writeReport(report);

            var notificationFile = notifyPath;

            if (notificationFile != null) {
                FileNotifier.notify(notificationFile, report);
            }

            return report.status() == RunReport.Status.FAILED ? 1 : 0;

        } catch (IOException e) {
            System.err.println("Ошибка выполнения: " + e.getMessage());

            return 1;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Выполнение прервано");

            return 1;
        }
    }

    private void validateFormat() {
        if (!"json".equals(format) && !"markdown".equals(format)) {

            throw new IllegalArgumentException("Допустимые форматы: json, markdown");
        }
    }

    private List<ProductConfig> selectProducts(DealRadarConfig config) {

        var requested = productId;

        if (all) {
            if (requested != null) {
                throw new IllegalArgumentException("Нельзя одновременно использовать --product и --all");
            }

            return config.products();
        }

        if (requested == null || requested.isBlank()) {
            throw new IllegalArgumentException("Укажите --product или --all");
        }

        var product = config.products().stream()
                .filter(item -> item.id().equals(requested))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Неизвестный товар: " + requested));

        return List.of(product);
    }

    private void writeReport(RunReport report) throws IOException {

        var text = "json".equals(format) ? JsonReportWriter.render(report) : MarkdownReportWriter.render(report);
        var destination = outputPath;

        if (destination != null) {
            try (var writer = Files.newBufferedWriter(destination, StandardCharsets.UTF_8)) {

                writer.write(text);
            }
        }

        System.out.println(text);
    }
}
