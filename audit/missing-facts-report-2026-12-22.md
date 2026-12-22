# RED Astronomy — Objects Without 5 Genuine Interesting Facts (or With Placeholder Facts)

Audit date: 2026-12-22 · Code audited: commit `c514d0c7e161ec07d21932b5244b5053cb26fba7` (branch `arena/b49fc015-lm-arena`) · Method: source-level reconstruction of the canonical merge and the detail-modal rendered-facts path (`audit/facts_audit_2026-12-22.py`); full per-object data in `audit/facts-audit-2026-12-22.json`.

## Answer in one page

- Canonical objects checked (every object reachable through `CanonicalAstroCatalog.getAllCanonicalObjects()` / `AstronomyCatalog.getAllObjects()`): **632** (deep-sky: 239, other: 393). This matches `ContentIntegrityAuditTest`'s current expectation of 632 and `DeepSkyFactCoverageTest`'s 239 deep-sky objects.
- Objects whose main information page (`ObjectDetailModal`) renders **fewer than 5 facts** in English or Persian: **21** (all have 3 facts; none have 0 in either language).
- Objects whose 5 "facts" are **templated placeholder catalog restatements**, not object-specific interesting facts: **296** — all of them are the generated Yale Bright Star (BSC5) named-star entries listed in Table 2.
- **Total unique objects failing the "5 genuine interesting facts" check on the main information page: 317** (Tables 1 + 2 below; the two groups do not overlap).
- Passing objects (5 rendered facts in both languages, no templated-placeholder pattern detected): **315**.
- Separate page-level discrepancy (not counted above): on the *satellite* detail page (`SatelliteDetailScreen`, which hard-caps shown facts with `take(3)`), all 4 static satellites show only 3 facts — including the ISS, which does show 5 on the main modal page. See Table 3.

### How "rendered facts" were counted

For each canonical object, in each language independently, exactly as the app does: `toCelestialObject` maps `funFacts` if non-empty else `verifiedFacts`; `ObjectDetailModal` shows those if non-empty, otherwise (non-deep-sky only) falls back to `PhysicalData.getCoolFacts*` (`coolFactsMap`, then `ExtendedFactCatalog`: ConstellationFacts / MeteorShowerFacts / AsterismFacts / StarFacts). Deep-sky objects get no fallback — empty means no facts card.

### How "placeholder" was detected (not just counted)

- **Count check:** rendered EN/FA counts < 5.
- **Template check:** each fact was reduced to a skeleton (object names and catalog designations removed, then — the stricter test the existing unit test does *not* do — all numbers and HR/HD-style identifiers removed). Facts were then grouped across objects. An object is flagged templated when ≥3 of its facts share a skeleton with ≥20 other objects in *both* languages. This catches slot-filled boilerplate that looks unique only because the catalog numbers differ.
- **Wrong-data check (BSC stars):** the B‑V value stated in fact 3 was compared with the B‑V value in the same object's own description.
- Prior state for comparison: `audit/findings.md` + `audit/union_list.json` describe an older 336-object union (315×5 facts, 21×3 facts) and claim 0 placeholder objects. That audit predates the 296 BSC named stars: 336 + 296 = 632, the current union in `ContentIntegrityAuditTest`. The BSC entries slipped past the old checks because their banned-phrase list and name-only skeleton never matched the BSC sentence frames, and the numbers (HR/HD/magnitude/coordinates) make every BSC fact string technically unique.

---

## Table 1 — Fewer than 5 facts on the main information page (21 objects)

All 21 render exactly 3 facts in English and 3 in Persian. The first 18 deep-sky objects are also the partial-coverage ledger in `DeepSkyFactCoverageTest`/`ContentIntegrityAuditTest` (`auditedSparseFactLedger`); the 3 satellites are the rest of that ledger.

| # | Canonical ID | Name (EN) | Name (FA) | Type | EN facts | FA facts | Facts source |
|---:|---|---|---|---|---:|---:|---|
| 1 | `dso_ngc_147` | NGC 147 | کهکشان بیضوی (NGC 147) | GALAXY | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 2 | `dso_ngc_185` | NGC 185 | کهکشان بیضوی (NGC 185) | GALAXY | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 3 | `dso_ngc_2403` | NGC 2403 | کهکشان مارپیچی (NGC 2403) | GALAXY | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 4 | `dso_ngc_40` | Bow-Tie Nebula (NGC 40) | سحابی پاپیون (NGC 40) | NEBULA | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 5 | `dso_ngc_4244` | NGC 4244 | کهکشان مارپیچی (NGC 4244) | GALAXY | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 6 | `dso_ngc_4449` | NGC 4449 | کهکشان نامنظم (NGC 4449) | GALAXY | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 7 | `dso_ngc_457` | Owl Cluster (NGC 457) | خوشه جغد (NGC 457) | STAR_CLUSTER | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 8 | `dso_ngc_6543` | Cat's Eye Nebula (NGC 6543) | سحابی چشم گربه (NGC 6543) | NEBULA | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 9 | `dso_ngc_663` | NGC 663 | خوشه باز (NGC 663) | STAR_CLUSTER | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 10 | `dso_ngc_6826` | Blinking Planetary (NGC 6826) | سحابی سیاره‌نمای چشمک‌زن (NGC 6826) | NEBULA | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 11 | `dso_ngc_6946` | Fireworks Galaxy (NGC 6946) | کهکشان آتش‌بازی (NGC 6946) | GALAXY | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 12 | `dso_ngc_7000` | North America Nebula (NGC 7000) | سحابی آمریکای شمالی (NGC 7000) | NEBULA | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 13 | `dso_ngc_7243` | NGC 7243 | خوشه باز (NGC 7243) | STAR_CLUSTER | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 14 | `dso_ngc_7331` | NGC 7331 | کهکشان مارپیچی (NGC 7331) | GALAXY | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 15 | `dso_ngc_752` | NGC 752 | خوشه باز (NGC 752) | STAR_CLUSTER | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 16 | `dso_ngc_7662` | Blue Snowball (NGC 7662) | سحابی گلوله‌برفی آبی (NGC 7662) | NEBULA | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 17 | `dso_ngc_884` | Double Cluster (East) (NGC 884) | خوشه دوگانه شرقی (NGC 884) | STAR_CLUSTER | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 18 | `dso_ngc_891` | NGC 891 | کهکشان مارپیچی (NGC 891) | GALAXY | 3 | 3 | data/catalog/DeepSkyContent.kt |
| 19 | `sat_20580` | Hubble Space Telescope (HST) | تلسکوپ فضایی هابل | SATELLITE | 3 | 3 | astro_engine/SatelliteCatalog.kt |
| 20 | `sat_27386` | Envisat / Earth Observation Sat | ماهواره سنجش از دور انویسات | SATELLITE | 3 | 3 | astro_engine/SatelliteCatalog.kt |
| 21 | `sat_48274` | Tiangong Space Station (CSS) | ایستگاه فضایی تیانگونگ (چین) | SATELLITE | 3 | 3 | astro_engine/SatelliteCatalog.kt |

Notes:
- Deep-sky sparse (18): `dso_ngc_147`, `dso_ngc_185`, `dso_ngc_2403`, `dso_ngc_40`, `dso_ngc_4244`, `dso_ngc_4449`, `dso_ngc_457`, `dso_ngc_6543`, `dso_ngc_663`, `dso_ngc_6826`, `dso_ngc_6946`, `dso_ngc_7000`, `dso_ngc_7243`, `dso_ngc_7331`, `dso_ngc_752`, `dso_ngc_7662`, `dso_ngc_884`, `dso_ngc_891`.
- Satellites sparse in the canonical catalog/modal (3): `sat_20580` (Hubble Space Telescope (HST)), `sat_27386` (Envisat / Earth Observation Sat), `sat_48274` (Tiangong Space Station (CSS)).
- The 18 deep-sky sets are genuinely object-specific (hand-written in `DeepSkyContent.kt`, only 3 facts each); they fail on *count*, not placeholder quality.

## Table 2 — Placeholder/templated facts, count = 5 but not interesting facts (296 objects)

Every object below is a generated entry in `data/catalog/BscNamedStarCatalog.kt` ("Generated from `assets/ar/stars_bsc5.bin` + `assets/ar/star_names.txt`" — its own header). All 296 render the same five sentence frames, with only the catalog values substituted:

1. `Catalogued as HR <n> (HD <n>) in the Yale Bright Star Catalogue, 5th revised edition.`
2. `Apparent visual magnitude <mag>; spectral type <single letter> (HR <n>).`
3. `B-V colour index 1.03 (HR <n>).` — **1.03 for every one of the 296 stars, regardless of the star** (see mismatch count below).
4. `J2000 equatorial coordinates: right ascension <ra> deg, declination <dec> deg (HR <n>).` — repeats data already shown in the page's coordinates/description sections.
5. `BSC5 does not list a distance or temperature for HR <n>.` — a statement of missing data, identical for all 296.

