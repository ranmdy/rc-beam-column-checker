package rc;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class Main {

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("usage: java -jar target/rc-check.jar <input file>");
            System.exit(2);
        }

        List<InputFile.Member> members;
        try {
            members = InputFile.read(Path.of(args[0]));
        } catch (IOException e) {
            System.err.println("can't read " + args[0] + ": " + e.getMessage());
            System.exit(2);
            return;
        } catch (IllegalArgumentException e) {
            System.err.println("input error: " + e.getMessage());
            System.exit(2);
            return;
        }

        int failed = 0;
        for (InputFile.Member m : members) {
            String title;
            List<Check> checks;
            try {
                if (m.type().equals("beam")) {
                    BeamCheck beam = InputFile.beam(m);
                    title = beam.describe();
                    checks = beam.run();
                } else {
                    ColumnCheck column = InputFile.column(m);
                    title = column.describe();
                    checks = column.run();
                }
            } catch (IllegalArgumentException e) {
                System.out.println(m.type() + " " + m.name() + ": " + e.getMessage());
                System.out.println();
                failed++;
                continue;
            }

            System.out.println(title);
            double worst = 0;
            boolean ok = true;
            for (Check c : checks) {
                if (c.isInfo()) {
                    System.out.printf("  %-26s %6s        %s%n", c.name(), "", c.detail());
                    continue;
                }
                worst = Math.max(worst, c.utilisation());
                ok &= c.passes();
                System.out.printf("  %-26s %6.2f  %-4s  %s%n", c.name(), c.utilisation(), c.passes() ? "ok" : "FAIL", c.detail());
            }
            System.out.printf("  -> %s, max utilisation %.2f%n%n", ok ? "PASS" : "FAIL", worst);
            if (!ok) {
                failed++;
            }
        }

        System.out.printf("%d member(s) checked, %d failed%n", members.size(), failed);
        System.exit(failed == 0 ? 0 : 1);
    }
}
