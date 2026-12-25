package rc;

import java.util.ArrayList;
import java.util.List;

// Rectangular beam to EN 1992-1-1. Units: N, mm, MPa inside this class.
public class BeamCheck {

    // x/d <= 0.45 for fck <= 50 (EC2 ductility limit; I haven't pinned down the exact sub-clause), lambda = 0.8:
    // K' = 0.8 * 0.45 * (1 - 0.4 * 0.45) in terms of fcd
    static final double K_BAL = 0.8 * 0.45 * (1 - 0.4 * 0.45);

    record Flexure(double k, double z, double asReq, double as2Req) {
        boolean needsCompressionSteel() {
            return as2Req > 0;
        }
    }

    record Shear(double vrdc, double vrds, double vrdMax, double cotTheta, double aswPerSReq) {
        double resistance() {
            return Math.max(vrdc, Math.min(vrds, vrdMax));
        }
    }

    final String name;
    final double b, h, d, d2;
    final double asProv, as2Prov;
    final double aswPerS, linkSpacing;
    final double med, ved;          // N mm, N
    final double span;              // mm, 0 skips the deflection check
    final double spanFactorK;       // Table 7.4N structural system factor
    final Materials mat;

    public BeamCheck(String name, double b, double h, double d, double d2,
                     double asProv, double as2Prov, double aswPerS, double linkSpacing,
                     double medKNm, double vedKN, double span, double spanFactorK, Materials mat) {
        if (d <= 0 || d > h) {
            throw new IllegalArgumentException(name + ": effective depth d must be in (0, h]");
        }
        this.name = name;
        this.b = b;
        this.h = h;
        this.d = d;
        this.d2 = d2;
        this.asProv = asProv;
        this.as2Prov = as2Prov;
        this.aswPerS = aswPerS;
        this.linkSpacing = linkSpacing;
        this.med = medKNm * 1e6;
        this.ved = vedKN * 1e3;
        this.span = span;
        this.spanFactorK = spanFactorK;
        this.mat = mat;
    }

    static Flexure flexure(double med, double b, double d, double d2, Materials m) {
        double fcd = m.fcd();
        double fyd = m.fyd();
        double k = med / (b * d * d * fcd);

        if (k <= K_BAL) {
            double z = 0.5 * d * (1 + Math.sqrt(1 - 2 * k));
            z = Math.min(z, m.leverArmCap() * d);
            return new Flexure(k, z, med / (fyd * z), 0);
        }

        // Compression steel: hold the neutral axis at 0.45d and let As2 carry the rest.
        // Concrete displaced by As2 is ignored, as in the usual textbook derivation.
        double x = 0.45 * d;
        double z = d - 0.4 * x;
        double mBal = K_BAL * b * d * d * fcd;
        double fsc = m.steelStress(Materials.EPS_CU3 * (x - d2) / x);
        if (fsc <= 0) {
            throw new IllegalArgumentException("d2 is below the neutral axis, compression steel does nothing");
        }
        double as2 = (med - mBal) / (fsc * (d - d2));
        double as = mBal / (fyd * z) + as2 * fsc / fyd;
        return new Flexure(k, z, as, as2);
    }

    static double concreteShear(double b, double d, double asl, double fck, double gammaC) {
        double k = Math.min(1 + Math.sqrt(200 / d), 2.0);
        double rho = Math.min(asl / (b * d), 0.02);
        double cRdc = 0.18 / gammaC;
        double vmin = 0.035 * Math.pow(k, 1.5) * Math.sqrt(fck);   // 6.3N
        double v = Math.max(cRdc * k * Math.cbrt(100 * rho * fck), vmin);
        return v * b * d;
    }

    static Shear shear(double ved, double b, double d, double asl, double aswPerS, Materials m) {
        double z = 0.9 * d;
        double nu = 0.6 * (1 - m.fck() / 250);   // 6.6N
        double fywd = m.fyd();
        double vrdc = concreteShear(b, d, asl, m.fck(), m.gammaC());

        // Pick the flattest strut (largest cot theta, max 2.5) that still keeps VRd,max >= VEd.
        // From VRd,max = b z nu fcd / (cot + tan): cot + 1/cot = R.
        double r = b * z * nu * m.fcdShear() / Math.max(ved, 1e-9);
        double cot;
        if (r < 2) {
            cot = 1.0;   // even theta = 45 deg crushes, the section is too small
        } else {
            cot = Math.min(2.5, (r + Math.sqrt(r * r - 4)) / 2);
        }
        double vrdMax = b * z * nu * m.fcdShear() / (cot + 1 / cot);
        double vrds = aswPerS * z * fywd * cot;
        double aswReq = ved / (z * fywd * cot);
        return new Shear(vrdc, vrds, vrdMax, cot, aswReq);
    }

