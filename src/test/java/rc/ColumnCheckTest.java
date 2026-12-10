package rc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

// JRC = EUR 26566 EN (2014) worked examples, section 3.2.2.4, column B2: 500 x 500, C30/37,
// alpha_cc = 1.0 so fcd = 20, NEd = 4384 kN. See BeamCheckTest for the full reference.
// "hand" = my own numbers, written out in notes/hand-checks.md.
class ColumnCheckTest {

    static final Materials JRC_C30 = Materials.recommended(30, 500);
    static final Materials UK_C30 = Materials.ukAnnex(30, 500);
    static final double FOUR_H16 = Bars.area("4H16");

    static ColumnCheck jrcColumn(double as) {
        return new ColumnCheck("B2", 500, 500, 46, as, 3100, 4384, 0, 42, 0.4, JRC_C30);
    }

    static ColumnCheck handColumn(double l0, double m01, double m02) {
        return new ColumnCheck("C1", 300, 300, 50, FOUR_H16, l0, 1200, m01, m02, 2.0, UK_C30);
    }

    @Test
    void jrcRelativeAxialForceAndSlendernessLimit() {
        // JRC: n = 0.88, and with the default A = 0.7, B = 1.1, C = 0.7, lambda_lim = 11.5
        var col = jrcColumn(Bars.area("8H20"));
        assertEquals(0.877, col.relativeAxialForce(), 0.001);
        assertEquals(11.5, ColumnCheck.slendernessLimit(0.7, 1.1, 0.7, col.relativeAxialForce()), 0.05);
    }

    @Test
    void jrcSlenderness() {
        // l0 = 3.1 m, h = 0.5 m. The report prints lambda = 22.5 but 3.46 * 3.1 / 0.5 = 21.5,
        // so this one is a hand value (see notes/errors.md).
        assertEquals(21.48, jrcColumn(2513).slenderness(), 0.01);
    }

    @Test
    void jrcCurvatureFactors() {
        // JRC: Kr = (1.65 - 0.88) / (1.65 - 0.4) = 0.62 with omega taken as 0.65,
        // K_phi = 1 + (0.35 + 30/200 - 22.1/150) * 0.4 = 1.14
        assertEquals(0.62, ColumnCheck.kr(0.88, 0.65), 0.005);
        assertEquals(1.14, ColumnCheck.kPhi(30, 22.1, 0.4), 0.005);
    }

    @Test
    void jrcSteelLimits() {
        // JRC: As,min = 0.10 NEd / fyd = 1008 mm2, As,max = 0.04 Ac = 10000 mm2
        List<Check> checks = jrcColumn(2513).run();
        assertEquals(1008 / 2513.0, BeamCheckTest.find(checks, "minimum steel").utilisation(), 0.001);
        assertEquals(2513 / 10000.0, BeamCheckTest.find(checks, "maximum steel").utilisation(), 0.001);
    }

    @Test
    void jrcColumnCarriesTheReportedMoment() {
        // JRC designs for Mtot = 214.82 kNm and provides 8H20. I only check that 8H20 (as two faces)
        // carries it. My own strain-compatibility check (Python, 400 strips) gives MRd = 303.5 kNm.
        // The report's chart reading (omega 0.20 for mu 0.086) is too conservative, see the next test.
        var col = jrcColumn(2513);
        double mrd = col.momentCapacity(4384e3);
        assertTrue(mrd > 214.82e6);
        assertEquals(303.5e6, mrd, 303.5e6 * 0.005);
    }

