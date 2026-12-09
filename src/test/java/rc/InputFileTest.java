package rc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class InputFileTest {

    @Test
    void barNotation() {
        assertEquals(804.2, Bars.area("4H16"), 0.1);
        assertEquals(1256.6, Bars.area(" 4 h20 "), 0.1);
        assertEquals(1500, Bars.area("1500"), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> Bars.area("four bars"));
    }

    @Test
    void linkNotation() {
        double[] links = Bars.links("2H8@200");
        assertEquals(2 * 50.27 / 200, links[0], 1e-4);
        assertEquals(200, links[1], 1e-9);
    }

    @Test
    void defaultsApplyToEveryMemberAndCanBeOverridden() {
        var members = InputFile.parse(List.of(
                "annex = uk   # top of file",
                "fck = 30",
                "",
                "[beam B1]",
                "b = 300",
                "[column C1]",
                "fck = 40"));
        assertEquals(2, members.size());
        assertEquals("B1", members.get(0).name());
        assertEquals(30, members.get(0).number("fck"), 1e-9);
        assertEquals(40, members.get(1).number("fck"), 1e-9);
        assertEquals("uk", members.get(1).text("annex"));
    }

    @Test
    void missingKeyNamesTheMember() {
        var member = InputFile.parse(List.of("[beam B9]", "b = 300")).get(0);
        var e = assertThrows(IllegalArgumentException.class, () -> InputFile.beam(member));
        assertEquals("beam B9 (line 1): missing 'fck'", e.getMessage());
    }

    @Test
    void unknownMemberTypeIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> InputFile.parse(List.of("[slab S1]")));
    }
}
