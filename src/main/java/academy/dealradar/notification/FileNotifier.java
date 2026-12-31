package academy.dealradar.notification;

import academy.dealradar.report.RunReport;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public final class FileNotifier {

    private FileNotifier() {}

    public static void notify(Path path, RunReport report) throws IOException {

        var alerts = report.products().stream()
                .flatMap(product -> product.alerts().stream())
                .toList();

        if (alerts.isEmpty()) {
            return;
        }

        try (var writer = Files.newBufferedWriter(
                path, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {

            for (var alert : alerts) {
                writer.write("%s %s: product=%s, provider=%s, amountMinor=%d, currency=%s"
                        .formatted(
                                report.generatedAt(),
                                alert.type(),
                                alert.productId(),
                                alert.providerId(),
                                alert.price().amountMinor(),
                                alert.price().currency()));

                writer.newLine();
            }
        }
    }
}
