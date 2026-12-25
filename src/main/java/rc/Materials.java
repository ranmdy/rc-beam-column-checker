package rc;

/**
 * Concrete and steel properties plus the handful of values that change between
 * the UK National Annex and the EN 1992-1-1 recommended values.
 */
public record Materials(double fck, double fyk, double alphaCC, double gammaC, double gammaS,
                        double leverArmCap, double spanDepthFactorCap, double spanDepthMaxPerK,
                        String annex) {

    public static final double ES = 200_000;      // MPa, 3.2.7(4)
    public static final double EPS_CU3 = 0.0035;  // Table 3.1, fck <= 50
    public static final double EPS_CU2 = 0.0035;  // parabola-rectangle ultimate strain, same value below C50/60
    public static final double EPS_C2 = 0.002;

    public Materials {
        // lambda = 0.8 and eta = 1.0 in the stress block only hold up to C50/60 (3.1.7(3))
        if (fck <= 0 || fck > 50) {
            throw new IllegalArgumentException("fck must be in (0, 50] MPa, got " + fck);
        }
        if (fyk <= 0) {
            throw new IllegalArgumentException("fyk must be positive, got " + fyk);
        }
    }

    // UK NA: alpha_cc = 0.85 for flexure and axial load. The 0.95d lever arm cap, the 1.5 limit on
    // 310/sigma_s and the 40K ceiling on span/depth are UK practice as I read it from the Concrete
    // Centre deflection page and Table NA.5. I have not seen the NA text itself.
    public static Materials ukAnnex(double fck, double fyk) {
        return new Materials(fck, fyk, 0.85, 1.5, 1.15, 0.95, 1.5, 40.0, "UK NA");
    }

    public static Materials recommended(double fck, double fyk) {
        return new Materials(fck, fyk, 1.0, 1.5, 1.15, 1.0, Double.POSITIVE_INFINITY,
                Double.POSITIVE_INFINITY, "EN recommended");
    }

    public static Materials forAnnex(String annex, double fck, double fyk) {
        return switch (annex.toLowerCase()) {
            case "uk" -> ukAnnex(fck, fyk);
            case "recommended", "en" -> recommended(fck, fyk);
            default -> throw new IllegalArgumentException("unknown annex '" + annex + "', use uk or recommended");
        };
    }

    public double fcd() {
        return alphaCC * fck / gammaC;
    }

    // shear and strut crushing use alpha_cc = 1.0 even under the UK NA ("other phenomena")
    public double fcdShear() {
        return fck / gammaC;
    }

    public double fyd() {
        return fyk / gammaS;
    }

    public double fctm() {
        return 0.30 * Math.cbrt(fck * fck);   // Table 3.1, up to C50/60
    }

    public double yieldStrain() {
        return fyd() / ES;
    }

    public double steelStress(double strain) {
        return Math.max(-fyd(), Math.min(fyd(), ES * strain));
    }
}
