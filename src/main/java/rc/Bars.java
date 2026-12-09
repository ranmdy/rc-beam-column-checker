package rc;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Reads bar and link notation as I'd write it on a sketch: "4H20", "2H8@175", or a plain area in mm2.
final class Bars {

    private static final Pattern BARS = Pattern.compile("(\\d+)\\s*[HhTt](\\d+)");
    private static final Pattern LINKS = Pattern.compile("(\\d+)\\s*[HhTtRr](\\d+)\\s*@\\s*(\\d+(?:\\.\\d+)?)");

    private Bars() {
    }

    static double barArea(double diameter) {
        return Math.PI * diameter * diameter / 4;
    }

    static double area(String text) {
        String s = text.trim();
        Matcher m = BARS.matcher(s);
        if (m.matches()) {
            return Integer.parseInt(m.group(1)) * barArea(Integer.parseInt(m.group(2)));
        }
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("can't read bars '" + text + "', expected e.g. 4H20 or an area in mm2");
        }
    }

    // returns {Asw/s in mm2/mm, spacing in mm}
    static double[] links(String text) {
        Matcher m = LINKS.matcher(text.trim());
        if (!m.matches()) {
            throw new IllegalArgumentException("can't read links '" + text + "', expected legs/bar/spacing like 2H8@200");
        }
        int legs = Integer.parseInt(m.group(1));
        double dia = Double.parseDouble(m.group(2));
        double spacing = Double.parseDouble(m.group(3));
        return new double[] {legs * barArea(dia) / spacing, spacing};
    }
}
