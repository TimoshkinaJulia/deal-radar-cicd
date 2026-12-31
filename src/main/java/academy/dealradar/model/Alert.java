package academy.dealradar.model;

public record Alert(String type, String productId, String providerId, Money price) {}