Wrong-data proof: fact 3's B‑V (`1.03`) disagrees with the B‑V in the same star's own description for **285 of 296** stars. Only 2 stars coincidentally really are B‑V = 1.03 (`star_bsc_hr_951`, `star_bsc_hr_8974`), and for **9 further stars the description lists no B‑V at all** (BSC5 has none for them) yet fact 3 still asserts 1.03 (`star_bsc_hr_545`, `star_bsc_hr_595`, `star_bsc_hr_1949`, `star_bsc_hr_4374`, `star_bsc_hr_4826`, `star_bsc_hr_4969`, `star_bsc_hr_5505`, `star_bsc_hr_5977`, `star_bsc_hr_6369`). 285 + 2 + 9 = 296. The Persian facts replicate the same frames (including the same constant `1.03`), so both languages are placeholder text.

| # | Canonical ID | Star name (EN) | Star name (FA) | HR | HD | Mag | Spectral (as listed) | B‑V in description (own data) | B‑V in fact 3 |
|---:|---|---|---|---:|---:|---:|---|---:|---:|
| 1 | `star_bsc_hr_15` | Alpheratz | الفیراتز | 15 | 358 | 2.06 | B | -0.11 | 1.03 ≠ |
| 2 | `star_bsc_hr_39` | Algenib | الگینیب | 39 | 886 | 2.83 | B | -0.23 | 1.03 ≠ |
| 3 | `star_bsc_hr_74` | Deneb Kaitos Schemali | دینیب کایتوس سچیمالی | 74 | 1522 | 3.56 | K | 1.22 | 1.03 ≠ |
| 4 | `star_bsc_hr_99` | Ankaa | انکاا | 99 | 2261 | 2.39 | K | 1.09 | 1.03 ≠ |
| 5 | `star_bsc_hr_188` | Diphda | دیفدا | 188 | 4128 | 2.04 | G | 1.02 | 1.03 ≠ |
| 6 | `star_bsc_hr_219` | Achird | اچیرد | 219 | 4614 | 3.44 | F | 0.57 | 1.03 ≠ |
| 7 | `star_bsc_hr_264` | Navi | ناوی | 264 | 5394 | 2.47 | B | -0.15 | 1.03 ≠ |
| 8 | `star_bsc_hr_321` | Marfak | مارفاک | 321 | 6582 | 5.17 | G | 0.69 | 1.03 ≠ |
| 9 | `star_bsc_hr_334` | Dheneb | دهینیب | 334 | 6805 | 3.45 | K | 1.16 | 1.03 ≠ |
| 10 | `star_bsc_hr_337` | Mirach | میراچ | 337 | 6860 | 2.06 | M | 1.58 | 1.03 ≠ |
| 11 | `star_bsc_hr_343` | Marfark | مارفارک | 343 | 6961 | 4.33 | A | 0.17 | 1.03 ≠ |
| 12 | `star_bsc_hr_390` | Adhil | ادهیل | 390 | 8207 | 4.88 | K | 1.08 | 1.03 ≠ |
| 13 | `star_bsc_hr_403` | Ruchbah | روچباه | 403 | 8538 | 2.68 | A | 0.13 | 1.03 ≠ |
| 14 | `star_bsc_hr_437` | Kullat Nunu | کوللات نونو | 437 | 9270 | 3.62 | G | 0.97 | 1.03 ≠ |
| 15 | `star_bsc_hr_464` | Nembus | نیمبوس | 464 | 9927 | 3.57 | K | 1.28 | 1.03 ≠ |
| 16 | `star_bsc_hr_510` | Torcularis Septentrionalis | تورکولاریس سیپتینتریونالیس | 510 | 10761 | 4.26 | G | 0.96 | 1.03 ≠ |
| 17 | `star_bsc_hr_539` | Baten Kaitos | باتین کایتوس | 539 | 11353 | 3.73 | K | 1.14 | 1.03 ≠ |
| 18 | `star_bsc_hr_542` | Segin | سیگین | 542 | 11415 | 3.38 | B | -0.15 | 1.03 ≠ |
| 19 | `star_bsc_hr_544` | Mothallah | موثاللاه | 544 | 11443 | 3.41 | F | 0.49 | 1.03 ≠ |
| 20 | `star_bsc_hr_545` | Mesarthim | میسارثیم | 545 | 11503 | 4.83 | B | — (none listed) | 1.03 (asserted) |
| 21 | `star_bsc_hr_546` | Mesarthim (HR 546) | میسارثیم ۵۴۶ | 546 | 11502 | 4.75 | A | -0.04 | 1.03 ≠ |
| 22 | `star_bsc_hr_553` | Sheratan | شیراتان | 553 | 11636 | 2.64 | A | 0.13 | 1.03 ≠ |
| 23 | `star_bsc_hr_591` | Head of Hydrus | هیاد وف هیدروس | 591 | 12311 | 2.86 | F | 0.28 | 1.03 ≠ |
| 24 | `star_bsc_hr_595` | Alrescha | الریسچا | 595 | 12446 | 5.23 | A | — (none listed) | 1.03 (asserted) |
| 25 | `star_bsc_hr_596` | Alrescha (HR 596) | الریسچا ۵۹۶ | 596 | 12447 | 4.33 | A | 0.03 | 1.03 ≠ |
| 26 | `star_bsc_hr_603` | Almach | الماچ | 603 | 12533 | 2.26 | K | 1.37 | 1.03 ≠ |
| 27 | `star_bsc_hr_617` | Hamal | هامال | 617 | 12929 | 2 | K | 1.15 | 1.03 ≠ |
| 28 | `star_bsc_hr_681` | Mira | میرا | 681 | 14386 | 3.04 | M | 1.42 | 1.03 ≠ |
| 29 | `star_bsc_hr_804` | Kaffaljidhma | کاففالجیدهما | 804 | 16970 | 3.47 | A | 0.09 | 1.03 ≠ |
| 30 | `star_bsc_hr_834` | Miram | میرام | 834 | 17506 | 3.76 | K | 1.68 | 1.03 ≠ |
| 31 | `star_bsc_hr_850` | Angetenar | انگیتینار | 850 | 17824 | 4.75 | K | 0.91 | 1.03 ≠ |
| 32 | `star_bsc_hr_874` | Azha | ازها | 874 | 18322 | 3.89 | K | 1.11 | 1.03 ≠ |
| 33 | `star_bsc_hr_897` | Acamar | اکامار | 897 | 18622 | 3.24 | A | 0.14 | 1.03 ≠ |
| 34 | `star_bsc_hr_911` | Menkar | مینکار | 911 | 18884 | 2.53 | M | 1.64 | 1.03 ≠ |
| 35 | `star_bsc_hr_921` | Gorgonea Tertia | گورگونیا تیرتیا | 921 | 19058 | 3.39 | M | 1.65 | 1.03 ≠ |
| 36 | `star_bsc_hr_941` | Misam | میسام | 941 | 19476 | 3.8 | K | 0.98 | 1.03 ≠ |
| 37 | `star_bsc_hr_951` | Botein | بوتیین | 951 | 19787 | 4.35 | K | 1.03 | 1.03 = |
| 38 | `star_bsc_hr_963` | Fornacis | فورناکیس | 963 | 20010 | 3.87 | F | 0.52 | 1.03 ≠ |
| 39 | `star_bsc_hr_984` | Zibal | زیبال | 984 | 20320 | 4.8 | A | 0.23 | 1.03 ≠ |
| 40 | `star_bsc_hr_1084` | Ran | ران | 1084 | 22049 | 3.73 | K | 0.88 | 1.03 ≠ |
| 41 | `star_bsc_hr_1131` | Atik | اتیک | 1131 | 23180 | 3.83 | B | 0.05 | 1.03 ≠ |
| 42 | `star_bsc_hr_1136` | Rana | رانا | 1136 | 23249 | 3.54 | K | 0.92 | 1.03 ≠ |
| 43 | `star_bsc_hr_1140` | Celaeno | کیلاینو | 1140 | 23288 | 5.46 | B | -0.04 | 1.03 ≠ |
| 44 | `star_bsc_hr_1142` | Electra | یلیکترا | 1142 | 23302 | 3.7 | B | -0.11 | 1.03 ≠ |
| 45 | `star_bsc_hr_1145` | Taygeta | تایگیتا | 1145 | 23338 | 4.3 | B | -0.11 | 1.03 ≠ |
| 46 | `star_bsc_hr_1149` | Maia | مایا | 1149 | 23408 | 3.87 | B | -0.07 | 1.03 ≠ |
| 47 | `star_bsc_hr_1151` | Asterope | استیروپی | 1151 | 23432 | 5.76 | B | -0.04 | 1.03 ≠ |
| 48 | `star_bsc_hr_1152` | Sterope | ستیروپی | 1152 | 23441 | 6.43 | A | -0.02 | 1.03 ≠ |
| 49 | `star_bsc_hr_1156` | Merope | میروپی | 1156 | 23480 | 4.18 | B | -0.06 | 1.03 ≠ |
| 50 | `star_bsc_hr_1165` | Alcyone | الکیونی | 1165 | 23630 | 2.87 | B | -0.09 | 1.03 ≠ |
| 51 | `star_bsc_hr_1178` | Atlas | اتلاس | 1178 | 23850 | 3.63 | B | -0.09 | 1.03 ≠ |
| 52 | `star_bsc_hr_1180` | Pleione | پلییونی | 1180 | 23862 | 5.09 | B | -0.08 | 1.03 ≠ |
| 53 | `star_bsc_hr_1228` | Menkib | مینکیب | 1228 | 24912 | 4.04 | O | 0.01 | 1.03 ≠ |
| 54 | `star_bsc_hr_1231` | Zaurak | زاوراک | 1231 | 25025 | 2.95 | M | 1.59 | 1.03 ≠ |
| 55 | `star_bsc_hr_1298` | Beid | بیید | 1298 | 26574 | 4.04 | F | 0.33 | 1.03 ≠ |
| 56 | `star_bsc_hr_1325` | Keid | کیید | 1325 | 26965 | 4.43 | K | 0.82 | 1.03 ≠ |
| 57 | `star_bsc_hr_1346` | Hyadum I | هیادوم ی | 1346 | 27371 | 3.65 | K | 0.99 | 1.03 ≠ |
| 58 | `star_bsc_hr_1373` | Hyadum II | هیادوم یی | 1373 | 27697 | 3.76 | K | 0.98 | 1.03 ≠ |
| 59 | `star_bsc_hr_1409` | Ain | این | 1409 | 28305 | 3.53 | G | 1.01 | 1.03 ≠ |
| 60 | `star_bsc_hr_1464` | Theemin | ثییمین | 1464 | 29291 | 3.82 | G | 0.98 | 1.03 ≠ |
| 61 | `star_bsc_hr_1481` | Sceptrum | سکیپتروم | 1481 | 29503 | 3.87 | K | 1.09 | 1.03 ≠ |
| 62 | `star_bsc_hr_1543` | Tabit | تابیت | 1543 | 30652 | 3.19 | F | 0.45 | 1.03 ≠ |
| 63 | `star_bsc_hr_1577` | Kabdhilinan | کابدهیلینان | 1577 | 31398 | 2.69 | K | 1.53 | 1.03 ≠ |
| 64 | `star_bsc_hr_1605` | Haldus | هالدوس | 1605 | 31964 | 2.99 | F | 0.54 | 1.03 ≠ |
| 65 | `star_bsc_hr_1612` | Haedus | هایدوس | 1612 | 32068 | 3.75 | K | 1.22 | 1.03 ≠ |
| 66 | `star_bsc_hr_1641` | Hoedus II | هویدوس یی | 1641 | 32630 | 3.17 | B | -0.18 | 1.03 ≠ |
| 67 | `star_bsc_hr_1666` | Cursa | کورسا | 1666 | 33111 | 2.79 | A | 0.13 | 1.03 ≠ |
| 68 | `star_bsc_hr_1829` | Nihal | نیهال | 1829 | 36079 | 2.84 | G | 0.82 | 1.03 ≠ |
| 69 | `star_bsc_hr_1855` | Thabit | ثابیت | 1855 | 36512 | 4.62 | B | -0.26 | 1.03 ≠ |
| 70 | `star_bsc_hr_1865` | Arneb | ارنیب | 1865 | 36673 | 2.58 | F | 0.21 | 1.03 ≠ |
| 71 | `star_bsc_hr_1879` | Meissa | مییسسا | 1879 | 36861 | 3.54 | O | -0.18 | 1.03 ≠ |
| 72 | `star_bsc_hr_1880` | Meissa (HR 1880) | مییسسا ۱۸۸۰ | 1880 | 36862 | 5.61 | B | 0.04 | 1.03 ≠ |
| 73 | `star_bsc_hr_1899` | Nair Al Saif | نایر ال سایف | 1899 | 37043 | 2.77 | O | -0.24 | 1.03 ≠ |
| 74 | `star_bsc_hr_1910` | Tien Kwan | تیین کوان | 1910 | 37202 | 3 | B | -0.19 | 1.03 ≠ |
| 75 | `star_bsc_hr_1949` | Alnitak | النیتاک | 1949 | 37743 | 4.21 | B | — (none listed) | 1.03 (asserted) |
| 76 | `star_bsc_hr_1956` | Phact | فاکت | 1956 | 37795 | 2.64 | B | -0.12 | 1.03 ≠ |
| 77 | `star_bsc_hr_2040` | Wazn | وازن | 2040 | 39425 | 3.12 | K | 1.16 | 1.03 ≠ |
| 78 | `star_bsc_hr_2088` | Menkalinan | مینکالینان | 2088 | 40183 | 1.9 | A | 0.03 | 1.03 ≠ |
| 79 | `star_bsc_hr_2095` | Mahasim | ماهاسیم | 2095 | 40312 | 2.62 | A | -0.08 | 1.03 ≠ |
| 80 | `star_bsc_hr_2177` | Al Kurud | ال کورود | 2177 | 42167 | 5.02 | B | -0.11 | 1.03 ≠ |
| 81 | `star_bsc_hr_2216` | Propus | پروپوس | 2216 | 42995 | 3.28 | M | 1.60 | 1.03 ≠ |
| 82 | `star_bsc_hr_2282` | Furud | فورود | 2282 | 44402 | 3.02 | B | -0.19 | 1.03 ≠ |
| 83 | `star_bsc_hr_2286` | Tejat Posterior | تیجات پوستیریور | 2286 | 44478 | 2.88 | M | 1.64 | 1.03 ≠ |
| 84 | `star_bsc_hr_2421` | Alhena | الهینا | 2421 | 47105 | 1.93 | A | 0.00 | 1.03 ≠ |
| 85 | `star_bsc_hr_2473` | Mebsuta | میبسوتا | 2473 | 48329 | 2.98 | G | 1.40 | 1.03 ≠ |
| 86 | `star_bsc_hr_2484` | Alzir | الزیر | 2484 | 48737 | 3.36 | F | 0.43 | 1.03 ≠ |
| 87 | `star_bsc_hr_2650` | Mekbuda | میکبودا | 2650 | 52973 | 3.79 | F | 0.79 | 1.03 ≠ |
| 88 | `star_bsc_hr_2657` | Muliphein | مولیفیین | 2657 | 53244 | 4.12 | B | -0.12 | 1.03 ≠ |
| 89 | `star_bsc_hr_2693` | Wezen | ویزین | 2693 | 54605 | 1.84 | F | 0.68 | 1.03 ≠ |
| 90 | `star_bsc_hr_2777` | Wasat | واسات | 2777 | 56986 | 3.53 | F | 0.34 | 1.03 ≠ |
| 91 | `star_bsc_hr_2827` | Aludra | الودرا | 2827 | 58350 | 2.45 | B | -0.08 | 1.03 ≠ |
| 92 | `star_bsc_hr_2845` | Gomeisa | گومییسا | 2845 | 58715 | 2.9 | B | -0.09 | 1.03 ≠ |
| 93 | `star_bsc_hr_2890` | Castor | کاستور | 2890 | 60178 | 2.88 | A | 0.04 | 1.03 ≠ |
| 94 | `star_bsc_hr_2948` | Markab | مارکاب | 2948 | 61555 | 4.5 | B | -0.17 | 1.03 ≠ |
| 95 | `star_bsc_hr_3045` | Azmidiske | ازمیدیسکی | 3045 | 63700 | 3.34 | G | 1.24 | 1.03 ≠ |
| 96 | `star_bsc_hr_3165` | Naos | ناوس | 3165 | 66811 | 2.25 | O | -0.26 | 1.03 ≠ |
| 97 | `star_bsc_hr_3185` | Tureis | تورییس | 3185 | 67523 | 2.81 | F | 0.43 | 1.03 ≠ |
| 98 | `star_bsc_hr_3208` | Tegmine | تیگمینی | 3208 | 68257 | 5.63 | F | 0.54 | 1.03 ≠ |
| 99 | `star_bsc_hr_3209` | Tegmine (HR 3209) | تیگمینی ۳۲۰۹ | 3209 | 68256 | 6.02 | F | 0.54 | 1.03 ≠ |
| 100 | `star_bsc_hr_3249` | Altarf | التارف | 3249 | 69267 | 3.52 | K | 1.48 | 1.03 ≠ |
| 101 | `star_bsc_hr_3275` | Alsciaukat | السکیاوکات | 3275 | 70272 | 4.25 | K | 1.55 | 1.03 ≠ |
| 102 | `star_bsc_hr_3307` | Avior | اویور | 3307 | 71129 | 1.86 | K | 1.28 | 1.03 ≠ |
| 103 | `star_bsc_hr_3323` | Muscida | موسکیدا | 3323 | 71369 | 3.36 | G | 0.84 | 1.03 ≠ |
| 104 | `star_bsc_hr_3418` | Minchir | مینچیر | 3418 | 73471 | 4.44 | K | 1.21 | 1.03 ≠ |
| 105 | `star_bsc_hr_3449` | Asellus Borealis | اسیللوس بوریالیس | 3449 | 74198 | 4.66 | A | 0.02 | 1.03 ≠ |
| 106 | `star_bsc_hr_3461` | Asellus Australis | اسیللوس اوسترالیس | 3461 | 74442 | 3.94 | K | 1.08 | 1.03 ≠ |
| 107 | `star_bsc_hr_3547` | Hydrobius | هیدروبیوس | 3547 | 76294 | 3.11 | G | 1.00 | 1.03 ≠ |
| 108 | `star_bsc_hr_3569` | Talitha | تالیثا | 3569 | 76644 | 3.14 | A | 0.19 | 1.03 ≠ |
| 109 | `star_bsc_hr_3572` | Acubens | اکوبینس | 3572 | 76756 | 4.25 | A | 0.14 | 1.03 ≠ |
| 110 | `star_bsc_hr_3594` | Talitha Australis | تالیثا اوسترالیس | 3594 | 77327 | 3.6 | A | 0.00 | 1.03 ≠ |
| 111 | `star_bsc_hr_3634` | Suhail | سوهایل | 3634 | 78647 | 2.21 | K | 1.66 | 1.03 ≠ |
| 112 | `star_bsc_hr_3699` | Aspidiske | اسپیدیسکی | 3699 | 80404 | 2.25 | A | 0.18 | 1.03 ≠ |
| 113 | `star_bsc_hr_3731` | Al Minliar al Asad | ال مینلیار ال اساد | 3731 | 81146 | 4.46 | K | 1.23 | 1.03 ≠ |
| 114 | `star_bsc_hr_3748` | Alphard | الفارد | 3748 | 81797 | 1.98 | K | 1.44 | 1.03 ≠ |
| 115 | `star_bsc_hr_3773` | Alterf | التیرف | 3773 | 82308 | 4.31 | K | 1.54 | 1.03 ≠ |
| 116 | `star_bsc_hr_3775` | Sarir | ساریر | 3775 | 82328 | 3.17 | F | 0.46 | 1.03 ≠ |
| 117 | `star_bsc_hr_3852` | Subra | سوبرا | 3852 | 83808 | 3.52 | F | 0.49 | 1.03 ≠ |
| 118 | `star_bsc_hr_3873` | Ras Elased Australis | راس یلاسید اوسترالیس | 3873 | 84441 | 2.98 | G | 0.80 | 1.03 ≠ |
| 119 | `star_bsc_hr_3905` | Rasalas | راسالاس | 3905 | 85503 | 3.88 | K | 1.22 | 1.03 ≠ |
| 120 | `star_bsc_hr_4031` | Adhafera | ادهافیرا | 4031 | 89025 | 3.44 | F | 0.31 | 1.03 ≠ |
| 121 | `star_bsc_hr_4033` | Tania Borealis | تانیا بوریالیس | 4033 | 89021 | 3.45 | A | 0.03 | 1.03 ≠ |
| 122 | `star_bsc_hr_4057` | Algieba | الگییبا | 4057 | 89484 | 2.61 | K | 1.15 | 1.03 ≠ |
| 123 | `star_bsc_hr_4069` | Tania Australis | تانیا اوسترالیس | 4069 | 89758 | 3.05 | M | 1.59 | 1.03 ≠ |
| 124 | `star_bsc_hr_4247` | Praecipua | پرایکیپوا | 4247 | 94264 | 3.83 | K | 1.04 | 1.03 ≠ |
| 125 | `star_bsc_hr_4277` | Chalawan | چالاوان | 4277 | 95128 | 5.05 | G | 0.61 | 1.03 ≠ |
| 126 | `star_bsc_hr_4287` | Alkes | الکیس | 4287 | 95272 | 4.08 | K | 1.09 | 1.03 ≠ |
| 127 | `star_bsc_hr_4357` | Zosma | زوسما | 4357 | 97603 | 2.56 | A | 0.12 | 1.03 ≠ |
| 128 | `star_bsc_hr_4359` | Chertan | چیرتان | 4359 | 97633 | 3.34 | A | -0.01 | 1.03 ≠ |
| 129 | `star_bsc_hr_4374` | Alula Australis | الولا اوسترالیس | 4374 | 98230 | 4.87 | G | — (none listed) | 1.03 (asserted) |
| 130 | `star_bsc_hr_4375` | Alula Australis (HR 4375) | الولا اوسترالیس ۴۳۷۵ | 4375 | 98231 | 4.41 | G | 0.59 | 1.03 ≠ |
| 131 | `star_bsc_hr_4377` | Alula Borealis | الولا بوریالیس | 4377 | 98262 | 3.48 | K | 1.40 | 1.03 ≠ |
| 132 | `star_bsc_hr_4434` | Gianfar | گیانفار | 4434 | 100029 | 3.84 | M | 1.62 | 1.03 ≠ |
| 133 | `star_bsc_hr_4518` | Al Kaphrah | ال کافراه | 4518 | 102224 | 3.71 | K | 1.18 | 1.03 ≠ |
| 134 | `star_bsc_hr_4534` | Denebola | دینیبولا | 4534 | 102647 | 2.14 | A | 0.09 | 1.03 ≠ |
| 135 | `star_bsc_hr_4540` | Zavijava | زاویجاوا | 4540 | 102870 | 3.61 | F | 0.55 | 1.03 ≠ |
| 136 | `star_bsc_hr_4554` | Phecda | فیکدا | 4554 | 103287 | 2.44 | A | 0.00 | 1.03 ≠ |
| 137 | `star_bsc_hr_4609` | Tonatiuh | توناتیوه | 4609 | 104985 | 5.8 | G | 1.01 | 1.03 ≠ |
| 138 | `star_bsc_hr_4623` | Alchiba | الچیبا | 4623 | 105452 | 4.02 | F | 0.32 | 1.03 ≠ |
| 139 | `star_bsc_hr_4630` | Minkar | مینکار ۴۶۳۰ | 4630 | 105707 | 3 | K | 1.33 | 1.03 ≠ |
| 140 | `star_bsc_hr_4660` | Megrez | میگریز | 4660 | 106591 | 3.31 | A | 0.08 | 1.03 ≠ |
| 141 | `star_bsc_hr_4662` | Gienah | گییناه | 4662 | 106625 | 2.59 | B | -0.11 | 1.03 ≠ |
| 142 | `star_bsc_hr_4689` | Zaniah | زانیاه | 4689 | 107259 | 3.89 | A | 0.02 | 1.03 ≠ |
| 143 | `star_bsc_hr_4730` | Acrux | اکروکس | 4730 | 108248 | 1.33 | B | -0.24 | 1.03 ≠ |
| 144 | `star_bsc_hr_4757` | Algorab | الگوراب | 4757 | 108767 | 2.95 | B | -0.05 | 1.03 ≠ |
| 145 | `star_bsc_hr_4763` | Gacrux | گاکروکس | 4763 | 108903 | 1.63 | M | 1.59 | 1.03 ≠ |
| 146 | `star_bsc_hr_4764` | Gacrux (HR 4764) | گاکروکس ۴۷۶۴ | 4764 | 108925 | 6.42 | A | 0.16 | 1.03 ≠ |
| 147 | `star_bsc_hr_4785` | Chara | چارا | 4785 | 109358 | 4.26 | G | 0.59 | 1.03 ≠ |
| 148 | `star_bsc_hr_4786` | Kraz | کراز | 4786 | 109379 | 2.65 | G | 0.89 | 1.03 ≠ |
| 149 | `star_bsc_hr_4825` | Porrima | پورریما | 4825 | 110379 | 3.65 | F | 0.36 | 1.03 ≠ |
| 150 | `star_bsc_hr_4826` | Porrima (HR 4826) | پورریما ۴۸۲۶ | 4826 | 110380 | 3.68 | F | — (none listed) | 1.03 (asserted) |
| 151 | `star_bsc_hr_4853` | Mimosa | میموسا | 4853 | 111123 | 1.25 | B | -0.23 | 1.03 ≠ |
| 152 | `star_bsc_hr_4910` | Auva | اووا | 4910 | 112300 | 3.38 | M | 1.58 | 1.03 ≠ |
| 153 | `star_bsc_hr_4915` | Chara (HR 4915) | چارا ۴۹۱۵ | 4915 | 112413 | 2.9 | A | -0.12 | 1.03 ≠ |
| 154 | `star_bsc_hr_4932` | Vindemiatrix | ویندیمیاتریکس | 4932 | 113226 | 2.83 | G | 0.94 | 1.03 ≠ |
| 155 | `star_bsc_hr_4968` | Diadem | دیادیم | 4968 | 114378 | 5.22 | F | 0.45 | 1.03 ≠ |
| 156 | `star_bsc_hr_4969` | Diadem (HR 4969) | دیادیم ۴۹۶۹ | 4969 | 114379 | 5.22 | F | — (none listed) | 1.03 (asserted) |
| 157 | `star_bsc_hr_5055` | Mizar | میزار | 5055 | 116657 | 3.95 | A | 0.13 | 1.03 ≠ |
| 158 | `star_bsc_hr_5062` | Alcor | الکور | 5062 | 116842 | 4.01 | A | 0.16 | 1.03 ≠ |
| 159 | `star_bsc_hr_5107` | Heze | هیزی | 5107 | 118098 | 3.37 | A | 0.11 | 1.03 ≠ |
| 160 | `star_bsc_hr_5235` | Muphrid | موفرید | 5235 | 121370 | 2.68 | G | 0.58 | 1.03 ≠ |
| 161 | `star_bsc_hr_5288` | Menkent | مینکینت | 5288 | 123139 | 2.06 | K | 1.01 | 1.03 ≠ |
| 162 | `star_bsc_hr_5291` | Thuban | ثوبان | 5291 | 123299 | 3.65 | A | -0.05 | 1.03 ≠ |
| 163 | `star_bsc_hr_5338` | Syrma | سیرما | 5338 | 124850 | 4.08 | F | 0.52 | 1.03 ≠ |
| 164 | `star_bsc_hr_5350` | Asellus Secundus | اسیللوس سیکوندوس | 5350 | 125161 | 4.75 | A | 0.20 | 1.03 ≠ |
| 165 | `star_bsc_hr_5404` | Asellus Primus | اسیللوس پریموس | 5404 | 126660 | 4.05 | F | 0.50 | 1.03 ≠ |
| 166 | `star_bsc_hr_5435` | Seginus | سیگینوس | 5435 | 127762 | 3.03 | A | 0.19 | 1.03 ≠ |
| 167 | `star_bsc_hr_5487` | Rijl al Awwa | ریجل ال اووا | 5487 | 129502 | 3.88 | F | 0.38 | 1.03 ≠ |
| 168 | `star_bsc_hr_5505` | Izar | یزار | 5505 | 129988 | 5.12 | A | — (none listed) | 1.03 (asserted) |
| 169 | `star_bsc_hr_5506` | Izar (HR 5506) | یزار ۵۵۰۶ | 5506 | 129989 | 2.7 | K | 0.97 | 1.03 ≠ |
| 170 | `star_bsc_hr_5531` | Zubenelgenubi | زوبینیلگینوبی | 5531 | 130841 | 2.75 | A | 0.15 | 1.03 ≠ |
| 171 | `star_bsc_hr_5533` | Merga | میرگا | 5533 | 130945 | 5.74 | F | 0.48 | 1.03 ≠ |
| 172 | `star_bsc_hr_5563` | Kochab | کوچاب | 5563 | 131873 | 2.08 | K | 1.47 | 1.03 ≠ |
| 173 | `star_bsc_hr_5586` | Zuben-el-Akribi | زوبین-یل-اکریبی | 5586 | 132742 | 4.92 | B | 0.00 | 1.03 ≠ |
| 174 | `star_bsc_hr_5602` | Nekkar | نیککار | 5602 | 133208 | 3.5 | G | 0.97 | 1.03 ≠ |
| 175 | `star_bsc_hr_5603` | Brachium | براچیوم | 5603 | 133216 | 3.29 | M | 1.70 | 1.03 ≠ |
| 176 | `star_bsc_hr_5671` | Gatria | گاتریا | 5671 | 135382 | 2.89 | A | 0.00 | 1.03 ≠ |
| 177 | `star_bsc_hr_5685` | Zubeneschamali | زوبینیسچامالی | 5685 | 135742 | 2.61 | B | -0.11 | 1.03 ≠ |
| 178 | `star_bsc_hr_5733` | Alkalurops | الکالوروپس | 5733 | 137391 | 4.31 | F | 0.31 | 1.03 ≠ |
| 179 | `star_bsc_hr_5735` | Pherkad | فیرکاد | 5735 | 137422 | 3.05 | A | 0.05 | 1.03 ≠ |
| 180 | `star_bsc_hr_5744` | Edasich | یداسیچ | 5744 | 137759 | 3.29 | K | 1.16 | 1.03 ≠ |
| 181 | `star_bsc_hr_5747` | Nusakan | نوساکان | 5747 | 137909 | 3.68 | F | 0.28 | 1.03 ≠ |
| 182 | `star_bsc_hr_5787` | Zuben-el-Akrab | زوبین-یل-اکراب | 5787 | 138905 | 3.91 | G | 1.01 | 1.03 ≠ |
| 183 | `star_bsc_hr_5793` | Alphecca | الفیککا | 5793 | 139006 | 2.23 | A | -0.02 | 1.03 ≠ |
| 184 | `star_bsc_hr_5854` | Unukalhai | ونوکالهای | 5854 | 140573 | 2.65 | K | 1.17 | 1.03 ≠ |
| 185 | `star_bsc_hr_5867` | Chow | چوو | 5867 | 141003 | 3.67 | A | 0.06 | 1.03 ≠ |
| 186 | `star_bsc_hr_5897` | Betria | بیتریا | 5897 | 141891 | 2.85 | F | 0.29 | 1.03 ≠ |
| 187 | `star_bsc_hr_5953` | Dschubba | دسچوببا | 5953 | 143275 | 2.32 | B | -0.12 | 1.03 ≠ |
| 188 | `star_bsc_hr_5977` | Graffias | گراففیاس | 5977 | 144069 | 5.07 | F | — (none listed) | 1.03 (asserted) |
| 189 | `star_bsc_hr_5978` | Graffias (HR 5978) | گراففیاس ۵۹۷۸ | 5978 | 144070 | 4.77 | F | 0.47 | 1.03 ≠ |
| 190 | `star_bsc_hr_5984` | Acrab | اکراب | 5984 | 144217 | 2.62 | B | -0.07 | 1.03 ≠ |
| 191 | `star_bsc_hr_6008` | Marfik | مارفیک | 6008 | 145001 | 5 | G | 0.95 | 1.03 ≠ |
| 192 | `star_bsc_hr_6026` | Jabbah | جابباه | 6026 | 145501 | 6.3 | B | 0.13 | 1.03 ≠ |
| 193 | `star_bsc_hr_6027` | Jabbah (HR 6027) | جابباه ۶۰۲۷ | 6027 | 145502 | 4.01 | B | 0.04 | 1.03 ≠ |
| 194 | `star_bsc_hr_6056` | Yed Prior | یید پریور | 6056 | 146051 | 2.74 | M | 1.58 | 1.03 ≠ |
| 195 | `star_bsc_hr_6075` | Yed Posterior | یید پوستیریور | 6075 | 146791 | 3.24 | G | 0.96 | 1.03 ≠ |
| 196 | `star_bsc_hr_6084` | Al Niyat | ال نییات | 6084 | 147165 | 2.89 | B | 0.13 | 1.03 ≠ |
| 197 | `star_bsc_hr_6117` | Kajam | کاجام | 6117 | 148112 | 4.57 | B | 0.00 | 1.03 ≠ |
| 198 | `star_bsc_hr_6148` | Kornephoros | کورنیفوروس | 6148 | 148856 | 2.77 | G | 0.94 | 1.03 ≠ |
| 199 | `star_bsc_hr_6149` | Marfik (HR 6149) | مارفیک ۶۱۴۹ | 6149 | 148857 | 3.82 | A | 0.01 | 1.03 ≠ |
| 200 | `star_bsc_hr_6165` | Alniyat | النییات | 6165 | 149438 | 2.82 | B | -0.25 | 1.03 ≠ |
| 201 | `star_bsc_hr_6217` | Atria | اتریا | 6217 | 150798 | 1.92 | K | 1.44 | 1.03 ≠ |
| 202 | `star_bsc_hr_6369` | Arrakis | ارراکیس | 6369 | 154905 | 5.83 | F | — (none listed) | 1.03 (asserted) |
| 203 | `star_bsc_hr_6370` | Arrakis (HR 6370) | ارراکیس ۶۳۷۰ | 6370 | 154906 | 5.8 | F | 0.48 | 1.03 ≠ |
| 204 | `star_bsc_hr_6378` | Sabik | سابیک | 6378 | 155125 | 2.43 | A | 0.06 | 1.03 ≠ |
| 205 | `star_bsc_hr_6396` | Aldhibain | الدهیباین | 6396 | 155763 | 3.17 | B | -0.12 | 1.03 ≠ |
| 206 | `star_bsc_hr_6406` | Rasalgethi | راسالگیثی | 6406 | 156014 | 3.48 | M | 1.44 | 1.03 ≠ |
| 207 | `star_bsc_hr_6410` | Sarin | سارین | 6410 | 156164 | 3.14 | A | 0.08 | 1.03 ≠ |
| 208 | `star_bsc_hr_6508` | Lesath | لیساث | 6508 | 158408 | 2.69 | B | -0.22 | 1.03 ≠ |
| 209 | `star_bsc_hr_6526` | Maasym | مااسیم | 6526 | 158899 | 4.41 | K | 1.44 | 1.03 ≠ |
| 210 | `star_bsc_hr_6536` | Rastaban | راستابان | 6536 | 159181 | 2.79 | G | 0.98 | 1.03 ≠ |
| 211 | `star_bsc_hr_6553` | Sargas | سارگاس | 6553 | 159532 | 1.87 | F | 0.40 | 1.03 ≠ |
| 212 | `star_bsc_hr_6555` | Kuma | کوما | 6555 | 159560 | 4.87 | A | 0.28 | 1.03 ≠ |
| 213 | `star_bsc_hr_6556` | Rasalhague | راسالهاگوی | 6556 | 159561 | 2.08 | A | 0.15 | 1.03 ≠ |
| 214 | `star_bsc_hr_6580` | Girtab | گیرتاب | 6580 | 160578 | 2.41 | B | -0.22 | 1.03 ≠ |
| 215 | `star_bsc_hr_6585` | Cervantes | کیروانتیس | 6585 | 160691 | 5.15 | G | 0.70 | 1.03 ≠ |
| 216 | `star_bsc_hr_6603` | Cebalrai | کیبالرای | 6603 | 161096 | 2.77 | K | 1.16 | 1.03 ≠ |
| 217 | `star_bsc_hr_6636` | Dsiban | دسیبان | 6636 | 162003 | 4.58 | F | 0.42 | 1.03 ≠ |
| 218 | `star_bsc_hr_6688` | Grumium | گرومیوم | 6688 | 163588 | 3.75 | K | 1.18 | 1.03 ≠ |
| 219 | `star_bsc_hr_6698` | Sinistra | سینیسترا | 6698 | 163917 | 3.34 | K | 0.99 | 1.03 ≠ |
| 220 | `star_bsc_hr_6705` | Eltanin | یلتانین | 6705 | 164058 | 2.23 | K | 1.52 | 1.03 ≠ |
| 221 | `star_bsc_hr_6746` | Alnasl | الناسل | 6746 | 165135 | 2.99 | K | 1.00 | 1.03 ≠ |
| 222 | `star_bsc_hr_6789` | Yildun | ییلدون | 6789 | 166205 | 4.36 | A | 0.02 | 1.03 ≠ |
| 223 | `star_bsc_hr_6859` | Kaus Media | کاوس میدیا | 6859 | 168454 | 2.7 | K | 1.38 | 1.03 ≠ |
| 224 | `star_bsc_hr_6879` | Kaus Australis | کاوس اوسترالیس | 6879 | 169022 | 1.85 | B | -0.03 | 1.03 ≠ |
| 225 | `star_bsc_hr_6903` | Alathfar | الاثفار | 6903 | 169702 | 5.12 | A | 0.03 | 1.03 ≠ |
| 226 | `star_bsc_hr_6913` | Kaus Borealis | کاوس بوریالیس | 6913 | 169916 | 2.81 | K | 1.04 | 1.03 ≠ |
| 227 | `star_bsc_hr_6945` | Fafnir | فافنیر | 6945 | 170693 | 4.82 | K | 1.19 | 1.03 ≠ |
| 228 | `star_bsc_hr_7106` | Sheliak | شیلیاک | 7106 | 174638 | 3.45 | B | 0.00 | 1.03 ≠ |
| 229 | `star_bsc_hr_7121` | Nunki | نونکی | 7121 | 175191 | 2.02 | B | -0.22 | 1.03 ≠ |
| 230 | `star_bsc_hr_7141` | Alya | الیا | 7141 | 175638 | 4.62 | A | 0.17 | 1.03 ≠ |
| 231 | `star_bsc_hr_7178` | Sulafat | سولافات | 7178 | 176437 | 3.24 | B | -0.05 | 1.03 ≠ |
| 232 | `star_bsc_hr_7194` | Ascella | اسکیللا | 7194 | 176687 | 2.6 | A | 0.08 | 1.03 ≠ |
| 233 | `star_bsc_hr_7228` | Polaris Australis | پولاریس اوسترالیس | 7228 | 177482 | 5.47 | F | 0.27 | 1.03 ≠ |
| 234 | `star_bsc_hr_7235` | Deneb el Okab | دینیب یل وکاب | 7235 | 177724 | 2.99 | A | 0.01 | 1.03 ≠ |
| 235 | `star_bsc_hr_7236` | Al Thalimain | ال ثالیماین | 7236 | 177756 | 3.44 | B | -0.09 | 1.03 ≠ |
| 236 | `star_bsc_hr_7254` | Alfecca Meridiana | الفیککا میریدیانا | 7254 | 178253 | 4.11 | A | 0.04 | 1.03 ≠ |
| 237 | `star_bsc_hr_7264` | Albaldah | البالداه | 7264 | 178524 | 2.89 | F | 0.35 | 1.03 ≠ |
| 238 | `star_bsc_hr_7298` | Aladfar | الادفار | 7298 | 180163 | 4.39 | B | -0.15 | 1.03 ≠ |
| 239 | `star_bsc_hr_7310` | Altais | التایس | 7310 | 180711 | 3.07 | G | 1.00 | 1.03 ≠ |
| 240 | `star_bsc_hr_7337` | Arkab Prior | ارکاب پریور | 7337 | 181454 | 4.01 | B | -0.10 | 1.03 ≠ |
| 241 | `star_bsc_hr_7343` | Arkab Posterior | ارکاب پوستیریور | 7343 | 181623 | 4.29 | F | 0.34 | 1.03 ≠ |
| 242 | `star_bsc_hr_7348` | Rukbat | روکبات | 7348 | 181869 | 3.97 | B | -0.10 | 1.03 ≠ |
| 243 | `star_bsc_hr_7405` | Lucida Anseris | لوکیدا انسیریس | 7405 | 183439 | 4.44 | M | 1.50 | 1.03 ≠ |
| 244 | `star_bsc_hr_7447` | Al Thalimain (HR 7447) | ال ثالیماین ۷۴۴۷ | 7447 | 184930 | 4.36 | B | -0.08 | 1.03 ≠ |
| 245 | `star_bsc_hr_7462` | Alsafi | السافی | 7462 | 185144 | 4.68 | K | 0.79 | 1.03 ≠ |
| 246 | `star_bsc_hr_7479` | Sham | شام | 7479 | 185758 | 4.37 | G | 0.78 | 1.03 ≠ |
| 247 | `star_bsc_hr_7525` | Tarazed | تارازید | 7525 | 186791 | 2.72 | K | 1.52 | 1.03 ≠ |
| 248 | `star_bsc_hr_7528` | Al Fawaris | ال فاواریس | 7528 | 186882 | 2.87 | B | -0.03 | 1.03 ≠ |
| 249 | `star_bsc_hr_7582` | Tyl | تیل | 7582 | 188119 | 3.83 | G | 0.89 | 1.03 ≠ |
| 250 | `star_bsc_hr_7595` | Libertas | لیبیرتاس | 7595 | 188310 | 4.71 | G | 1.05 | 1.03 ≠ |
| 251 | `star_bsc_hr_7597` | Terebellum | تیریبیللوم | 7597 | 188376 | 4.7 | G | 0.75 | 1.03 ≠ |
| 252 | `star_bsc_hr_7602` | Alshain | الشاین | 7602 | 188512 | 3.71 | G | 0.86 | 1.03 ≠ |
| 253 | `star_bsc_hr_7747` | Al Giedi | ال گییدی | 7747 | 192876 | 4.24 | G | 1.07 | 1.03 ≠ |
| 254 | `star_bsc_hr_7754` | Algedi | الگیدی | 7754 | 192947 | 3.57 | G | 0.94 | 1.03 ≠ |
| 255 | `star_bsc_hr_7773` | Alshat | الشات | 7773 | 193432 | 4.76 | B | -0.05 | 1.03 ≠ |
| 256 | `star_bsc_hr_7776` | Dabih | دابیه | 7776 | 193495 | 3.08 | F | 0.79 | 1.03 ≠ |
| 257 | `star_bsc_hr_7790` | Peacock | پیاکوکک | 7790 | 193924 | 1.94 | B | -0.20 | 1.03 ≠ |
| 258 | `star_bsc_hr_7814` | Okul | وکول | 7814 | 194636 | 5.25 | B | -0.07 | 1.03 ≠ |
| 259 | `star_bsc_hr_7851` | Ruchba | روچبا | 7851 | 195774 | 5.44 | M | 1.55 | 1.03 ≠ |
| 260 | `star_bsc_hr_7852` | Deneb Dulfim | دینیب دولفیم | 7852 | 195810 | 4.03 | B | -0.13 | 1.03 ≠ |
| 261 | `star_bsc_hr_7882` | Rotanev | روتانیو | 7882 | 196524 | 3.63 | F | 0.44 | 1.03 ≠ |
| 262 | `star_bsc_hr_7906` | Sualocin | سوالوکین | 7906 | 196867 | 3.77 | B | -0.06 | 1.03 ≠ |
| 263 | `star_bsc_hr_7950` | Albali | البالی | 7950 | 198001 | 3.77 | A | 0.00 | 1.03 ≠ |
| 264 | `star_bsc_hr_8030` | Musica | موسیکا | 8030 | 199665 | 5.48 | G | 0.93 | 1.03 ≠ |
| 265 | `star_bsc_hr_8060` | Armus | ارموس | 8060 | 200499 | 4.84 | A | 0.17 | 1.03 ≠ |
| 266 | `star_bsc_hr_8131` | Kitalpha | کیتالفا | 8131 | 202447 | 3.92 | G | 0.53 | 1.03 ≠ |
| 267 | `star_bsc_hr_8162` | Alderamin | الدیرامین | 8162 | 203280 | 2.44 | A | 0.22 | 1.03 ≠ |
| 268 | `star_bsc_hr_8232` | Sadalsuud | سادالسوود | 8232 | 204867 | 2.91 | G | 0.83 | 1.03 ≠ |
| 269 | `star_bsc_hr_8238` | Alfirk | الفیرک | 8238 | 205021 | 3.23 | B | -0.22 | 1.03 ≠ |
| 270 | `star_bsc_hr_8260` | Kastra | کاسترا | 8260 | 205637 | 4.68 | B | -0.17 | 1.03 ≠ |
| 271 | `star_bsc_hr_8264` | Bunda | بوندا | 8264 | 205767 | 4.69 | A | 0.17 | 1.03 ≠ |
| 272 | `star_bsc_hr_8278` | Nashira | ناشیرا | 8278 | 206088 | 3.68 | F | 0.32 | 1.03 ≠ |
| 273 | `star_bsc_hr_8301` | Azelfafage | ازیلفافاگی | 8301 | 206672 | 4.67 | B | -0.12 | 1.03 ≠ |
| 274 | `star_bsc_hr_8308` | Enif | ینیف | 8308 | 206778 | 2.39 | K | 1.53 | 1.03 ≠ |
| 275 | `star_bsc_hr_8316` | Garnet Star | گارنیت ستار | 8316 | 206936 | 4.08 | M | 2.35 | 1.03 ≠ |
| 276 | `star_bsc_hr_8322` | Deneb Algedi | دینیب الگیدی | 8322 | 207098 | 2.87 | A | 0.29 | 1.03 ≠ |
| 277 | `star_bsc_hr_8353` | Aldhanab | الدهاناب | 8353 | 207971 | 3.01 | B | -0.12 | 1.03 ≠ |
| 278 | `star_bsc_hr_8414` | Sadalmelik | سادالمیلیک | 8414 | 209750 | 2.96 | G | 0.98 | 1.03 ≠ |
| 279 | `star_bsc_hr_8417` | Kurhah | کورهاه | 8417 | 209790 | 4.29 | A | 0.34 | 1.03 ≠ |
| 280 | `star_bsc_hr_8425` | Alnair | النایر | 8425 | 209952 | 1.74 | B | -0.13 | 1.03 ≠ |
| 281 | `star_bsc_hr_8450` | Biham | بیهام | 8450 | 210418 | 3.53 | A | 0.08 | 1.03 ≠ |
| 282 | `star_bsc_hr_8499` | Ancha | انچا | 8499 | 211391 | 4.16 | G | 0.98 | 1.03 ≠ |
| 283 | `star_bsc_hr_8518` | Sadachbia | ساداچبیا | 8518 | 212061 | 3.84 | A | -0.05 | 1.03 ≠ |
| 284 | `star_bsc_hr_8591` | Al Kalb al Rai | ال کالب ال رای | 8591 | 213798 | 5.5 | A | 0.06 | 1.03 ≠ |
| 285 | `star_bsc_hr_8610` | Situla | سیتولا | 8610 | 214376 | 5.03 | K | 1.14 | 1.03 ≠ |
| 286 | `star_bsc_hr_8634` | Homam | هومام | 8634 | 214923 | 3.4 | B | -0.09 | 1.03 ≠ |
| 287 | `star_bsc_hr_8650` | Matar | ماتار | 8650 | 215182 | 2.94 | G | 0.86 | 1.03 ≠ |
| 288 | `star_bsc_hr_8684` | Sadalbari | سادالباری | 8684 | 216131 | 3.48 | G | 0.93 | 1.03 ≠ |
| 289 | `star_bsc_hr_8709` | Skat | سکات | 8709 | 216627 | 3.27 | A | 0.05 | 1.03 ≠ |
| 290 | `star_bsc_hr_8729` | Helvetios | هیلویتیوس | 8729 | 217014 | 5.49 | G | 0.67 | 1.03 ≠ |
| 291 | `star_bsc_hr_8773` | Fum al Samakah | فوم ال ساماکاه | 8773 | 217891 | 4.53 | B | -0.12 | 1.03 ≠ |
| 292 | `star_bsc_hr_8775` | Scheat | سچیات | 8775 | 217906 | 2.42 | M | 1.67 | 1.03 ≠ |
| 293 | `star_bsc_hr_8781` | Markab (HR 8781) | مارکاب ۸۷۸۱ | 8781 | 218045 | 2.49 | B | -0.04 | 1.03 ≠ |
| 294 | `star_bsc_hr_8880` | Salm | سالم | 8880 | 220061 | 4.6 | A | 0.17 | 1.03 ≠ |
| 295 | `star_bsc_hr_8930` | Veritate | ویریتاتی | 8930 | 221345 | 5.22 | K | 1.02 | 1.03 ≠ |
| 296 | `star_bsc_hr_8974` | Errai | یررای | 8974 | 222404 | 3.21 | K | 1.03 | 1.03 = |

