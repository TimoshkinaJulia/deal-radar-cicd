package academy.dealradar.adapter;

import academy.dealradar.dto.ProviderBResponse;
import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class ProviderBAdapter implements ProviderAdapter {

    @Override
    public List<Offer> adapt(String body, String productId, String providerId) throws IOException {

        var json = ProviderJson.readObject(body);
        var dto = ProviderJson.toDto(json, ProviderBResponse.class);

        var offers = new ArrayList<Offer>();

        for (var item : dto.items()) {
            if (item == null) {
                throw new IOException("Invalid item from provider B");
            }

            offers.add(new Offer(
                    productId,
                    providerId,
                    item.name(),
                    new Money(item.cost().amount(), item.cost().currencyCode()),
                    item.url(),
                    item.available(),
                    item.shipping().days()));
        }

        return List.copyOf(offers);
    }
}
