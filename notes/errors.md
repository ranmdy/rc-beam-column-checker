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

**My column interaction doesn't match the JRC chart reading.** (Resolved on 2026-12-10, see below.) For column B2 the report reads mu = 0.086, nu = 0.877 off a Zilch and Zehetmaier chart (d1/h = 0.10) and gets omega_tot = 0.20, i.e. As = 2299 mm2. My parabola-rectangle model with omega = 0.20 gives mu = 0.115 at nu = 0.877, which is about a third more capacity than the chart reading implies. A throwaway Python script with a different root search and 400 strips gives the same answer, so I don't think it's an integration problem. Rough sanity check: drawing a straight line between the balanced point and the squash load gives about mu = 0.08, and the real curve bulges outward from that line, so 0.115 seems plausible to me. Possible causes: a misread chart in the report (it has other slips), a chart drawn with a different convention than I assume, or something I'm missing. I haven't been able to check the original chart. For now the test only checks that the 8H20 the report provides carries its 214.8 kNm, plus my own MRd value. If I get hold of a proper EC2 interaction chart I'll recheck this.

**JUnit version.** The local Maven cache only had JUnit 6.0.3, but I wanted JUnit 5 for this, so I pinned `junit-jupiter` 5.11.4 and let Maven download it. No problem after that.

**Offline build failed on the jar plugin.** `mvn -o package` failed because maven-jar-plugin 3.4.2 had never been downloaded. 3.4.1 was already in `~/.m2`, so I pinned that instead. Builds fine now.

**OPEN (harmless): apache.snapshots timeout warning.** Every Maven run prints a warning about failing to reach `repository.apache.org/snapshots`. It isn't from this pom (there are no snapshot repos here), so it must come from the Maven setup on this machine. The build and tests still pass. I've left it alone.

## 2026-12-10

**Column interaction vs the JRC chart: the chart reading is wrong, not my model.** Comparing two numerical models only tells me they agree with each other, so I wanted a point I could work out exactly by hand. A good one is the strain state with the neutral axis right at the bottom face (x = h): top fibre at 3.5 per mil, zero at the bottom. Every EC2 interaction chart passes through it, whoever drew it.

Using the report's own numbers (500 x 500, fcd = 20, fyd = 435, d1 = 46, omega = 0.20 so As = 2299 mm2, half in each face):

- concrete: parabola-rectangle block factors at 3.5 per mil are alpha_R = 17/21 and k_a = 99/238, so Fc = 0.8095 x 500 x 500 x 20 = 4047.6 kN acting 208 mm from the top. Moment about mid-depth = 170.1 kNm
- top bars: strain 0.0035 x 454/500 = 0.00318 > yield, so 434.8 - 20 (displaced concrete) = 414.8 MPa, giving 1149.5 x 414.8 = 476.8 kN and 97.3 kNm
- bottom bars: strain 0.0035 x 46/500 = 0.000322, so 64.4 - 5.9 = 58.5 MPa, giving 67.2 kN and -13.7 kNm
- total: N = 4591.6 kN (nu = 0.918) and M = 253.6 kNm (mu = 0.101)

So the omega = 0.20 curve passes through (nu 0.918, mu 0.101). Above the balanced point (nu around 0.4) mu only goes up as nu comes down. At the column's nu = 0.877 the curve must therefore be above 0.101. It can't be at the 0.086 the report reads off. Leaving out the displaced-concrete deduction, as some charts do, only makes the moment bigger. My strip model gives mu = 0.115 there, which fits.

Read consistently, mu = 0.086 at nu = 0.877 needs only omega of about 0.12 (As about 1340 mm2), not 0.20. My best guess is that the wrong curve was read off the chart, but I can't prove that without seeing the original chart. Either way the report's 8H20 is on the safe side. Its design moment of 214.8 kNm is also inflated by the e2 and e0 slips noted above.

The fix on my side was only to pin this down in a test: `handPointWithNeutralAxisAtBottomFace` checks the Java section model against the closed-form point above (within 0.3%, from the 200-strip integration). The working is also in `notes/hand-checks.md`. Closing this one.

## 2026-12-25

Last round of checks on the README, hand-checks and clause numbers before leaving the project for now.

**Missing UK span/depth ceiling.** While looking up the 1.5 limit on 310/sigma_s (Concrete Centre deflection page, also repeated on Structville and Tekla's reference page) I found that the UK annex also caps the absolute span/depth at 40K (Table NA.5, as quoted on those pages). I hadn't coded it, so a very lightly loaded beam could be allowed an l/d of several hundred. Added a `spanDepthMaxPerK` setting to `Materials` (40 under `uk`, none under `recommended`) and a test, `spanDepthCappedAt40KUnderUkAnnex`. The example output didn't change. I only have this from web pages quoting the annex, not the annex itself.

**README overstated T-beam support.** It said a flanged beam could be checked by entering the flange width as b. That is fine for bending (I do it in the JRC mid-span test) but shear, links and minimum steel use b as the web width, so a T-beam would come out unconservative. The README now says rectangular beams only.

**Clause numbers I couldn't back up.** I had quoted 5.6.3(2) for the x/d ≤ 0.45 limit, 5.8.8.3(2) to (4) for d, Kr and K_phi, and expression 5.32 for M0e. I couldn't confirm those sub-clauses, and a web search put the 0.45 limit under 5.6.2 as often as 5.6.3. I took the sub-clause numbers out of the README and code comments rather than leave guesses in. Clauses I did confirm against the JRC report or know well (3.1.7, 6.1(4), 9.2.1.1, 9.5.2, 7.4.2, 6.2.2, 6.2.3, 5.8.3.1) stay.

**Smaller README fixes.** The exit code note was wrong for a member with a missing key: that prints the reason, counts as a failed member and exits 1, not 2. Test count updated from 32 to 33. The 2026-12-10 entry gave the top-bar force as 477.0 kN against 476.8 kN in hand-checks.md, because one used fyd = 435 and the other 434.8. Made them agree.

**Where it stands.** `mvn test` passes (33 tests) and the README example output matches a real run. Open items are listed under "Status and next steps" in the README. The only entry in this log still open is the harmless apache.snapshots warning.