## Table 3 — Satellite detail page (`SatelliteDetailScreen`) shows only 3 facts for every static satellite

`SatelliteDetailScreen.kt` renders `satelliteItem.verifiedFacts*.take(3)` from `astro_engine/SatelliteCatalog.kt` — a different source from the canonical modal page. All four static satellites have only 3 facts in `SatelliteCatalog`, and the screen would cap at 3 anyway:

| SatelliteCatalog ID | NORAD | Canonical ID | Name (EN) | Facts on satellite detail page (EN/FA) | Facts on main modal page (EN/FA) |
|---|---:|---|---|---:|---:|
| `iss_zarya` | 25544 | `sat_25544` | ISS (International Space Station) | 3/3 | 5/5 |
| `tiangong` | 48274 | `sat_48274` | Tiangong Space Station (CSS) | 3/3 | 3/3 |
| `hubble` | 20580 | `sat_20580` | Hubble Space Telescope (HST) | 3/3 | 3/3 |
| `envisat` | 27386 | `sat_27386` | Envisat / Earth Observation Sat | 3/3 | 3/3 |

So the ISS (`sat_25544` / `iss_zarya`) is the one object that *does* have 5 facts on its main modal page but only 3 on its satellite information page. The other three (`sat_48274` Tiangong, `sat_20580` Hubble, `sat_27386` Envisat) are already in Table 1 under both pages.

