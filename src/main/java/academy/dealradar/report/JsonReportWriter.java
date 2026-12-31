package academy.dealradar.report;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class JsonReportWriter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonReportWriter() {}

    public static String render(RunReport report) throws JsonProcessingException {

        return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(report);
    }
}
