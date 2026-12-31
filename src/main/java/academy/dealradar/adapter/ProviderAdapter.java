package academy.dealradar.adapter;

import academy.dealradar.model.Offer;
import java.io.IOException;
import java.util.List;

public interface ProviderAdapter {

    List<Offer> adapt(String body, String productId, String providerId) throws IOException;
}