---

## Appendix A — What passed

- 315 of 632 canonical objects render 5 facts in both languages with no templated-placeholder pattern by the criteria above: core Sun/Earth/Moon/planets/Jovian moons/Sgr A* (18 objects, `CanonicalAstroCatalog.kt`), the 39 hand-written bright stars in `StarFacts.kt` plus Sirius/Vega/Betelgeuse/Polaris in `PhysicalData.kt`, 20 constellations (`ConstellationFacts.kt`), 7 meteor showers (`MeteorShowerFacts.kt`), 7 asterisms (`AsterismFacts.kt`), and the deep-sky sets from `DeepSkyContent.kt` (hand) + `DeepSkyGeneratedFacts.kt` (205 sets) at 5 facts each — except the 18 sparse deep-sky sets in Table 1. These 315 passing objects are exactly the 315 objects the earlier 336-object audit (`audit/union_list.json`) classified as bucket A with 5 facts; every failure in Tables 1–2 is therefore either an already-known sparse set (21, unchanged) or one of the 296 BSC entries added since that audit. Exact cross-object duplicate facts: EN 0 group(s), FA 18 group(s) involving 39 objects — the Persian duplicates are mostly one shared, true-for-both-objects sentence each (e.g. the same discoverer in the same year, or the same rounded age/magnitude), with the other four facts object-specific; they are not counted as placeholder sets.
- Caveat on the deep-sky generated sets: several of them open with a shared *sentence frame* (identification + distance/magnitude in facts 1–2), but facts 3–5 and the values are object-specific (discoverer, structure, supernovae, clusters…). By the ≥3-templated-facts rule they are not classified as placeholder; at most 1 English fact per passing object falls in a ≥20-object skeleton group (21 objects), and at most 2 Persian facts (6 objects).

