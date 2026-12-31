package academy.dealradar.service;

import academy.dealradar.model.Offer;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class BestOfferSelector {

    private BestOfferSelector() {}

    public static Optional<Offer> select(List<Offer> offers, String currency) {

        var comparator = Comparator.comparingLong((Offer offer) -> offer.price().amountMinor())
                .thenComparingInt(Offer::deliveryDays)
                .thenComparing(Offer::providerId);

        return offers.stream()
                .filter(Offer::available)
                .filter(offer -> currency.equals(offer.price().currency()))
                .min(comparator);
    }
}
