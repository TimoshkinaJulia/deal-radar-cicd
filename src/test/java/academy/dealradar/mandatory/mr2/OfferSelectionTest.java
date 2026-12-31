package academy.dealradar.mandatory.mr2;

import static org.junit.jupiter.api.Assertions.assertEquals;

import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import academy.dealradar.service.BestOfferSelector;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("MR2. Выбор лучшего предложения")
class OfferSelectionTest {

    @Test
    @DisplayName("Выбирается минимальная цена")
    void cheapestOfferWins() {
        var offerA = offer("provider-a", 749_000L, 2, true);
        var offerB = offer("provider-b", 739_000L, 5, true);
        var offerC = offer("provider-c", 759_000L, 1, true);

        var result = BestOfferSelector.select(List.of(offerA, offerB, offerC), "RUB");

        assertEquals(Optional.of(offerB), result);
    }

    @Test
    @DisplayName("При равной цене выигрывает меньший срок доставки")
    void deliveryBreaksPriceTie() {
        var offerA = offer("provider-a", 739_000L, 5, true);
        var offerB = offer("provider-b", 739_000L, 2, true);

        var result = BestOfferSelector.select(List.of(offerA, offerB), "RUB");

        assertEquals(Optional.of(offerB), result);
    }

    @Test
    @DisplayName("При полном равенстве выигрывает лексикографически меньший providerId")
    void providerIdBreaksFullTie() {
        var offerA = offer("provider-a", 739_000L, 2, true);
        var offerB = offer("provider-b", 739_000L, 2, true);
        var offerC = offer("provider-c", 739_000L, 2, true);

        var result = BestOfferSelector.select(List.of(offerC, offerB, offerA), "RUB");

        assertEquals(Optional.of(offerA), result);
    }

    @Test
    @DisplayName("Недоступные офферы не участвуют в выборе")
    void unavailableOffersAreIgnored() {
        var offerA = offer("provider-a", 700_000L, 1, false);
        var offerB = offer("provider-b", 739_000L, 5, true);

        var result = BestOfferSelector.select(List.of(offerA, offerB), "RUB");

        assertEquals(Optional.of(offerB), result);

        assertEquals(Optional.empty(), BestOfferSelector.select(List.of(offerA), "RUB"));
    }

    private Offer offer(String providerId, long price, int deliveryDays, boolean available) {

        return new Offer(
                "headphones-x",
                providerId,
                "Наушники X",
                new Money(price, "RUB"),
                "https://example.com/headphones-x",
                available,
                deliveryDays);
    }
}