    // Basic span/effective depth limit, expressions 7.16a and 7.16b
    static double basicSpanDepth(double kSystem, double fck, double rho, double rhoComp) {
        double rho0 = Math.sqrt(fck) * 1e-3;
        double root = Math.sqrt(fck);
        if (rho <= rho0) {
            double ratio = rho0 / rho;
            return kSystem * (11 + 1.5 * root * ratio + 3.2 * root * Math.pow(ratio - 1, 1.5));
        }
        return kSystem * (11 + 1.5 * root * rho0 / (rho - rhoComp) + root / 12 * Math.sqrt(rhoComp / rho0));
    }

    public List<Check> run() {
        List<Check> checks = new ArrayList<>();

        Flexure f = flexure(med, b, d, d2, mat);
        String kNote = String.format("K = %.3f (K' = %.3f)", f.k(), K_BAL);
        checks.add(new Check("flexure tension steel", f.asReq() / asProv,
                String.format("As,req %.0f / As,prov %.0f mm2, %s", f.asReq(), asProv, kNote)));
        if (f.needsCompressionSteel()) {
            double util = as2Prov > 0 ? f.as2Req() / as2Prov : Double.POSITIVE_INFINITY;
            checks.add(new Check("flexure compression steel", util,
                    String.format("As2,req %.0f / As2,prov %.0f mm2", f.as2Req(), as2Prov)));
        }

        // 9.2.1.1(1) and (3)
        double asMin = Math.max(0.26 * mat.fctm() / mat.fyk(), 0.0013) * b * d;
        double asMax = 0.04 * b * h;
        checks.add(new Check("minimum tension steel", asMin / asProv,
                String.format("As,min %.0f mm2", asMin)));
        checks.add(new Check("maximum steel", Math.max(asProv, as2Prov) / asMax,
                String.format("As,max %.0f mm2 (0.04 Ac)", asMax)));

        if (ved > 0) {
            Shear s = shear(ved, b, d, asProv, aswPerS, mat);
            checks.add(new Check("shear", ved / s.resistance(),
                    String.format("VEd %.1f / VRd %.1f kN (VRd,c %.1f, VRd,s %.1f, VRd,max %.1f, cot theta %.2f)",
                            ved / 1e3, s.resistance() / 1e3, s.vrdc() / 1e3, s.vrds() / 1e3, s.vrdMax() / 1e3, s.cotTheta())));

            double rhoW = aswPerS / b;
            double rhoWMin = 0.08 * Math.sqrt(mat.fck()) / mat.fyk();   // 9.5N
            checks.add(new Check("minimum links", rhoWMin / rhoW,
                    String.format("rho_w %.5f, min %.5f", rhoW, rhoWMin)));
            checks.add(new Check("link spacing", linkSpacing / (0.75 * d),   // 9.6N, vertical links
                    String.format("s %.0f, max 0.75d = %.0f mm", linkSpacing, 0.75 * d)));
        }

        if (span > 0) {
            double rho = f.asReq() / (b * d);
            double rhoComp = f.as2Req() / (b * d);
            double limit = basicSpanDepth(spanFactorK, mat.fck(), rho, rhoComp);
            // 7.17: 310/sigma_s ~ 500 / (fyk As,req/As,prov)
            double steelFactor = Math.min(500 / mat.fyk() * asProv / f.asReq(), mat.spanDepthFactorCap());
            limit *= steelFactor;
            // 7.4.2(2) for spans over 7 m. I apply it always, i.e. I assume partitions are present.
            if (span > 7000) {
                limit *= 7000 / span;
            }
            limit = Math.min(limit, mat.spanDepthMaxPerK() * spanFactorK);
            double actual = span / d;
            checks.add(new Check("span/depth", actual / limit,
                    String.format("L/d %.1f, allowed %.1f", actual, limit)));
        }
        return checks;
    }

    public String describe() {
        return String.format("Beam %s  (%.0f x %.0f, fck %.0f, %s)", name, b, h, mat.fck(), mat.annex());
    }
}
