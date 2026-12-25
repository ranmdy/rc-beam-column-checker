# Hand checks behind the unit tests

Units N, mm, MPa unless stated. fyd = 500 / 1.15 = 434.8. UK NA: fcd = 0.85 x 30 / 1.5 = 17.0 for C30/37.

The simple ones below are straight arithmetic. Anything that needs a neutral-axis search (column MRd values) I did in a separate throwaway Python script, not with the Java code: a 400-strip parabola-rectangle section, the same strain limits, and its own root search. Where both the rectangular block and parabola-rectangle were run, I note both.

## Beams

**Singly reinforced, UK NA.** b = 300, d = 450, MEd = 200 kNm.
K = 200e6 / (300 x 450^2 x 30) = 0.1097 (Concrete Centre form, K in terms of fck).
z = 450 [0.5 + sqrt(0.25 - 0.1097/1.134)] = 450 x 0.8914 = 401.1 < 0.95d.
As = 200e6 / (434.8 x 401.1) = 1147 mm2.
The code uses K in terms of fcd (0.1937) and z = 0.5d(1 + sqrt(1 - 2K)). Same number, as it should be since 1.134 = 2 x 0.567.

**Lever arm cap.** Same section, MEd = 50 kNm. K(fcd) = 0.0484, z/d = 0.975 uncapped, so 0.95d = 427.5 governs.
As = 50e6 / (434.8 x 427.5) = 269.0 mm2.

**Doubly reinforced, compression steel yielding.** b = 250, d = 440, d2 = 50, MEd = 300 kNm, C30 UK.
K = 300e6 / (250 x 440^2 x 17) = 0.365 > K' = 0.8 x 0.45 x (1 - 0.4 x 0.45) = 0.2952.
M' = 0.2952 x 250 x 440^2 x 17 = 242.9 kNm. x = 0.45d = 198, z = d - 0.4x = 360.8.
Strain at As2 = 0.0035 x (198 - 50) / 198 = 0.00262 > 434.8 / 200000 = 0.00217, so fsc = 434.8.
As2 = (300 - 242.9)e6 / (434.8 x 390) = 336.8 mm2.
As = 242.9e6 / (434.8 x 360.8) + 336.8 = 1548.4 + 336.8 = 1885.2 mm2.

**Doubly reinforced, compression steel elastic.** Same but d2 = 100.
Strain = 0.0035 x 98 / 198 = 0.001732, fsc = 346.5 MPa.
As2 = 57.11e6 / (346.5 x 340) = 484.8 mm2. As = 1548.4 + 484.8 x 346.5 / 434.8 = 1934.7 mm2.

**Span/depth continuity.** At rho = rho0 = sqrt(fck) x 1e-3, 7.16a gives K(11 + 1.5 sqrt(fck)) and 7.16b with rho' = 0 gives the same. For C30, K = 1: 11 + 1.5 x 5.477 = 19.22.

**Span/depth ceiling (UK annex).** 300 x 500, d = 450, MEd = 5 kNm gives As,req about 27 mm2 (K = 0.0048, z capped at 0.95d = 427.5, 5e6 / (434.8 x 427.5)). rho = 0.0002 is far below rho0 = 0.0055, so 7.16a gives a basic l/d in the hundreds. Ceiling 40K = 40 for a simple span. Actual 6000 / 450 = 13.3, so 13.3 / 40 = 0.333.

**Minimum steel.** C30: fctm = 0.30 x 30^(2/3) = 2.896. 0.26 x 2.896 / 500 = 0.00151 > 0.0013.
As,min = 0.00151 x 300 x 450 = 203.3 mm2.

**Shear links in the JRC example.** 2 legs of 6 mm at 175: 2 x 28.27 / 175 = 0.3231 mm2/mm. z = 0.9 x 372 = 334.8.
VRd,s = 0.3231 x 334.8 x 434.8 x 2.5 = 117.6 kN (> VEd = 115.5 kN, so the report's choice of links still works).

## Columns

**Squash load.** 300 x 300 C30 UK, 4H16 = 804.2 mm2. Steel at 0.002 strain = 400 MPa.
N = 17 x (90000 - 804.2) + 400 x 804.2 = 1516.3 + 321.7 = 1838.0 kN.

**Pure bending.** 300 x 500, 3H20 per face at 50 mm from each face, C30 UK, N = 0.
Python: MRd = 170.07 kNm (parabola-rectangle), 170.27 kNm (rectangular block).

**Short column.** 300 x 300, 4H16, d2 = 50, C30 UK, NEd = 1200 kN, end moments 40 and -20 kNm (double curvature), l0 = 3.0 m, phi_ef = 2.
lambda = 3000 x 3.464 / 300 = 34.64.
n = 1.2e6 / (90000 x 17) = 0.784. omega = 804.2 x 434.8 / (90000 x 17) = 0.2285.
A = 1 / (1 + 0.2 x 2) = 0.714, B = sqrt(1 + 2 x 0.2285) = 1.207, C = 1.7 - (-20/40) = 2.2.
lambda_lim = 20 x 0.714 x 1.207 x 2.2 / sqrt(0.784) = 42.84, so short.
ei = l0/400 = 7.5 mm. M02 = 40 + 1200 x 0.0075 = 49.0 kNm. NEd e0 = 1200 x 0.020 = 24 kNm. MEd = 49.0 kNm.
MRd at 1200 kN (Python) = 64.30 kNm. Utilisation 0.762.

**Slender column.** Same column with l0 = 6.0 m. lambda = 69.3 > 42.8.
Kr = (1.2285 - 0.784) / (1.2285 - 0.4) = 0.536.
beta = 0.35 + 30/200 - 69.3/150 = 0.0381, K_phi = 1 + 0.0381 x 2 = 1.076.
1/r = 0.536 x 1.076 x 0.002174 / (0.45 x 250) = 1.115e-5 per mm. e2 = 1.115e-5 x 6000^2 / 10 = 40.1 mm.
M2 = 1200 x 0.0401 = 48.2 kNm.
ei = 15 mm, so M02 = 40 + 18 = 58 kNm and M01 = -20 + 18 = -2 kNm.
M0e = max(0.6 x 58 + 0.4 x (-2), 0.4 x 58) = 34.0 kNm.
MEd = max(58, 34.0 + 48.2, -2 + 24.1, 24) = 82.2 kNm. Utilisation 82.2 / 64.3 = 1.28, fails.

**JRC column B2 with 8H20.** 500 x 500, fcd = 20, fyd = 435, d1 = 46, As = 2513 mm2 as two faces, NEd = 4384 kN.
Python: MRd = 303.5 kNm. See notes/errors.md for why this is well above what the report's chart reading implies.

**Closed-form point, neutral axis at the bottom face.** Same column with the report's omega = 0.20 (As = 2299 mm2), x = h = 500.
Concrete: alpha_R = 17/21, k_a = 99/238. Fc = 0.8095 x 500 x 500 x 20 = 4047.6 kN, centroid 0.416 x 500 = 208 mm from the top, M = 4047.6 x 0.042 = 170.1 kNm.
Top bars: strain 0.0035 x 454/500 = 0.00318, yields. Net 434.8 - 20 = 414.8 MPa. F = 1149.5 x 414.8 = 476.8 kN, M = 476.8 x 0.204 = 97.3 kNm.
Bottom bars: strain 0.0035 x 46/500 = 0.000322. Steel 64.4 MPa, concrete there 20 x (1 - 0.839^2) = 5.9 MPa, net 58.5 MPa. F = 67.2 kN, M = -13.7 kNm.
N = 4591.6 kN (nu 0.918), M = 253.6 kNm (mu 0.101).
