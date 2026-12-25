# RC beam and column checker (Eurocode 2)

A small Java program that checks reinforced concrete beams and columns to EN 1992-1-1 and prints a pass/fail summary with utilisation ratios. This is a practice project. Most RC design in my field is done in Python, spreadsheets or commercial software rather than Java, so I wanted something small enough to check by hand, with unit tests tied to published worked examples.

It's a checker, not a design tool. You give it the section, the bars you've chosen and the design actions, and it tells you whether they work.

## Code basis

Eurocode 2 (EN 1992-1-1:2004). I first considered ACI 318, but my reference books (Mosley, Bungey and Hulse, and the Concrete Centre guides) are all EC2, so I went with EC2 and the **UK National Annex** as the default. That means alpha_cc = 0.85, gamma_c = 1.5, gamma_s = 1.15. You can set `annex = recommended` in the input to use the EN recommended values instead (alpha_cc = 1.0), which is what the JRC worked examples use.

Three UK-practice limits that aren't in EN 1992-1-1 itself are only switched on with `annex = uk`: the 0.95d cap on the lever arm, a 1.5 cap on the 310/sigma_s (As,prov/As,req) factor in the deflection check, and a ceiling of 40K on the span/depth ratio. I took them from the Concrete Centre guides and the Concrete Centre deflection page (the 40K one is Table NA.5 as quoted on web pages). I haven't checked any of them against the National Annex text itself.

Concrete is limited to C50/60 and below. Above that the stress block factors and strain limits change (3.1.7(3), Table 3.1), and I haven't coded that.

## What it checks

Beams (rectangular only). I did test the bending formulas on a flange-width rectangle for the JRC T-beam at mid-span, but don't do that in the input file: shear, links and minimum steel would then use the flange width as the web width, which is unconservative for a T-beam.

- Bending with the rectangular stress block (3.1.7(3)). The neutral axis is limited to x/d ≤ 0.45, the EC2 ductility limit for C50/60 and below (I haven't pinned down the exact sub-clause, so I'm not quoting one), which gives K' = 0.295 in terms of fcd (0.167 in the fck form). Above K' it designs compression steel and reports As,req and As2,req against what you've provided.
- Shear with vertical links using the variable strut method (6.2.3). It picks the flattest strut it can, cot theta up to 2.5, while keeping VRd,max ≥ VEd. VRd,c comes from 6.2.2, used when VEd is small enough that no design links are needed. Strut crushing uses alpha_cc = 1.0 even under the UK NA, because the 0.85 only applies to flexure and axial load.
- Minimum links (9.5N) and maximum link spacing of 0.75d (9.6N).
- Minimum and maximum longitudinal steel (9.2.1.1).
- Span/effective depth deflection check, expressions 7.16a/b. It includes the As,prov/As,req factor from 7.17, the 7/leff reduction for spans over 7 m, and the 40K ceiling under the UK annex. I apply that reduction whenever the span is over 7 m, so it assumes there are partitions that could be damaged.

Columns (braced, rectangular, uniaxial bending, steel in two equal faces):

- Short or slender classification, lambda vs lambda_lim from 5.8.3.1 with A, B and C worked out from the inputs. If you don't give a creep ratio I use phi_ef = 2, which is about what the default A = 0.7 corresponds to.
- Imperfection ei = l0/400 (5.2(7)), minimum eccentricity e0 = max(h/30, 20 mm) (6.1(4)).
- Slender columns use the nominal curvature method (5.8.8), with Kr, K_phi and c = 10, and the 5.8.8.2 design moment rules.
- Axial plus bending by strain compatibility: a parabola-rectangle concrete curve integrated in strips, elastic-plastic steel, and the Figure 6.1 strain limits. It finds MRd at NEd and reports MEd/MRd.
- Minimum and maximum steel (9.5.2).

Not covered: biaxial bending, unbraced columns, torsion, crack widths, detailing (anchorage, laps, bar spacing), and the T-beam flange/web shear check.

## Build and run

Needs Java 21+ and Maven.

```bash
mvn test
```

```bash
mvn package
```

```bash
java -jar target/rc-check.jar examples/members.txt
```

The exit code is 0 if everything passes and 1 if any member fails, including a member with a missing or unreadable key (it prints the reason and carries on with the rest). It's 2 if the file itself can't be read or has a bad line.

## Input file

Plain text, one `[beam name]` or `[column name]` block per member. Keys above the first block are defaults for every member. Units are mm, kN, kNm and MPa. Bars can be written as `4H20` or as an area in mm2, and links as `legs H dia @ spacing`, e.g. `2H8@200`.

```
annex = uk
fck = 30
fyk = 500

[beam B1]
b = 300
h = 500
d = 450
tension = 4H20
links = 2H8@200
MEd = 200
VEd = 150
span = 6000
support = simple      # simple, end, interior or cantilever (Table 7.4N K factor)

[column C1]
b = 300
h = 300               # depth in the plane of bending
d2 = 50               # face to bar centre
steel = 4H16          # total, split equally between the two faces
l0 = 3000
NEd = 1200
M01 = -20             # end moments, same sign = single curvature
M02 = 40
creep = 2.0           # optional, phi_ef
```

Optional beam keys are `compression` (As2), `d2`, `links`, `VEd` and `span`. If VEd is given, links are required.

## Example run

On `examples/members.txt`:

```
Beam B1  (300 x 500, fck 30, UK NA)
  flexure tension steel        0.91  ok    As,req 1147 / As,prov 1257 mm2, K = 0.194 (K' = 0.295)
  minimum tension steel        0.16  ok    As,min 203 mm2
  maximum steel                0.21  ok    As,max 6000 mm2 (0.04 Ac)
  shear                        0.68  ok    VEd 150.0 / VRd 221.3 kN (VRd,c 81.9, VRd,s 221.3, VRd,max 442.4, cot theta 2.50)
  minimum links                0.52  ok    rho_w 0.00168, min 0.00088
  link spacing                 0.59  ok    s 200, max 0.75d = 338 mm
  span/depth                   0.75  ok    L/d 13.3, allowed 17.9
  -> PASS, max utilisation 0.91

Beam B2  (250 x 500, fck 30, UK NA)
  flexure tension steel        0.96  ok    As,req 1885 / As,prov 1963 mm2, K = 0.365 (K' = 0.295)
  flexure compression steel    0.84  ok    As2,req 337 / As2,prov 402 mm2
  minimum tension steel        0.08  ok    As,min 166 mm2
  maximum steel                0.39  ok    As,max 5000 mm2 (0.04 Ac)
  shear                        0.65  ok    VEd 220.0 / VRd 338.1 kN (VRd,c 83.3, VRd,s 338.1, VRd,max 360.5, cot theta 2.50)
  minimum links                0.28  ok    rho_w 0.00314, min 0.00088
  link spacing                 0.61  ok    s 200, max 0.75d = 330 mm
  span/depth                   0.58  ok    L/d 11.4, allowed 19.7
  -> PASS, max utilisation 0.96

Column C1  (300 x 300, fck 30, UK NA)
  slenderness                              lambda 34.6, lambda_lim 42.8 -> short
  axial + bending              0.76  ok    NEd 1200 kN, MEd 49.0 / MRd 64.3 kNm
  minimum steel                0.34  ok    As,min 276 mm2
  maximum steel                0.22  ok    As,max 3600 mm2 (0.04 Ac)
  -> PASS, max utilisation 0.76

Column C2  (300 x 300, fck 30, UK NA)
  slenderness                              lambda 69.3, lambda_lim 42.8 -> slender, nominal curvature used
  axial + bending              1.28  FAIL  NEd 1200 kN, MEd 82.2 / MRd 64.3 kNm
  minimum steel                0.34  ok    As,min 276 mm2
  maximum steel                0.22  ok    As,max 3600 mm2 (0.04 Ac)
  -> FAIL, max utilisation 1.28

4 member(s) checked, 1 failed
```

C2 is the same column as C1 with double the effective length. It fails on purpose to show the second order moment kicking in.

## Tests and where the numbers come from

`mvn test` runs 33 JUnit 5 tests. The published numbers come from one source I could open and check line by line:

> F. Biasioli, M. Poljanšek, B. Nikolova, S. Dimova, A. Pinto (eds), *Eurocode 2: Background & Applications. Design of Concrete Buildings. Worked examples*, JRC report EUR 26566 EN, European Commission, 2014, doi:10.2788/35386. Chapter 3 (Walraven and Gmainer).

The tests use these parts of it:

- **3.2.1.3**, T-beam bending at mid-span and at the support: K, z/d and As.
- **3.2.1.4**, shear: VRd,c, cot theta, required Asw/s and VRd,max.
- **3.3.1.3 and 3.3.1.5**, span/depth limits.
- **3.2.2.4**, column B2: n, lambda_lim, Kr, K_phi, As,min and As,max.

That example also has a few printing slips, and the tests only assert what I could reproduce. The column was the interesting one. The report reads omega = 0.20 off an interaction chart, but my strain-compatibility model said that steel carries about a third more moment than the chart reading implies. To settle it I worked out one point on the omega = 0.20 curve by hand, with the neutral axis exactly at the bottom face. That point already sits above the report's reading, and at a higher axial load. So the chart reading is too conservative, not my model. Read consistently, the chart would ask for omega of about 0.12. The full working is in `notes/errors.md`, and there's a test that checks the Java section model against that hand point.

The other tests are hand checks (doubly reinforced sections, the lever arm cap, short and slender columns, squash load, pure bending, steel limits). The arithmetic for each is in `notes/hand-checks.md`. The column capacities need an iterative neutral-axis search, and I checked those with a separate Python script rather than with the Java code.

I'd like to add cases from Mosley, Bungey and Hulse and the Concrete Centre *Worked Examples to Eurocode 2*, but I'll only do that with the books open next to me, not from memory.

## Status and next steps

Finished: beam bending (singly and doubly reinforced), shear with vertical links, steel limits, the span/depth check, short and slender braced columns with uniaxial bending, the command-line tool and the input file. All 33 tests pass and the example output above is a real run.

Still open, roughly in the order I'd do them:

- Concrete above C50/60. The checker refuses it rather than guessing, because lambda, eta and the strain limits all change.
- Biaxial bending and unbraced columns. At the moment a column is one axis, braced.
- The UK annex limits (0.95d lever arm, 1.5 on 310/sigma_s, 40K on span/depth) are from the Concrete Centre guides and web pages, not from the National Annex itself. I'd like to check them against the NA text. The x/d ≤ 0.45 limit has the same problem: I'm sure of the value but not the sub-clause.
- Test cases from the textbooks I own. So far the published numbers all come from the JRC report. Mosley, Bungey and Hulse and the Concrete Centre worked examples are still to do, and I'll only add them with the book open.
- T-beams: separate flange and web widths, so shear, minimum steel and deflection are right for flanged sections.
- Column steel is two faces only. Bars on the side faces would need a proper bar layout.

## Layout

```
pom.xml
src/main/java/rc/     Materials, BeamCheck, ColumnCheck, Bars, InputFile, Main, Check
src/test/java/rc/     BeamCheckTest, ColumnCheckTest, InputFileTest
examples/members.txt
notes/errors.md       dev log of everything that went wrong
notes/hand-checks.md  arithmetic behind the hand-check tests
```

## Licence

MIT, see LICENSE.
