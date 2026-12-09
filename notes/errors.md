# Errors and problems log

Newest at the bottom. Anything still open is marked OPEN.

## 2026-12-09

**Couldn't read the JRC worked examples PDF through the web fetch.** I wanted the free JRC report (EUR 26566 EN, *Eurocode 2: Background & Applications, Design of Concrete Buildings, Worked examples*, 2014) as the main source of test numbers. Fetching it as a web page only gave raw compressed PDF streams, no text. Fixed by taking the downloaded file and running `pdftotext -layout` on it locally, then reading chapter 3 from the text.

**Misread the effective length formula in the JRC column example.** The text extraction lost the square root in l0 = 0.5 l sqrt((1 + k1/(0.45 + k1))(1 + k2/(0.45 + k2))) (EC2 expression 5.15). Without the root I got 4.75 m for a 4 m braced column, which is impossible (braced l0 sits between 0.5l and l), and for a while I thought the report was wrong. With the root it comes out at 3.08 m, matching the report's 3.1 m. That one was my mistake, not the report's.

**Real slips in the JRC column example (3.2.2.4).** Checking the column numbers by hand, a few don't add up:
- lambda is printed as 22.5, but 3.46 x 3.1 / 0.5 = 21.5 (and later the K_phi line uses 22.1).
- e2 = 14 mm only works if you divide by 0.25d instead of 0.45d. With 0.45d and l0 = 3.1 m I get about 7 to 8 mm.
- The minimum eccentricity is taken as b/20 = 25 mm. EC2 6.1(4) says e0 = h/30 but at least 20 mm, which is 20 mm here.
- In the shear example (3.2.1.4), 2 legs of 6 mm at 175 mm are quoted as 339 mm2/m. I get 2 x 28.3 / 0.175 = 323 mm2/m.

Because of these I only test the JRC column values I could reproduce (n, lambda_lim with default A, B, C, Kr, K_phi, As,min, As,max). For lambda and VRd,s the tests use my own numbers and say so in a comment.

**Rectangular stress block overestimates column capacity at high axial load.** My first column version used the same rectangular block as the beam (lambda = 0.8, eta = 1.0), with the strain pivoting about 0.002 at 3h/7 once x > h. For the JRC column (500 x 500, fcd = 20, NEd = 4384 kN, As = 2299 mm2) it gave MRd = 308 kNm. A parabola-rectangle strip model gave 288 kNm, so the block was about 7% unconservative. That's because once the neutral axis is outside the section, the block reaches full fcd over the whole depth too early (x = 1.25h). I switched the column to the parabola-rectangle curve from 3.1.7(1) with 200 strips. Beams still use the block, which is fine with x limited to 0.45d.

**OPEN: my column interaction doesn't match the JRC chart reading.** For column B2 the report reads mu = 0.086, nu = 0.877 off a Zilch and Zehetmaier chart (d1/h = 0.10) and gets omega_tot = 0.20, i.e. As = 2299 mm2. My parabola-rectangle model with omega = 0.20 gives mu = 0.115 at nu = 0.877, which is about a third more capacity than the chart reading implies. A throwaway Python script with a different root search and 400 strips gives the same answer, so I don't think it's an integration problem. Rough sanity check: drawing a straight line between the balanced point and the squash load gives about mu = 0.08, and the real curve bulges outward from that line, so 0.115 seems plausible to me. Possible causes: a misread chart in the report (it has other slips), a chart drawn with a different convention than I assume, or something I'm missing. I haven't been able to check the original chart. For now the test only checks that the 8H20 the report provides carries its 214.8 kNm, plus my own MRd value. If I get hold of a proper EC2 interaction chart I'll recheck this.

**JUnit version.** The local Maven cache only had JUnit 6.0.3, but I wanted JUnit 5 for this, so I pinned `junit-jupiter` 5.11.4 and let Maven download it. No problem after that.

**Offline build failed on the jar plugin.** `mvn -o package` failed because maven-jar-plugin 3.4.2 had never been downloaded. 3.4.1 was already in `~/.m2`, so I pinned that instead. Builds fine now.

**OPEN (harmless): apache.snapshots timeout warning.** Every Maven run prints a warning about failing to reach `repository.apache.org/snapshots`. It isn't from this pom (there are no snapshot repos here), so it must come from the Maven setup on this machine. The build and tests still pass. I've left it alone.