## Appendix B — Other placeholder/generic information elsewhere on the same pages (not counted in the main list)

These do not change the "5 facts" verdict above, but they are templated text shown on the same information pages:

- **BSC stars (the same 296 in Table 2):** description is one template — "Named star from the Yale Bright Star Catalogue…: V magnitude …, spectral type …, J2000 position …, B‑V colour index …" — and the observation tip is the identical generic sentence for all 296 ("Visible to the unaided eye under dark skies; exact visibility depends on local conditions."). Constellation is blank and distance is 0 for all of them, so their pages also show a 0.0 light-year distance display from the generic physical-properties fallback.
- **Engine deep-sky objects (224 canonical objects inserted from `astro_engine/DeepSkyCatalog.kt`):** the Persian description is generated from one template for every object — "<name> یک <type> در صورت فلکی <constellation> است و با شناسه‌های <designations> در فهرست‌های رصدی شناخته می‌شود." (`DeepSkyContent.persianDescriptionForEngineObject`), and the observation tip is the identical generic sentence in both languages for all of them ("Best observed from a dark-sky site with binoculars or a telescope when high above the horizon."). Their English descriptions are short per-object strings from the engine catalog. Affected IDs: `dso_c1`, `dso_c11`, `dso_c19`, `dso_c24`, `dso_c25`, `dso_c27`, `dso_c29`, `dso_c3`, `dso_c4`, `dso_c5`, `dso_c8`, `dso_m1`, `dso_m10`, `dso_m100`, `dso_m101`, `dso_m102`, `dso_m103`, `dso_m104`, `dso_m105`, `dso_m106`, `dso_m107`, `dso_m108`, `dso_m109`, `dso_m11`, `dso_m110`, `dso_m12`, `dso_m14`, `dso_m15`, `dso_m16`, `dso_m17`, `dso_m18`, `dso_m19`, `dso_m2`, `dso_m20`, `dso_m21`, `dso_m22`, `dso_m23`, `dso_m24`, `dso_m25`, `dso_m26`, `dso_m27`, `dso_m28`, `dso_m29`, `dso_m3`, `dso_m30`, `dso_m32`, `dso_m34`, `dso_m35`, `dso_m36`, `dso_m37`, `dso_m38`, `dso_m39`, `dso_m4`, `dso_m40`, `dso_m41`, `dso_m43`, `dso_m46`, `dso_m47`, `dso_m48`, `dso_m49`, `dso_m5`, `dso_m50`, `dso_m51`, `dso_m52`, `dso_m53`, `dso_m54`, `dso_m55`, `dso_m56`, `dso_m57`, `dso_m58`, `dso_m59`, `dso_m6`, `dso_m60`, `dso_m61`, `dso_m62`, `dso_m63`, `dso_m64`, `dso_m65`, `dso_m66`, `dso_m67`, `dso_m68`, `dso_m69`, `dso_m7`, `dso_m70`, `dso_m71`, `dso_m72`, `dso_m73`, `dso_m74`, `dso_m75`, `dso_m76`, `dso_m77`, `dso_m78`, `dso_m79`, `dso_m80`, `dso_m81`, `dso_m82`, `dso_m83`, `dso_m84`, `dso_m85`, `dso_m86`, `dso_m87`, `dso_m88`, `dso_m89`, `dso_m9`, `dso_m90`, `dso_m91`, `dso_m92`, `dso_m93`, `dso_m94`, `dso_m95`, `dso_m96`, `dso_m97`, `dso_m98`, `dso_m99`, `dso_ngc_1316`, `dso_ngc_1365`, `dso_ngc_147`, `dso_ngc_1499`, `dso_ngc_1528`, `dso_ngc_1535`, `dso_ngc_1647`, `dso_ngc_1817`, `dso_ngc_185`, `dso_ngc_1977`, `dso_ngc_1999`, `dso_ngc_2070`, `dso_ngc_2158`, `dso_ngc_2169`, `dso_ngc_2237`, `dso_ngc_2244`, `dso_ngc_2261`, `dso_ngc_2264`, `dso_ngc_2301`, `dso_ngc_2359`, `dso_ngc_2360`, `dso_ngc_2362`, `dso_ngc_2392`, `dso_ngc_2403`, `dso_ngc_2420`, `dso_ngc_2440`, `dso_ngc_2451`, `dso_ngc_246`, `dso_ngc_2477`, `dso_ngc_2506`, `dso_ngc_2516`, `dso_ngc_253`, `dso_ngc_2539`, `dso_ngc_2547`, `dso_ngc_2808`, `dso_ngc_281`, `dso_ngc_2903`, `dso_ngc_300`, `dso_ngc_3114`, `dso_ngc_3115`, `dso_ngc_3242`, `dso_ngc_3532`, `dso_ngc_3628`, `dso_ngc_3918`, `dso_ngc_40`, `dso_ngc_4244`, `dso_ngc_4449`, `dso_ngc_4565`, `dso_ngc_457`, `dso_ngc_4631`, `dso_ngc_4755`, `dso_ngc_5128`, `dso_ngc_5189`, `dso_ngc_55`, `dso_ngc_6025`, `dso_ngc_6067`, `dso_ngc_6087`, `dso_ngc_6124`, `dso_ngc_6231`, `dso_ngc_6242`, `dso_ngc_6302`, `dso_ngc_6369`, `dso_ngc_6397`, `dso_ngc_6543`, `dso_ngc_6572`, `dso_ngc_663`, `dso_ngc_6633`, `dso_ngc_6741`, `dso_ngc_6752`, `dso_ngc_6755`, `dso_ngc_6781`, `dso_ngc_6791`, `dso_ngc_6818`, `dso_ngc_6819`, `dso_ngc_6822`, `dso_ngc_6826`, `dso_ngc_6866`, `dso_ngc_6884`, `dso_ngc_6891`, `dso_ngc_6905`, `dso_ngc_6910`, `dso_ngc_6939`, `dso_ngc_6940`, `dso_ngc_6946`, `dso_ngc_6960`, `dso_ngc_6992`, `dso_ngc_7000`, `dso_ngc_7008`, `dso_ngc_7009`, `dso_ngc_7027`, `dso_ngc_7062`, `dso_ngc_7063`, `dso_ngc_7094`, `dso_ngc_7139`, `dso_ngc_7160`, `dso_ngc_7209`, `dso_ngc_7243`, `dso_ngc_7293`, `dso_ngc_7331`, `dso_ngc_7354`, `dso_ngc_7380`, `dso_ngc_7510`, `dso_ngc_752`, `dso_ngc_7662`, `dso_ngc_7686`, `dso_ngc_7789`, `dso_ngc_7790`, `dso_ngc_869`, `dso_ngc_884`, `dso_ngc_891`.
- **Generic derived physical properties:** `PhysicalData.getPhysicalProperties` has hand values only for 56 IDs in its `physicalMap`; every other object gets the type-level template (e.g. every galaxy: "50,000 to 150,000 light-years diameter / 100B to 500B Solar Masses"; every nebula/cluster similar fixed ranges; every star a diameter/mass *formula* derived from its magnitude). ASTERISM: 7; CONSTELLATION: 20; GALAXY: 65; GLOBULAR_CLUSTER: 35; METEOR_SHOWER: 7; NEBULA: 54; SATELLITE: 3; STAR: 335; STAR_CLUSTER: 81. This is the "derived physical properties" section, so it is presented as derived — but the numbers are not object-specific measurements.

