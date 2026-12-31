package academy.dealradar.service;

import academy.dealradar.model.Alert;
import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class AlertService {

    private AlertService() {}

    public static List<Alert> evaluate(Offer bestOffer, long targetPriceMinor, Optional<Money> previousPrice) {

        var alerts = new ArrayList<Alert>();

        if (bestOffer.price().amountMinor() <= targetPriceMinor) {
            alerts.add(createAlert("target_price_reached", bestOffer));
        }

        if (previousPrice.isPresent()) {
            var previous = previousPrice.orElseThrow();

            if (previous.currency().equals(bestOffer.price().currency())
                    && bestOffer.price().amountMinor() < previous.amountMinor()) {

                alerts.add(createAlert("price_drop", bestOffer));
            }
        }

        return List.copyOf(alerts);
    }

    private static Alert createAlert(String type, Offer offer) {
        return new Alert(type, offer.productId(), offer.providerId(), offer.price());
    }
}
