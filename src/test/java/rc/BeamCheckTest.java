package rc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

// JRC = Biasioli, Poljansek, Nikolova, Dimova, Pinto (eds), "Eurocode 2: Background & Applications.
// Design of Concrete Buildings. Worked examples", JRC report EUR 26566 EN, 2014, doi:10.2788/35386.
// Chapter 3 is by Walraven and Gmainer.
// Those examples use the EN recommended values (alpha_cc = 1.0), C25/30 beams, B500, fyd taken as 435.
// "hand" = my own calculation, written out in notes/hand-checks.md.
class BeamCheckTest {

    static final Materials JRC_C25 = Materials.recommended(25, 500);
    static final Materials UK_C30 = Materials.ukAnnex(30, 500);

    static double within(double expected, double fraction) {
        return Math.abs(expected) * fraction;
    }

    @Test
    void jrcSupportSectionTensionSteel() {
        // JRC 3.2.1.3, intermediate support B: b = 250, d = 372, MEd = 132.9 kNm
        var f = BeamCheck.flexure(132.9e6, 250, 372, 0, JRC_C25);
        assertEquals(0.230, f.k(), 0.001);
        assertEquals(0.867, f.z() / 372, 0.001);
        assertEquals(947, f.asReq(), within(947, 0.003));
        assertFalse(f.needsCompressionSteel());
    }

    @Test
    void jrcMidspanFlangeSection() {
        // JRC 3.2.1.3, mid-span: neutral axis in the flange so it's a 2611 mm wide rectangle.
        // The JRC example does not cap z, hence the recommended-values Materials (cap = 1.0d).
        var f = BeamCheck.flexure(89.3e6, 2611.2, 372, 0, JRC_C25);
        assertEquals(0.0148, f.k(), 0.0001);
        assertEquals(0.9925, f.z() / 372, 0.0005);
        assertEquals(556, f.asReq(), within(556, 0.003));
    }

    @Test
    void jrcConcreteShearResistance() {
        // JRC 3.2.1.4: 5H12 = 565 mm2 tension steel, VRd,c = 47.90 kN
        double vrdc = BeamCheck.concreteShear(250, 372, 565, 25, 1.5);
        assertEquals(47.90e3, vrdc, 50);
    }

    @Test
    void jrcShearWithLinks() {
        // JRC 3.2.1.4: VEd,red = 115.52 kN at d from support A, cot theta = 2.5,
        // Asw/s required 317 mm2/m, VRd,max = 259.8 kN.
        double aswPerS = 2 * Bars.barArea(6) / 175;
        var s = BeamCheck.shear(115.52e3, 250, 372, 565, aswPerS, JRC_C25);
        assertEquals(2.5, s.cotTheta(), 1e-9);
        assertEquals(0.317, s.aswPerSReq(), 0.001);
        assertEquals(259.8e3, s.vrdMax(), 300);
        // hand: 2 legs of 6 mm at 175 is 323 mm2/m (the report prints 339), so
        // VRd,s = 0.3231 * 334.8 * 434.8 * 2.5 = 117.6 kN
        assertEquals(117.6e3, s.vrds(), 200);
    }

    @Test
    void jrcSpanDepthLimits() {
        // JRC 3.3.1.3: K = 1.3, fck = 25, rho = 0.44% -> l/d = 26.4
        assertEquals(26.4, BeamCheck.basicSpanDepth(1.3, 25, 0.0044, 0), 0.05);
        // JRC 3.3.1.5: rho = 0.23%, with the 0.8 flanged-section factor -> 49.6
        assertEquals(49.6, 0.8 * BeamCheck.basicSpanDepth(1.3, 25, 0.0023, 0), 0.1);
    }

    @Test
    void spanDepthBranchesMeetAtRho0() {
        // hand: at rho = rho0 both 7.16a and 7.16b give K (11 + 1.5 sqrt(fck)) = 19.22 for C30
        double rho0 = Math.sqrt(30) * 1e-3;
        assertEquals(19.216, BeamCheck.basicSpanDepth(1.0, 30, rho0, 0), 0.001);
        assertEquals(19.216, BeamCheck.basicSpanDepth(1.0, 30, rho0 * 1.000001, 0), 0.001);
    }

