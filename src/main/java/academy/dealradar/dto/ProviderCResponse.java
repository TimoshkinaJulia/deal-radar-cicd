package academy.dealradar.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record ProviderCResponse(List<Item> offers) {

    public record Item(
            String caption,
            @JsonProperty("price_rub_minor") long priceRubMinor,
            @JsonProperty("in_stock") boolean inStock,
            @JsonProperty("delivery_days") int deliveryDays,
            String deeplink) {}
}
