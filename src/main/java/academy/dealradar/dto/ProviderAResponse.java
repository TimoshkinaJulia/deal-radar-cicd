package academy.dealradar.dto;

public record ProviderAResponse(
        String title, long price, String currency, int deliveryDays, boolean inStock, String link) {}
