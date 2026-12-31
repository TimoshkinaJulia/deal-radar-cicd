package academy.dealradar.service;

import academy.dealradar.client.ProviderClient;
import academy.dealradar.config.ProviderConfig;
import academy.dealradar.model.Offer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class ProviderBatchService {

    private final ProviderClient client;

    public ProviderBatchService(ProviderClient client) {
        this.client = client;
    }

    public ScanResult scan(List<ProviderConfig> providers, String productId) throws InterruptedException {

        var offers = new ArrayList<Offer>();
        var successfulProviders = new ArrayList<String>();
        var providerErrors = new LinkedHashMap<String, String>();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {

            var futures = new ArrayList<Future<List<Offer>>>();

            for (var provider : providers) {
                futures.add(executor.submit(() -> client.fetchOffers(provider, productId)));
            }

            try {
                for (int i = 0; i < futures.size(); i++) {
                    var provider = providers.get(i);

                    try {
                        offers.addAll(futures.get(i).get());
                        successfulProviders.add(provider.id());
                    } catch (ExecutionException e) {
                        providerErrors.put(provider.id(), errorMessage(e));
                    }
                }
            } catch (InterruptedException e) {
                futures.forEach(future -> future.cancel(true));
                throw e;
            }
        }

        return new ScanResult(offers, successfulProviders, providerErrors);
    }

    private String errorMessage(ExecutionException e) {
        var cause = e.getCause();
        var message = cause == null ? e.getMessage() : cause.getMessage();

        if (message == null || message.isBlank()) {
            return cause == null
                    ? e.getClass().getSimpleName()
                    : cause.getClass().getSimpleName();
        }

        return message;
    }
}
