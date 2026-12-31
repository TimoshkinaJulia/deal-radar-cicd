package academy.dealradar;

import academy.dealradar.cli.DealRadarCommand;
import picocli.CommandLine;

public final class Main {

    private Main() {}

    public static void main(String[] args) {
        int exitCode = new CommandLine(new DealRadarCommand()).execute(args);

        System.exit(exitCode);
    }
}
