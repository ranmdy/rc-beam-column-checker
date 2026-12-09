package rc;

import java.util.ArrayList;
import java.util.List;

// Braced rectangular column, uniaxial bending about the axis parallel to b.
// Steel is modelled as two equal layers, As/2 at d2 from each face. Units: N, mm, MPa.
public class ColumnCheck {

    final String name;
    final double b, h, d2;
    final double asTotal;
    final double l0;
    final double ned;           // N, compression positive
    final double m01, m02;      // N mm, |m02| >= |m01|, same sign = single curvature
    final double creep;         // effective creep ratio phi_ef
    final Materials mat;

    public ColumnCheck(String name, double b, double h, double d2, double asTotal, double l0,
                       double nedKN, double m01KNm, double m02KNm, double creep, Materials mat) {
        if (nedKN <= 0) {
            throw new IllegalArgumentException(name + ": only compression columns are covered, NEd must be > 0");
        }
        this.name = name;
        this.b = b;
        this.h = h;
        this.d2 = d2;
        this.asTotal = asTotal;
        this.l0 = l0;
        this.ned = nedKN * 1e3;
        // put the larger end moment in m02 and make it positive
        double big = Math.abs(m02KNm) >= Math.abs(m01KNm) ? m02KNm : m01KNm;
        double small = big == m02KNm ? m01KNm : m02KNm;
        double sign = big < 0 ? -1 : 1;
        this.m02 = sign * big * 1e6;
        this.m01 = sign * small * 1e6;
        this.creep = creep;
        this.mat = mat;
    }

    double slenderness() {
        return l0 * Math.sqrt(12) / h;   // l0 / i, i = h / sqrt(12)
    }

    double relativeAxialForce() {
        return ned / (b * h * mat.fcd());
    }

    double mechanicalRatio() {
        return asTotal * mat.fyd() / (b * h * mat.fcd());
    }

    // 5.8.3.1(1), expression 5.13N
    double slendernessLimit() {
        double a = 1 / (1 + 0.2 * creep);
        double bFactor = Math.sqrt(1 + 2 * mechanicalRatio());
        double rm = m02 == 0 ? 1.0 : m01 / m02;
        double c = 1.7 - rm;
        return slendernessLimit(a, bFactor, c, relativeAxialForce());
    }

    static double slendernessLimit(double a, double b, double c, double n) {
        return 20 * a * b * c / Math.sqrt(n);
    }

    // 5.8.8.3(3)
    static double kr(double n, double omega) {
        double nu = 1 + omega;
        double nBal = 0.4;
        return Math.min(1.0, (nu - n) / (nu - nBal));
    }

    // 5.8.8.3(4)
    static double kPhi(double fck, double lambda, double creep) {
        double beta = 0.35 + fck / 200 - lambda / 150;
        return Math.max(1.0, 1 + beta * creep);
    }

    // Nominal curvature method, 5.8.8. Returns the second order moment M2 in N mm.
    double secondOrderMoment() {
        double d = h - d2;   // 5.8.8.3(2) with all steel in two faces
        double curvature = kr(relativeAxialForce(), mechanicalRatio())
                * kPhi(mat.fck(), slenderness(), creep)
                * mat.yieldStrain() / (0.45 * d);
        double e2 = curvature * l0 * l0 / 10;   // c = 10 for constant section
        return ned * e2;
    }

    double designMoment() {
        double ei = l0 / 400;                       // 5.2(7), braced isolated column
        double e0 = Math.max(h / 30, 20);           // 6.1(4)
        double top = m02 + ned * ei;
        double bottom = m01 + ned * ei;
        double minimum = ned * e0;

        if (!isSlender()) {
            return Math.max(top, minimum);
        }
        double m2 = secondOrderMoment();
        double m0e = Math.max(0.6 * top + 0.4 * bottom, 0.4 * top);   // 5.32
        return Math.max(Math.max(top, m0e + m2), Math.max(bottom + 0.5 * m2, minimum));
    }

