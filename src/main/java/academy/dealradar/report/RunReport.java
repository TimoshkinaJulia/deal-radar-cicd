package academy.dealradar.report;

import java.util.List;

public record RunReport(String generatedAt, List<ProductReport> products, Status status) {

    public RunReport {
        products = List.copyOf(products);
    }

    public enum Status {
        SUCCESS,
        PARTIAL_FAILURE,
        FAILED
    }
}