## Appendix C — Dynamic / rendering-only objects (outside the 632-object canonical database)

- **Starlink train (transient, TLE-derived at runtime):** the train *leader* item carries 3 template facts with runtime values (span/altitude/attitude — `StarlinkTrainManager.buildStarlinkTrainInstance`); individual "pearl" member satellites carry **0 facts**, so their satellite detail page omits the facts section entirely. These are not static database objects and their count/identity changes with live TLEs.
- **AR rendering star pack (`assets/ar/stars_bsc5.bin`):** 8,404 BSC5 stars are packed for drawing the AR sky; 338 have names in `star_names.txt`. Only the 296 named BSC stars that are not already hand-curated stars became canonical objects with information pages (Table 2). The remaining packed stars are background rendering only and have no information page to audit.
- **Research log:** `docs/dso-content-research-log.md` referenced by the tests is absent from this checkout (tests fall back to the hard-coded sparse ledger quoted in Table 1). No BSC star appears in any research log in `docs/` or `audit/` — consistent with Table 2 being generated filler rather than researched facts.

## Files

- This report: `audit/missing-facts-report-2026-12-22.md`
- Reproducible audit script: `audit/facts_audit_2026-12-22.py`
- Machine-readable per-object results (all 632 objects, rendered EN/FA facts + providers): `audit/facts-audit-2026-12-22.json`
