package rc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Small INI-style reader. Keys before the first [section] are defaults for every member.
//
//   annex = uk
//   [beam B1]
//   b = 300
//   ...
final class InputFile {

    record Member(String type, String name, Map<String, String> values, int line) {

        String text(String key) {
            String v = values.get(key);
            if (v == null) {
                throw new IllegalArgumentException(type + " " + name + " (line " + line + "): missing '" + key + "'");
            }
            return v;
        }

        String text(String key, String fallback) {
            return values.getOrDefault(key, fallback);
        }

        double number(String key) {
            String v = text(key);
            try {
                return Double.parseDouble(v);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(type + " " + name + ": '" + key + "' is not a number: " + v);
            }
        }

        double number(String key, double fallback) {
            return values.containsKey(key) ? number(key) : fallback;
        }
    }

    private InputFile() {
    }

    static List<Member> read(Path file) throws IOException {
        return parse(Files.readAllLines(file));
    }

    static List<Member> parse(List<String> lines) {
        Map<String, String> defaults = new HashMap<>();
        List<Member> members = new ArrayList<>();
        Map<String, String> current = defaults;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int hash = line.indexOf('#');
            if (hash >= 0) {
                line = line.substring(0, hash);
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }

            if (line.startsWith("[") && line.endsWith("]")) {
                String[] parts = line.substring(1, line.length() - 1).trim().split("\\s+", 2);
                String type = parts[0].toLowerCase();
                if (!type.equals("beam") && !type.equals("column")) {
                    throw new IllegalArgumentException("line " + (i + 1) + ": unknown member type '" + parts[0] + "'");
                }
                String name = parts.length > 1 ? parts[1] : type + (members.size() + 1);
                current = new LinkedHashMap<>(defaults);
                members.add(new Member(type, name, current, i + 1));
                continue;
            }

            int eq = line.indexOf('=');
            if (eq < 0) {
                throw new IllegalArgumentException("line " + (i + 1) + ": expected key = value, got '" + line + "'");
            }
            current.put(line.substring(0, eq).trim().toLowerCase(), line.substring(eq + 1).trim());
        }
        return members;
    }

    // Table 7.4N structural system factor
    static double spanFactor(String support) {
        return switch (support.toLowerCase()) {
            case "simple" -> 1.0;
            case "end" -> 1.3;
            case "interior" -> 1.5;
            case "cantilever" -> 0.4;
            default -> throw new IllegalArgumentException("support must be simple, end, interior or cantilever, got " + support);
        };
    }

    static BeamCheck beam(Member m) {
        Materials mat = Materials.forAnnex(m.text("annex", "uk"), m.number("fck"), m.number("fyk", 500));
        double aswPerS = 0;
        double spacing = 0;
        if (m.values().containsKey("links")) {
            double[] links = Bars.links(m.text("links"));
            aswPerS = links[0];
            spacing = links[1];
        }
        double as2 = m.values().containsKey("compression") ? Bars.area(m.text("compression")) : 0;
        double ved = m.number("ved", 0);
        if (ved > 0 && aswPerS == 0) {
            throw new IllegalArgumentException("beam " + m.name() + ": VEd given but no links");
        }
        return new BeamCheck(m.name(), m.number("b"), m.number("h"), m.number("d"), m.number("d2", 0),
                Bars.area(m.text("tension")), as2, aswPerS, spacing,
                m.number("med"), ved, m.number("span", 0), spanFactor(m.text("support", "simple")), mat);
    }

    static ColumnCheck column(Member m) {
        Materials mat = Materials.forAnnex(m.text("annex", "uk"), m.number("fck"), m.number("fyk", 500));
        // phi_ef = 2 is roughly what the default A = 0.7 in 5.8.3.1 stands for
        double creep = m.number("creep", 2.0);
        return new ColumnCheck(m.name(), m.number("b"), m.number("h"), m.number("d2"),
                Bars.area(m.text("steel")), m.number("l0"), m.number("ned"),
                m.number("m01", 0), m.number("m02", 0), creep, mat);
    }
}
