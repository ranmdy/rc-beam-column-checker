package rc;

// utilisation is NaN for lines that are only information (e.g. the slenderness classification)
public record Check(String name, double utilisation, String detail) {

    static Check info(String name, String detail) {
        return new Check(name, Double.NaN, detail);
    }

    public boolean isInfo() {
        return Double.isNaN(utilisation);
    }

    public boolean passes() {
        return isInfo() || utilisation <= 1.0;
    }
}
