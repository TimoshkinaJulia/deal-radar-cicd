package academy.dealradar.model;

public record Offer(
        String productId,
        String providerId,
        String title,
        Money price,
        String url,
        boolean available,
        int deliveryDays) {

    public Offer {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("Product ID must not be blank");
        }
        if (providerId == null || providerId.isBlank()) {
            throw new IllegalArgumentException("Provider ID must not be blank");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Title must not be blank");
        }
        if (price == null) {
            throw new IllegalArgumentException("Price must not be null");
        }
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("URL must not be blank");
        }
        if (deliveryDays < 0) {
            throw new IllegalArgumentException("Delivery days must be non-negative");
        }
    }
}
