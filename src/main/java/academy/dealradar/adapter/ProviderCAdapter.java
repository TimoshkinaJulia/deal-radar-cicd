package academy.dealradar.adapter;

import academy.dealradar.dto.ProviderCResponse;
import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class ProviderCAdapter implements ProviderAdapter {

    @Override
    public List<Offer> adapt(String body, String productId, String providerId) throws IOException {

        var json = ProviderJson.readObject(body);
        var dto = ProviderJson.toDto(json, ProviderCResponse.class);

        var offers = new ArrayList<Offer>();

        for (var item : dto.offers()) {
            if (item == null) {
                throw new IOException("Invalid item from provider C");
            }

            offers.add(new Offer(
                    productId,
                    providerId,
                    item.caption(),
                    new Money(item.priceRubMinor(), "RUB"),
                    item.deeplink(),
                    item.inStock(),
                    item.deliveryDays()));
        }

        return List.copyOf(offers);
    }
}
