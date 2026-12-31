package academy.dealradar.dto;

import java.util.List;

public record ProviderBResponse(List<Item> items) {

    public record Item(String name, Cost cost, Shipping shipping, boolean available, String url) {}

    public record Cost(long amount, String currencyCode) {}

    public record Shipping(int days) {}
}