    @Test
    void spanDepthCappedAt40KUnderUkAnnex() {
        // hand: lightly loaded 300 x 500 beam (MEd = 5 kNm, As,req about 27 mm2) has a basic l/d
        // in the hundreds, so the UK ceiling of 40K = 40 for a simple span governs: 13.3 / 40 = 0.333.
        // Under the recommended values there is no ceiling and the ratio is tiny.
        var uk = new BeamCheck("light", 300, 500, 450, 0, 400, 0, 0, 0, 5, 0, 6000, 1.0, UK_C30);
        assertEquals(6000.0 / 450 / 40, BeamCheckTest.find(uk.run(), "span/depth").utilisation(), 1e-9);
        var en = new BeamCheck("light", 300, 500, 450, 0, 400, 0, 0, 0, 5, 0, 6000, 1.0,
                Materials.recommended(30, 500));
        assertTrue(BeamCheckTest.find(en.run(), "span/depth").utilisation() < 0.1);
    }

    @Test
    void handSinglyReinforcedUk() {
        // hand: 300 x 450 eff. depth, C30/37, MEd = 200 kNm. Concrete Centre form
        // z = d[0.5 + sqrt(0.25 - K/1.134)] with K = M/(b d^2 fck) = 0.1097 gives z = 401.1, As = 1147
        var f = BeamCheck.flexure(200e6, 300, 450, 0, UK_C30);
        assertEquals(401.1, f.z(), 0.1);
        assertEquals(1147, f.asReq(), 1.0);
    }

    @Test
    void leverArmCappedAtPoint95dUnderUkAnnex() {
        // hand: MEd = 50 kNm on 300 x 450 gives z = 0.975d uncapped, capped to 0.95d -> As = 269
        var f = BeamCheck.flexure(50e6, 300, 450, 0, UK_C30);
        assertEquals(0.95 * 450, f.z(), 1e-9);
        assertEquals(269.0, f.asReq(), 0.2);
    }

    @Test
    void handDoublyReinforcedCompressionSteelYields() {
        // hand: b 250, d 440, d2 50, MEd 300 kNm, C30 UK. K = 0.365 > 0.295.
        // x = 198, strain at As2 = 0.00262 > 0.00217 so fsc = fyd. As2 = 337, As = 1885
        var f = BeamCheck.flexure(300e6, 250, 440, 50, UK_C30);
        assertTrue(f.needsCompressionSteel());
        assertEquals(336.8, f.as2Req(), 0.5);
        assertEquals(1885.2, f.asReq(), 1.0);
    }

    @Test
    void handDoublyReinforcedCompressionSteelElastic() {
        // hand: same beam with d2 = 100. Strain at As2 = 0.00173, fsc = 346.5 MPa. As2 = 485, As = 1935
        var f = BeamCheck.flexure(300e6, 250, 440, 100, UK_C30);
        assertEquals(484.8, f.as2Req(), 0.5);
        assertEquals(1934.7, f.asReq(), 1.0);
    }

    @Test
    void minimumSteelFromFctm() {
        // hand: C30 fctm = 2.90, 0.26 fctm/fyk = 0.00151 > 0.0013, As,min = 0.00151 * 300 * 450 = 203
        var beam = new BeamCheck("min", 300, 500, 450, 0, 400, 0, 0, 0, 20, 0, 0, 1.0, UK_C30);
        Check min = find(beam.run(), "minimum tension steel");
        assertEquals(203.3 / 400, min.utilisation(), 0.001);
    }

    @Test
    void wellReinforcedBeamPasses() {
        // 300 x 500, d 450, 4H20 (1257 mm2) for the 200 kNm case above, 2H8@200 links, 6 m simple span
        double[] links = Bars.links("2H8@200");
        var beam = new BeamCheck("B1", 300, 500, 450, 50, Bars.area("4H20"), 0, links[0], links[1],
                200, 150, 6000, 1.0, UK_C30);
        List<Check> checks = beam.run();
        assertTrue(checks.stream().allMatch(Check::passes), checks.toString());
        assertEquals(1147 / Bars.area("4H20"), find(checks, "flexure tension steel").utilisation(), 0.001);
    }

    @Test
    void beamNeedingCompressionSteelFailsWithoutIt() {
        var beam = new BeamCheck("B2", 250, 500, 440, 50, Bars.area("4H25"), 0, 0, 0,
                300, 0, 0, 1.0, UK_C30);
        Check c = find(beam.run(), "flexure compression steel");
        assertFalse(c.passes());
    }

    @Test
    void concreteAboveC50IsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Materials.ukAnnex(60, 500));
    }

    static Check find(List<Check> checks, String name) {
        return checks.stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow();
    }
}
