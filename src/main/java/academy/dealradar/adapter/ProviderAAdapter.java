package academy.dealradar.adapter;

import academy.dealradar.dto.ProviderAResponse;
import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import java.io.IOException;
import java.util.List;

public final class ProviderAAdapter implements ProviderAdapter {

    @Override
    public List<Offer> adapt(String body, String productId, String providerId) throws IOException {

        var json = ProviderJson.readObject(body);

        if (json.isEmpty()) {
            return List.of();
        }

        var dto = ProviderJson.toDto(json, ProviderAResponse.class);

        return List.of(new Offer(
                productId,
                providerId,
                dto.title(),
                new Money(dto.price(), dto.currency()),
                dto.link(),
                dto.inStock(),
                dto.deliveryDays()));
    }
}