    @Test
    void handPointWithNeutralAxisAtBottomFace() {
        // hand, closed form: JRC column with the report's own omega = 0.20 (As = 2299) and x = h.
        // Concrete 17/21 * b h fcd = 4047.6 kN at 99/238 h from the top, top bars yield, bottom bars
        // at 0.000322 strain. N = 4591.6 kN (nu 0.918), M = 253.6 kNm (mu 0.101).
        // This is a point on the omega = 0.20 curve of any EC2 chart, already above mu = 0.086 at a
        // higher axial load than the column's nu = 0.877, so the report's chart reading can't be right.
        double[] nm = jrcColumn(2299).forcesAt(500);
        assertEquals(4591.6e3, nm[0], 4591.6e3 * 0.003);
        assertEquals(253.6e6, nm[1], 253.6e6 * 0.003);
        assertTrue(nm[1] / (500.0 * 500 * 500 * 20) > 0.086);
    }

    @Test
    void handSquashLoad() {
        // hand: 300 x 300 C30 UK (fcd 17), 4H16 = 804 mm2, steel at 0.002 strain = 400 MPa
        // N = 17 (90000 - 804) + 400 * 804 = 1838.0 kN
        var col = handColumn(3000, -20, 40);
        assertEquals(1838.0e3, col.squashLoad(), 200);
        assertEquals(0.0, col.momentCapacity(col.squashLoad()), 1e-6);
    }

    @Test
    void handPureBending() {
        // hand: 300 x 500, 3H20 each face at 50 mm, C30 UK, N = 0 -> MRd = 170.1 kNm
        var col = new ColumnCheck("beam-like", 300, 500, 50, Bars.area("6H20"), 1000, 1, 0, 0, 2.0, UK_C30);
        assertEquals(170.07e6, col.momentCapacity(0), 170.07e6 * 0.005);
    }

    @Test
    void handShortColumn() {
        // hand: 300 x 300, l0 = 3 m, NEd 1200 kN, end moments 40 and -20 kNm (double curvature).
        // lambda 34.6 < lambda_lim 42.8 -> short. MEd = 40 + 1200 * 3000/400 = 49 kNm, MRd = 64.3 kNm
        var col = handColumn(3000, -20, 40);
        assertEquals(34.64, col.slenderness(), 0.01);
        assertEquals(42.84, col.slendernessLimit(), 0.01);
        assertFalse(col.isSlender());
        assertEquals(49.0e6, col.designMoment(), 1e3);
        Check c = BeamCheckTest.find(col.run(), "axial + bending");
        assertEquals(0.762, c.utilisation(), 0.004);
        assertTrue(c.passes());
    }

    @Test
    void handSlenderColumnFails() {
        // hand: same column with l0 = 6 m. lambda 69.3 -> slender. Kr 0.536, K_phi 1.076,
        // e2 = 40.1 mm, M2 = 48.2 kNm, MEd = M0e + M2 = 34.0 + 48.2 = 82.2 kNm > MRd 64.3
        var col = handColumn(6000, -20, 40);
        assertTrue(col.isSlender());
        assertEquals(48.17e6, col.secondOrderMoment(), 0.05e6);
        assertEquals(82.17e6, col.designMoment(), 0.05e6);
        Check c = BeamCheckTest.find(col.run(), "axial + bending");
        assertEquals(1.278, c.utilisation(), 0.006);
        assertFalse(c.passes());
    }

    @Test
    void endMomentsCanBeGivenEitherWayRound() {
        var a = handColumn(3000, -20, 40);
        var b = handColumn(3000, 40, -20);
        assertEquals(a.designMoment(), b.designMoment(), 1e-6);
        assertEquals(a.slendernessLimit(), b.slendernessLimit(), 1e-9);
    }

    @Test
    void minimumSteelFromAxialLoad() {
        // hand: 0.10 * 1200e3 / 434.8 = 276 mm2 > 0.002 * 90000 = 180 mm2
        Check c = BeamCheckTest.find(handColumn(3000, -20, 40).run(), "minimum steel");
        assertEquals(276.0 / FOUR_H16, c.utilisation(), 0.001);
    }

    @Test
    void tensionColumnIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ColumnCheck("T", 300, 300, 50, FOUR_H16, 3000, -100, 0, 0, 2.0, UK_C30));
    }
}
