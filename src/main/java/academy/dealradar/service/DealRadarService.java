package academy.dealradar.service;

import academy.dealradar.config.DealRadarConfig;
import academy.dealradar.config.ProductConfig;
import academy.dealradar.history.PriceHistory;
import academy.dealradar.report.ProductReport;
import academy.dealradar.report.RunReport;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

public final class DealRadarService {

    private final ProviderBatchService batchService;
    private final PriceHistory history;

    public DealRadarService(ProviderBatchService batchService, PriceHistory history) {

        this.batchService = batchService;
        this.history = history;
    }

    public RunReport run(DealRadarConfig config, List<ProductConfig> products)
            throws IOException, InterruptedException {

        var generatedAt = OffsetDateTime.now().toString();
        var reports = new ArrayList<ProductReport>();

        for (var product : products) {
            reports.add(scanProduct(config, product, generatedAt));
        }

        history.save();

        return new RunReport(generatedAt, reports, determineStatus(reports));
    }

    private ProductReport scanProduct(DealRadarConfig config, ProductConfig product, String generatedAt)
            throws InterruptedException {

        var result = batchService.scan(config.providers(), product.id());

        var best = BestOfferSelector.select(result.offers(), config.currency());

        if (best.isEmpty()) {
            return new ProductReport(
                    product.id(),
                    result.offers(),
                    null,
                    result.successfulProviders(),
                    result.providerErrors(),
                    List.of());
        }

        var bestOffer = best.orElseThrow();

        var previousPrice = history.previousPrice(product.id(), config.currency());

        var alerts = AlertService.evaluate(bestOffer, product.targetPriceMinor(), previousPrice);

        history.add(bestOffer, generatedAt);

        return new ProductReport(
                product.id(),
                result.offers(),
                bestOffer,
                result.successfulProviders(),
                result.providerErrors(),
                alerts);
    }

    private static RunReport.Status determineStatus(List<ProductReport> reports) {

        boolean hasSuccess = reports.stream()
                .anyMatch(report -> !report.successfulProviders().isEmpty());

        if (!hasSuccess) {
            return RunReport.Status.FAILED;
        }

        boolean hasErrors =
                reports.stream().anyMatch(report -> !report.providerErrors().isEmpty());

        if (hasErrors) {
            return RunReport.Status.PARTIAL_FAILURE;
        }

        return RunReport.Status.SUCCESS;
    }
}