    boolean isSlender() {
        return slenderness() > slendernessLimit();
    }

    // Parabola-rectangle (3.1.7(1), n = 2). I started with the rectangular block here but it
    // overestimates MRd by ~7% at high axial load once x > h, see notes/errors.md.
    double concreteStress(double strain) {
        if (strain <= 0) {
            return 0;
        }
        if (strain >= Materials.EPS_C2) {
            return mat.fcd();
        }
        double t = 1 - strain / Materials.EPS_C2;
        return mat.fcd() * (1 - t * t);
    }

    // Strain (compression positive) at depth y for neutral axis depth x from the compression face.
    // Top fibre at eps_cu2 while x <= h, after that the strain pivots about eps_c2 at 3h/7 (Figure 6.1).
    double strainAt(double y, double x) {
        if (x <= h) {
            return Materials.EPS_CU2 * (x - y) / x;
        }
        return Materials.EPS_C2 * (x - y) / (x - 3 * h / 7);
    }

    double[] forcesAt(double x) {
        int strips = 200;
        double dy = h / strips;
        double n = 0;
        double m = 0;
        for (int i = 0; i < strips; i++) {
            double y = (i + 0.5) * dy;
            double force = concreteStress(strainAt(y, x)) * b * dy;
            n += force;
            m += force * (h / 2 - y);
        }

        double[] depths = {d2, h - d2};
        for (double y : depths) {
            double strain = strainAt(y, x);
            // take off the concrete the bar displaces so it isn't counted twice
            double stress = mat.steelStress(strain) - concreteStress(strain);
            double force = stress * asTotal / 2;
            n += force;
            m += force * (h / 2 - y);
        }
        return new double[] {n, m};
    }

    double squashLoad() {
        double steel = mat.steelStress(Materials.EPS_C2);
        return mat.fcd() * (b * h - asTotal) + steel * asTotal;
    }

    // Moment capacity at the given axial load, found by bisection on the neutral axis depth.
    double momentCapacity(double n) {
        if (n >= squashLoad()) {
            return 0;
        }
        double lo = 1e-6 * h;
        double hi = 1000 * h;
        if (n <= forcesAt(lo)[0]) {
            throw new IllegalArgumentException("axial load below the section's tension capacity");
        }
        for (int i = 0; i < 200; i++) {
            double mid = 0.5 * (lo + hi);
            if (forcesAt(mid)[0] < n) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return forcesAt(0.5 * (lo + hi))[1];
    }

    public List<Check> run() {
        List<Check> checks = new ArrayList<>();

        double lambda = slenderness();
        double lambdaLim = slendernessLimit();
        String kind = isSlender() ? "slender, nominal curvature used" : "short";
        checks.add(Check.info("slenderness",
                String.format("lambda %.1f, lambda_lim %.1f -> %s", lambda, lambdaLim, kind)));

        double med = designMoment();
        double nrdMax = squashLoad();
        if (ned >= nrdMax) {
            checks.add(new Check("axial + bending", ned / nrdMax,
                    String.format("NEd %.0f kN exceeds squash load %.0f kN", ned / 1e3, nrdMax / 1e3)));
        } else {
            double mrd = momentCapacity(ned);
            checks.add(new Check("axial + bending", med / mrd,
                    String.format("NEd %.0f kN, MEd %.1f / MRd %.1f kNm", ned / 1e3, med / 1e6, mrd / 1e6)));
        }

        // 9.5.2(2) and (3)
        double asMin = Math.max(0.10 * ned / mat.fyd(), 0.002 * b * h);
        double asMax = 0.04 * b * h;
        checks.add(new Check("minimum steel", asMin / asTotal, String.format("As,min %.0f mm2", asMin)));
        checks.add(new Check("maximum steel", asTotal / asMax, String.format("As,max %.0f mm2 (0.04 Ac)", asMax)));
        return checks;
    }

    public String describe() {
        return String.format("Column %s  (%.0f x %.0f, fck %.0f, %s)", name, b, h, mat.fck(), mat.annex());
    }
}
