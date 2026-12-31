package academy.dealradar.report;

import academy.dealradar.model.Money;
import academy.dealradar.model.Offer;
import org.jspecify.annotations.Nullable;

public final class MarkdownReportWriter {

    private MarkdownReportWriter() {}

    public static String render(RunReport report) {
        var builder = new StringBuilder();

        builder.append("# Deal Radar\n");
        builder.append("Время запуска: ").append(report.generatedAt()).append("\n");

        builder.append("Статус: ").append(statusText(report.status())).append("\n\n");

        for (var product : report.products()) {
            appendProduct(builder, product);
        }

        return builder.toString();
    }

    private static void appendProduct(StringBuilder builder, ProductReport product) {

        builder.append("## ").append(product.productId()).append("\n\n");

        builder.append("Товар: ").append(product.productId()).append("\n");

        for (var providerId : product.successfulProviders()) {
            builder.append(providerId).append(" -> OK\n");
        }

        builder.append("\n");

        appendOffers(builder, product);
        appendBestOffer(builder, product.bestOffer());

        for (var alert : product.alerts()) {
            builder.append("Алерт: ").append(alert.type()).append("\n");
        }

        appendErrors(builder, product);

        builder.append("\n");
    }

    private static void appendOffers(StringBuilder builder, ProductReport product) {

        if (product.offers().isEmpty()) {
            builder.append("Нет предложений.\n\n");
            return;
        }

        builder.append("| Провайдер | Название | Цена | Доставка | Наличие | Ссылка |\n");

        builder.append("|---|---|---:|---:|---|---|\n");

        for (var offer : product.offers()) {
            builder.append("| ")
                    .append(escapeCell(offer.providerId()))
                    .append(" | ")
                    .append(escapeCell(offer.title()))
                    .append(" | ")
                    .append(formatMoney(offer.price()))
                    .append(" | ")
                    .append(offer.deliveryDays())
                    .append(" | ")
                    .append(offer.available() ? "Есть" : "Нет")
                    .append(" | ")
                    .append(escapeCell(offer.url()))
                    .append(" |\n");
        }

        builder.append("\n");
    }

    private static void appendBestOffer(StringBuilder builder, @Nullable Offer offer) {

        if (offer == null) {
            builder.append("Лучшее предложение: отсутствует\n");
            return;
        }

        builder.append("Лучшее предложение: ").append(offer.providerId()).append("\n");

        builder.append("Название: ").append(offer.title()).append("\n");

        builder.append("Цена: ").append(formatMoney(offer.price())).append("\n");

        builder.append("Доставка, дней: ").append(offer.deliveryDays()).append("\n");

        builder.append("Ссылка: ").append(offer.url()).append("\n");
    }

    private static void appendErrors(StringBuilder builder, ProductReport product) {

        if (product.providerErrors().isEmpty()) {
            return;
        }

        builder.append("\nОшибки провайдеров:\n");

        product.providerErrors()
                .forEach((provider, error) -> builder.append("- ")
                        .append(provider)
                        .append(" -> ERROR: ")
                        .append(error)
                        .append("\n"));
    }

    private static String formatMoney(Money money) {
        return "amountMinor=" + money.amountMinor() + ", currency=" + money.currency();
    }

    private static String escapeCell(String value) {
        return value.replace("|", "\\|").replace("\r", " ").replace("\n", " ");
    }

    private static String statusText(RunReport.Status status) {
        return switch (status) {
            case SUCCESS -> "успешно";
            case PARTIAL_FAILURE -> "завершено с ошибками отдельных провайдеров";
            case FAILED -> "не ответил ни один провайдер";
        };
    }
}
