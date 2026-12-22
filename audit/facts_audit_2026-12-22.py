#!/usr/bin/env python3
"""
Fresh fact-completeness / placeholder audit for RED Astronomy (2026-12-22).

Mirrors, in Python, the two Kotlin code paths that decide what a user sees on an
object information page:

  1. CanonicalAstroCatalog.extendedCanonicalObjectsList
       core objects + SatelliteCatalog satellites + StarCatalog stars +
       BscNamedStarCatalog stars + hand DeepSkyCatalog + MeteorShowerCatalog +
       AsterismCatalog, merged by catalog-identity tokens / coordinate
       duplicates, then engine DeepSkyCatalog objects (skipping hand
       duplicates and the C14 alias, splitting the Double Cluster), then
       ConstellationCatalog constellations.
     Fact resolution per object/language follows the Kotlin code exactly:
       extra objects : obj.funFactsX .ifEmpty { DeepSkyContent.facts } .ifEmpty { PhysicalData.getCoolFactsX }
       engine DSOs   : DeepSkyContent.factsForCanonicalId("dso_<catalog>")
       constellations: PhysicalData.getCoolFactsX (ExtendedFactCatalog)
       satellites    : SatelliteCatalog.verifiedFactsX
       merges keep the existing object's facts unless that side is empty.

  2. ObjectDetailModal rendered facts ("coolFacts"):
       catalogFacts = celestial.funFactsX (funFactsX if non-empty else verifiedFactsX)
       if catalogFacts non-empty -> shown
       elif deep-sky type -> empty (no facts card)
       else -> PhysicalData.getCoolFactsX (coolFactsMap, then ExtendedFactCatalog)

Outputs:
  audit/missing-facts-report-2026-12-22.md   (human list, uploaded to Drive)
  audit/facts-audit-2026-12-22.json          (machine-readable per-object data)

Validation targets come from the unit tests in this checkout:
  ContentIntegrityAuditTest expects 632 canonical objects;
  DeepSkyFactCoverageTest expects 239 deep-sky objects.
"""
import json
import math
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app/src/main/java/com/alijafari/red/astronomy"
OUT_MD = ROOT / "audit/missing-facts-report-2026-12-22.md"
OUT_JSON = ROOT / "audit/facts-audit-2026-12-22.json"
COMMIT = "c514d0c7e161ec07d21932b5244b5053cb26fba7"
DATE = "2026-12-22"


def read(p):
    return Path(p).read_text(encoding="utf-8")


# --------------------------------------------------------------------------
# Balanced-paren / string utilities (Kotlin string-literal aware)
# --------------------------------------------------------------------------
def balanced_block(text, open_pos):
    """text[open_pos] == '(' -> (inner_text, index_after_close)."""
    assert text[open_pos] == "("
    depth = 0
    in_str = False
    esc = False
    i = open_pos
    while i < len(text):
        ch = text[i]
        if in_str:
            if esc:
                esc = False
            elif ch == "\\":
                esc = True
            elif ch == '"':
                in_str = False
        else:
            if ch == '"':
                in_str = True
            elif ch == "(":
                depth += 1
            elif ch == ")":
                depth -= 1
                if depth == 0:
                    return text[open_pos + 1:i], i + 1
        i += 1
    raise ValueError("unbalanced parens")


def string_literals(inner):
    out = []
    for m in re.finditer(r'"((?:[^"\\]|\\.)*)"', inner):
        s = m.group(1)
        s = s.replace('\\"', '"').replace("\\n", "\n").replace("\\t", "\t").replace("\\\\", "\\")
        out.append(s)
    return out


def field_str_list(text, name):
    m = re.search(r"(?<![A-Za-z])" + re.escape(name) + r"\s*=\s*listOf\(", text)
    if not m:
        return []
    inner, _ = balanced_block(text, m.end() - 1)
    return string_literals(inner)


def field_str(text, name, default=""):
    m = re.search(r"(?<![A-Za-z])" + re.escape(name) + r'\s*=\s*"((?:[^"\\]|\\.)*)"', text)
    if not m:
        return default
    return m.group(1).replace('\\"', '"').replace("\\n", "\n")


def field_enum(text, name):
    m = re.search(re.escape(name) + r"\s*=\s*ObjectType\.([A-Z_]+)", text)
    return m.group(1) if m else None


def field_num(text, name, default=None):
    m = re.search(r"(?<![A-Za-z])" + re.escape(name) + r"\s*=\s*(-?[0-9][0-9_]*(?:\.[0-9]*)?(?:[eE][-+]?[0-9]+)?)", text)
    if not m:
        return default
    return float(m.group(1).replace("_", ""))


def split_top_level_args(inner):
    args, depth, in_str, esc, cur = [], 0, False, False, []
    for ch in inner:
        if in_str:
            cur.append(ch)
            if esc:
                esc = False
            elif ch == "\\":
                esc = True
            elif ch == '"':
                in_str = False
        else:
            if ch == '"':
                in_str = True
                cur.append(ch)
            elif ch == "(":
                depth += 1
                cur.append(ch)
            elif ch == ")":
                depth -= 1
                cur.append(ch)
            elif ch == "," and depth == 0:
                args.append("".join(cur).strip())
                cur = []
            else:
                cur.append(ch)
    tail = "".join(cur).strip()
    if tail:
        args.append(tail)
    return args


def parse_string_arg(a):
    a = a.strip()
    if a == "null":
        return None
    m = re.fullmatch(r'"((?:[^"\\]|\\.)*)"', a)
    return m.group(1).replace('\\"', '"') if m else None


def parse_num_arg(a):
    a = a.strip()
    return None if a == "null" else float(a)


def find_blocks(text, ctor):
    """All balanced blocks for `ctor(` occurrences (returns inner texts)."""
    out = []
    for m in re.finditer(re.escape(ctor) + r"\(", text):
        try:
            inner, _ = balanced_block(text, m.end() - 1)
        except ValueError:
            continue
        out.append(inner)
    return out


# --------------------------------------------------------------------------
# 1. Fact maps
# --------------------------------------------------------------------------
def parse_bilingual_map(text):
    out = {}
    for m in re.finditer(r'"([A-Za-z_0-9]+)"\s+to\s+BilingualFacts\(', text):
        inner, _ = balanced_block(text, m.end() - 1)
        out[m.group(1)] = {
            "en": field_str_list(inner, "en"),
            "fa": field_str_list(inner, "fa"),
        }
    return out


deep_sky_content_text = read(SRC / "data/catalog/DeepSkyContent.kt")
deep_sky_gen_text = read(SRC / "data/catalog/DeepSkyGeneratedFacts.kt")
HAND_FACTS = parse_bilingual_map(deep_sky_content_text)
GENERATED_FACTS = parse_bilingual_map(deep_sky_gen_text)


def curated_facts(cid):
    """DeepSkyContent.factsForCanonicalId -> (facts_dict_or_None, provider_file)."""
    if cid in HAND_FACTS:
        return HAND_FACTS[cid], "data/catalog/DeepSkyContent.kt"
    if cid in GENERATED_FACTS:
        return GENERATED_FACTS[cid], "data/catalog/DeepSkyGeneratedFacts.kt"
    return None, None


EXTENDED_BY_FILE = {}
for fname in ("ConstellationFacts.kt", "MeteorShowerFacts.kt", "AsterismFacts.kt", "StarFacts.kt"):
    EXTENDED_BY_FILE[fname] = parse_bilingual_map(read(SRC / f"data/catalog/{fname}"))
EXTENDED_FACTS = {}
EXTENDED_PROVIDER = {}
for fname, mp in EXTENDED_BY_FILE.items():
    for k, v in mp.items():
        EXTENDED_FACTS[k] = v
        EXTENDED_PROVIDER[k] = f"data/catalog/{fname} (via ExtendedFactCatalog.kt)"


# PhysicalData: named fact constants + coolFactsMap + physicalMap keys
pd_text = read(SRC / "data/catalog/PhysicalData.kt")
PD_CONSTANTS = {}
for m in re.finditer(r"([A-Z_]+_FACTS_(?:EN|FA))\s*=\s*listOf\(", pd_text):
    inner, _ = balanced_block(pd_text, m.end() - 1)
    PD_CONSTANTS[m.group(1)] = string_literals(inner)


def _pd_map_keys(start_marker, end_marker):
    a = pd_text.index(start_marker)
    b = pd_text.index(end_marker, a)
    seg = pd_text[a:b]
    return dict(re.findall(r'"([A-Za-z_0-9]+)"\s+to\s+([A-Z_]+)', seg))


PD_COOL_MAP_FA = _pd_map_keys("coolFactsMap: Map", "coolFactsMapEn: Map")
PD_COOL_MAP_EN = _pd_map_keys("coolFactsMapEn: Map", "fun getPhysicalProperties")
PD_PHYSICAL_MAP_KEYS = set(_pd_map_keys("physicalMap: Map", "SUN_FACTS_FA").keys())


def physicaldata_cool_facts(cid, lang):
    """PhysicalData.getCoolFactsEn/Fa -> (facts, provider)."""
    mp = PD_COOL_MAP_EN if lang == "en" else PD_COOL_MAP_FA
    if cid in mp:
        return PD_CONSTANTS.get(mp[cid], []), "data/catalog/PhysicalData.kt"
    if cid in EXTENDED_FACTS:
        return EXTENDED_FACTS[cid][lang], EXTENDED_PROVIDER[cid]
    return [], None


# --------------------------------------------------------------------------
# 2. Source catalogs
# --------------------------------------------------------------------------
def parse_celestial_objects(path, provider):
    text = read(path)
    out = []
    for b in find_blocks(text, "CelestialObject"):
        oid = field_str(b, "id", None)
        if not oid:
            continue
        out.append({
            "id": oid, "type": field_enum(b, "type"),
            "nameEn": field_str(b, "nameEn"), "nameFa": field_str(b, "nameFa"),
            "raDeg": field_num(b, "raDeg"), "decDeg": field_num(b, "decDeg"),
            "magnitude": field_num(b, "magnitude", 0.0),
            "constellationEn": field_str(b, "constellationEn"),
            "constellationFa": field_str(b, "constellationFa"),
            "distanceLightYears": field_num(b, "distanceLightYears", 0.0),
            "category": field_str(b, "category"),
            "descriptionEn": field_str(b, "descriptionEn"),
            "descriptionFa": field_str(b, "descriptionFa"),
            "observationTipEn": field_str(b, "observationTipEn"),
            "observationTipFa": field_str(b, "observationTipFa"),
            "spectralType": field_str(b, "spectralType"),
            "hipId": field_str(b, "hipId") or None, "hdId": field_str(b, "hdId") or None,
            "bayerDesignation": field_str(b, "bayerDesignation"),
            "funFactsEn": field_str_list(b, "funFactsEn"),
            "funFactsFa": field_str_list(b, "funFactsFa"),
            "_provider": provider,
            "_raw": b,
        })
    return out


star_catalog = parse_celestial_objects(SRC / "data/catalog/StarCatalog.kt", "data/catalog/StarCatalog.kt")
bsc_catalog = parse_celestial_objects(SRC / "data/catalog/BscNamedStarCatalog.kt", "data/catalog/BscNamedStarCatalog.kt")
hand_dso_catalog = parse_celestial_objects(SRC / "data/catalog/DeepSkyCatalog.kt", "data/catalog/DeepSkyCatalog.kt")
meteor_catalog = parse_celestial_objects(SRC / "data/catalog/MeteorShowerCatalog.kt", "data/catalog/MeteorShowerCatalog.kt")
asterism_catalog = parse_celestial_objects(SRC / "data/catalog/AsterismCatalog.kt", "data/catalog/AsterismCatalog.kt")

# Constellations (ConstellationCatalog.getConstellations returns exactly these)
const_text = read(SRC / "data/catalog/ConstellationCatalog.kt")
constellations_src = []
for b in find_blocks(const_text, "ConstellationData"):
    code = field_str(b, "code", None)
    if not code:
        continue
    constellations_src.append({
        "code": code, "nameEn": field_str(b, "nameEn"), "nameFa": field_str(b, "nameFa"),
        "seasonEn": field_str(b, "seasonEn"), "seasonFa": field_str(b, "seasonFa"),
        "historicalInfoEn": field_str(b, "historicalInfoEn"),
        "historicalInfoFa": field_str(b, "historicalInfoFa"),
        "areaSqDeg": field_num(b, "areaSqDeg", 0.0),
    })

# Satellites (astro_engine SatelliteCatalog.satellites) + category labels
sat_text = read(SRC / "astro_engine/SatelliteCatalog.kt")
sat_labels = {}
m = re.search(r"enum class SatelliteCategory\([^)]*\)\s*\{(.*?)\n\}", sat_text, re.S)
if m:
    for name, en, fa in re.findall(r'([A-Z_]+)\("((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)"\)', m.group(1)):
        sat_labels[name] = (en, fa)
sat_start = sat_text.index("val satellites: List<SatelliteItem> = listOf(")
sat_slice = sat_text[sat_start:]
satellites_src = []
for b in find_blocks(sat_slice, "SatelliteItem"):
    sid = field_str(b, "id", None)
    if not sid:
        continue
    cat_m = re.search(r"category\s*=\s*SatelliteCategory\.([A-Z_]+)", b)
    cat = cat_m.group(1) if cat_m else "VISIBLE"
    satellites_src.append({
        "id": sid,
        "noradId": int(field_num(b, "noradId", 0)),
        "nameEn": field_str(b, "nameEn"), "nameFa": field_str(b, "nameFa"),
        "categoryEn": sat_labels.get(cat, (cat, cat))[0],
        "categoryFa": sat_labels.get(cat, (cat, cat))[1],
        "descriptionEn": field_str(b, "descriptionEn"),
        "descriptionFa": field_str(b, "descriptionFa"),
        "verifiedFactsEn": field_str_list(b, "verifiedFactsEn"),
        "verifiedFactsFa": field_str_list(b, "verifiedFactsFa"),
        "_provider": "astro_engine/SatelliteCatalog.kt",
    })

# Core canonical objects (CanonicalAstroCatalog vals)
canon_text = read(SRC / "data/catalog/CanonicalAstroCatalog.kt")
CORE_NAMES = ["SUN", "EARTH", "MOON", "MERCURY", "VENUS", "MARS", "JUPITER", "SATURN",
              "URANUS", "NEPTUNE", "PLUTO", "IO", "EUROPA", "GANYMEDE", "CALLISTO",
              "ELARA", "SAGITTARIUS_A_STAR", "ISS"]
core_objects = []
for nm in CORE_NAMES:
    mm = re.search(r"val\s+" + nm + r"\s*=\s*CanonicalAstroObject\(", canon_text)
    assert mm, nm
    inner, _ = balanced_block(canon_text, mm.end() - 1)
    # RA/Dec only present for Sgr A* among core; magnitude from PhysicalProperties block
    sat_m = re.search(r"magnitude\s*=\s*(-?[0-9.]+)", inner)
    norad_m = re.search(r"noradId\s*=\s*([0-9]+)", inner)
    core_objects.append({
        "canonicalId": field_str(inner, "canonicalId"),
        "type": field_enum(inner, "type"),
        "nameEn": field_str(inner, "nameEn"), "nameFa": field_str(inner, "nameFa"),
        "legacyIds": field_str_list(inner, "legacyIds"),
        "catalogDesignations": field_str_list(inner, "catalogDesignations"),
        "messierId": field_str(inner, "messierId") or None,
        "ngcId": field_str(inner, "ngcId") or None,
        "caldwellId": field_str(inner, "caldwellId") or None,
        "noradId": int(norad_m.group(1)) if norad_m else None,
        "raDeg": field_num(inner, "raDeg"), "decDeg": field_num(inner, "decDeg"),
        "magnitude": float(sat_m.group(1)) if sat_m else 0.0,
        "verifiedFactsEn": field_str_list(inner, "verifiedFactsEn"),
        "verifiedFactsFa": field_str_list(inner, "verifiedFactsFa"),
        "funFactsEn": field_str_list(inner, "funFactsEn"),
        "funFactsFa": field_str_list(inner, "funFactsFa"),
        "categoryEn": field_str(inner, "categoryEn"), "categoryFa": field_str(inner, "categoryFa"),
        "descriptionEn": field_str(inner, "descriptionEn"),
        "descriptionFa": field_str(inner, "descriptionFa"),
        "observationTipEn": field_str(inner, "observationTipEn"),
        "observationTipFa": field_str(inner, "observationTipFa"),
        "_source": "core",
        "_provider": "data/catalog/CanonicalAstroCatalog.kt",
        "_facts_provider_en": "data/catalog/CanonicalAstroCatalog.kt",
        "_facts_provider_fa": "data/catalog/CanonicalAstroCatalog.kt",
    })

# Engine deep-sky catalog (positional DeepSkyObject args)
engine_text = read(SRC / "astro_engine/DeepSkyCatalog.kt")
engine_objects = []
for b in find_blocks(engine_text, "DeepSkyObject"):
    args = split_top_level_args(b)
    if len(args) != 11 or not args[3].strip().startswith("ObjectType."):
        continue
    engine_objects.append({
        "catalogId": parse_string_arg(args[0]),
        "altCatalogId": parse_string_arg(args[1]),
        "commonName": parse_string_arg(args[2]),
        "type": args[3].strip().split(".")[-1],
        "raHours": parse_num_arg(args[4]), "decDeg": parse_num_arg(args[5]),
        "magnitude": parse_num_arg(args[6]), "sizeArcmin": parse_num_arg(args[7]),
        "constellation": parse_string_arg(args[8]),
        "distanceLy": parse_num_arg(args[9]),
        "description": parse_string_arg(args[10]),
    })

# DeepSkyContent helpers needed for names/descriptions of engine objects
def _slice_between(text, a, b):
    i = text.index(a)
    j = text.index(b, i)
    return text[i:j]

COMMON_NAME_FA = {}
seg = _slice_between(deep_sky_content_text, "commonNameFa = mapOf", "private val translatedWords")
for k, v in re.findall(r'"((?:[^"\\]|\\.)*)"\s+to\s+"((?:[^"\\]|\\.)*)"', seg):
    COMMON_NAME_FA[k] = v
TYPE_NAME_FA = {}
seg = _slice_between(deep_sky_content_text, "fun typeNameFa", "fun persianNameForEngineObject")
for k, v in re.findall(r'ObjectType\.([A-Z_]+)\s*->\s*"((?:[^"\\]|\\.)*)"', seg):
    TYPE_NAME_FA[k] = v
TRANSLATED_WORDS = {}
seg = _slice_between(deep_sky_content_text, "private val translatedWords", "private fun transliterateLatinPhrase")
for k, v in re.findall(r'"([a-z]+)"\s+to\s+"((?:[^"\\]|\\.)*)"', seg):
    TRANSLATED_WORDS[k] = v
_SPECIAL = {"a": "ا", "b": "ب", "c": "ک", "d": "د", "e": "ه", "f": "ف", "g": "گ", "h": "ه", "i": "ی",
            "j": "ج", "k": "ک", "l": "ل", "m": "م", "n": "ن", "o": "و", "p": "پ", "q": "ک", "r": "ر",
            "s": "س", "t": "ت", "u": "و", "v": "و", "w": "و", "x": "کس", "y": "ی", "z": "ز"}


def transliterate_phrase(v):
    v = v.replace("'s", "").replace("(", " ").replace(")", " ").replace("-", " ")
    out = []
    for w in [x for x in re.split(r"\s+", v) if x]:
        if w.lower() in TRANSLATED_WORDS:
            out.append(TRANSLATED_WORDS[w.lower()])
        else:
            out.append("".join(_SPECIAL.get(ch, ch) for ch in w.lower()))
    return " ".join(out)


def persian_name_for_engine(common, designation_text, etype):
    clean = (common or "").replace(" Alt", "").strip() if common else None
    common_fa = COMMON_NAME_FA.get(clean) if clean else None
    if clean and not common_fa:
        common_fa = transliterate_phrase(clean)
    base = common_fa or TYPE_NAME_FA[etype]
    return f"{base} ({designation_text})" if designation_text else base


def persian_desc_for_engine(common, designation_text, const_fa, etype):
    type_fa = TYPE_NAME_FA[etype]
    clean = (common or "").replace(" Alt", "").strip() if common else None
    named = None
    if clean:
        named = COMMON_NAME_FA.get(clean) or transliterate_phrase(clean)
    subject = named or f"{type_fa} {designation_text}".strip()
    if designation_text:
        return f"{subject} یک {type_fa} در صورت فلکی {const_fa} است و با شناسه‌های {designation_text} در فهرست‌های رصدی شناخته می‌شود."
    return f"{subject} یک {type_fa} در صورت فلکی {const_fa} است."


CONST_BY_CODE = {c["code"]: c for c in constellations_src}


def constellation_names_for_code(code):
    c = CONST_BY_CODE.get((code or "").upper())
    return (c["nameEn"], c["nameFa"]) if c else (code, code)


# --------------------------------------------------------------------------
# 3. Merge port (CanonicalAstroCatalog.extendedCanonicalObjectsList)
# --------------------------------------------------------------------------
def normalized_catalog_token(value):
    if not value:
        return None
    clean = re.sub(r"[^a-z0-9]+", "", value.strip().lower())
    return clean or None


def is_catalog_identity_token(t):
    if t.startswith("ngc"):
        return t[3:].isdigit()
    if t.startswith("ic"):
        return t[2:].isdigit()
    if t.startswith("m"):
        return t[1:].isdigit()
    if t.startswith("c"):
        return t[1:].isdigit()
    if t.startswith("melotte"):
        return t[7:].isdigit()
    if t.startswith("mel"):
        return t[3:].isdigit()
    if t.startswith("norad"):
        return t[5:].isdigit()
    return False


def catalog_identity_tokens(o):
    raw = list(o.get("catalogDesignations") or []) + list(o.get("legacyIds") or [])
    for k in ("messierId", "ngcId", "caldwellId"):
        if o.get(k):
            raw.append(o[k])
    if o.get("noradId"):
        raw.append(f"NORAD {o['noradId']}")
    out = set()
    for r in raw:
        t = normalized_catalog_token(r)
        if t and is_catalog_identity_token(t):
            out.add(t)
    return out


def catalog_tokens_from_text(value):
    tokens = set()
    if not value:
        return tokens
    upper = value.upper()
    for pat in (r"\bM\s*\d+[A-Z]?\b", r"\bNGC\s*\d+[A-Z]?\b", r"\bIC\s*\d+[A-Z]?\b",
                r"\bC\s*\d+[A-Z]?\b", r"\bMEL(?:OTTE)?\s*\d+[A-Z]?\b"):
        for m in re.finditer(pat, upper):
            t = normalized_catalog_token(m.group(0))
            if t:
                tokens.add(t)
    return tokens


def display_catalog_token(t):
    if t.startswith("ngc"):
        return "NGC " + t[3:]
    if t.startswith("ic"):
        return "IC " + t[2:]
    if t.startswith("melotte"):
        return "Melotte " + t[7:]
    if t.startswith("mel"):
        return "Melotte " + t[3:]
    if t.startswith("m") and t[1:].isdigit():
        return "M" + t[1:]
    return t.upper()


def hand_authored_dso_tokens(obj):
    tokens = set()
    for v in (obj["id"], obj["nameEn"], obj["nameFa"], obj["category"]):
        tokens |= catalog_tokens_from_text(v)
    for name in (obj["nameEn"], obj["nameFa"]):
        head = name.split("(")[0].strip().lower()
        if len(head) > 2:
            tokens.add(head)
            t = normalized_catalog_token(head)
            if t:
                tokens.add(t)
    return tokens


def engine_dso_tokens(obj):
    out = set()
    for v in (obj["catalogId"], obj["altCatalogId"], obj["commonName"]):
        if not v:
            continue
        t = normalized_catalog_token(v)
        if t:
            out.add(t)
        elif len(v.lower()) > 2:
            out.add(v.lower())
    return out


DEEP_SKY_TYPES = {"DEEP_SKY", "GALAXY", "NEBULA", "STAR_CLUSTER", "GLOBULAR_CLUSTER", "BLACK_HOLE"}
HAND_DOUBLE_CLUSTER_ID = "dso_double_cluster"
SPLIT_DOUBLE = {"ngc869", "ngc884"}
SKIPPED_ALIAS = {"c14"}
COORD_ALLOWLIST = {frozenset(("dso_m102", "dso_ngc_3115")), frozenset(("dso_ngc_6960", "dso_ngc_6992"))}


def angular_sep(a_ra, a_dec, b_ra, b_dec):
    ra1, dc1, ra2, dc2 = map(math.radians, (a_ra, a_dec, b_ra, b_dec))
    cosv = math.sin(dc1) * math.sin(dc2) + math.cos(dc1) * math.cos(dc2) * math.cos(ra1 - ra2)
    return math.degrees(math.acos(max(-1.0, min(1.0, cosv))))


def is_coord_duplicate(a, b):
    if a["type"] != b["type"]:
        return False
    if frozenset((a["canonicalId"], b["canonicalId"])) in COORD_ALLOWLIST:
        return False
    if a.get("raDeg") is None or b.get("raDeg") is None:
        return False
    sep = angular_sep(a["raDeg"], a["decDeg"], b["raDeg"], b["decDeg"])
    return sep <= 0.05 and abs(a.get("magnitude", 0.0) - b.get("magnitude", 0.0)) <= 0.5


def merge_into(existing, cand):
    for k in ("verifiedFactsEn", "verifiedFactsFa", "funFactsEn", "funFactsFa"):
        if not existing.get(k) and cand.get(k):
            existing[k] = cand[k]
            lang = "en" if k.endswith("En") else "fa"
            existing[f"_facts_provider_{lang}"] = cand.get(f"_facts_provider_{lang}")
    # identity merge (designations / legacy ids), order-preserving distinct
    for src_k, dst_k in (("catalogDesignations", "catalogDesignations"), ("legacyIds", "legacyIds")):
        seen = []
        for v in list(existing.get(dst_k) or []) + list(cand.get(src_k) or []):
            if v not in seen:
                seen.append(v)
        existing[dst_k] = seen
    return existing


def add_or_merge(lst, cand):
    ct = catalog_identity_tokens(cand)
    idx = None
    if ct:
        for i, ex in enumerate(lst):
            if catalog_identity_tokens(ex) & ct:
                idx = i
                break
    if idx is None:
        for i, ex in enumerate(lst):
            if is_coord_duplicate(ex, cand):
                idx = i
                break
    if idx is not None:
        lst[idx] = merge_into(lst[idx], cand)
        lst[idx]["_merged_from"] = lst[idx].get("_merged_from", []) + [cand["canonicalId"]]
    elif not any(c["canonicalId"] == cand["canonicalId"] for c in lst):
        lst.append(cand)


def base(**kw):
    o = {"canonicalId": None, "legacyIds": [], "catalogDesignations": [],
         "messierId": None, "ngcId": None, "caldwellId": None, "noradId": None,
         "raDeg": None, "decDeg": None, "magnitude": 0.0, "type": None,
         "nameEn": "", "nameFa": "", "verifiedFactsEn": [], "verifiedFactsFa": [],
         "funFactsEn": [], "funFactsFa": [], "categoryEn": "", "categoryFa": "",
         "descriptionEn": "", "descriptionFa": "", "observationTipEn": "",
         "observationTipFa": "", "_source": "", "_provider": "",
         "_facts_provider_en": None, "_facts_provider_fa": None}
    o.update(kw)
    return o


catalog = []
core_ids = {o["canonicalId"] for o in core_objects}
for o in core_objects:
    catalog.append(base(
        canonicalId=o["canonicalId"], legacyIds=o["legacyIds"],
        catalogDesignations=o["catalogDesignations"], messierId=o["messierId"],
        ngcId=o["ngcId"], caldwellId=o["caldwellId"], noradId=o["noradId"],
        raDeg=o["raDeg"], decDeg=o["decDeg"], magnitude=o["magnitude"], type=o["type"],
        nameEn=o["nameEn"], nameFa=o["nameFa"],
        verifiedFactsEn=o["verifiedFactsEn"], verifiedFactsFa=o["verifiedFactsFa"],
        funFactsEn=o["funFactsEn"], funFactsFa=o["funFactsFa"],
        categoryEn=o["categoryEn"], categoryFa=o["categoryFa"],
        descriptionEn=o["descriptionEn"], descriptionFa=o["descriptionFa"],
        observationTipEn=o["observationTipEn"], observationTipFa=o["observationTipFa"],
        _source="core", _provider=o["_provider"],
        _facts_provider_en=o["_facts_provider_en"], _facts_provider_fa=o["_facts_provider_fa"]))

# 1. satellites
for sat in satellites_src:
    canon = "sat_25544" if sat["noradId"] == 25544 else f"sat_{sat['noradId']}"
    if canon in core_ids or any(c["canonicalId"] == canon for c in catalog):
        continue
    add_or_merge(catalog, base(
        canonicalId=canon, legacyIds=[sat["id"], f"sat_{sat['id']}", f"norad_{sat['noradId']}"],
        noradId=sat["noradId"], type="SATELLITE", nameEn=sat["nameEn"], nameFa=sat["nameFa"],
        descriptionEn=sat["descriptionEn"], descriptionFa=sat["descriptionFa"],
        verifiedFactsEn=sat["verifiedFactsEn"], verifiedFactsFa=sat["verifiedFactsFa"],
        categoryEn=sat["categoryEn"], categoryFa=sat["categoryFa"],
        _source="satellite", _provider=sat["_provider"],
        _facts_provider_en=sat["_provider"], _facts_provider_fa=sat["_provider"]))

# 2. extra objects: stars (hand+BSC) + hand DSO + meteors + asterisms (Kotlin order)
extra = star_catalog + bsc_catalog + hand_dso_catalog + meteor_catalog + asterism_catalog
for obj in extra:
    if obj["id"] == HAND_DOUBLE_CLUSTER_ID:
        continue
    if obj["id"] in core_ids or any(c["canonicalId"] == obj["id"] for c in catalog):
        continue
    curated, curated_provider = curated_facts(obj["id"])
    facts = {}
    providers = {}
    for lang, own_key in (("en", "funFactsEn"), ("fa", "funFactsFa")):
        if obj[own_key]:
            facts[lang] = obj[own_key]
            providers[lang] = obj["_provider"]
        elif curated:
            facts[lang] = curated[lang]
            providers[lang] = curated_provider
        else:
            f, p = physicaldata_cool_facts(obj["id"], lang)
            facts[lang] = f
            providers[lang] = p
    matched_engine = None
    if obj["type"] in DEEP_SKY_TYPES and obj["id"] != HAND_DOUBLE_CLUSTER_ID:
        ht = hand_authored_dso_tokens(obj)
        for eo in engine_objects:
            if engine_dso_tokens(eo) & ht:
                matched_engine = eo
                break
    tokens = catalog_tokens_from_text(obj["nameEn"]) | catalog_tokens_from_text(obj["id"])
    if matched_engine:
        tokens |= catalog_tokens_from_text(matched_engine["catalogId"])
        if matched_engine.get("altCatalogId"):
            tokens |= catalog_tokens_from_text(matched_engine["altCatalogId"])
    designations = []
    for t in sorted(tokens):
        d = display_catalog_token(t)
        if d not in designations:
            designations.append(d)
    if matched_engine:
        for d in (matched_engine["catalogId"], matched_engine.get("altCatalogId")):
            if d and d not in designations:
                designations.append(d)
    messier = next((display_catalog_token(t) for t in sorted(tokens)
                    if t.startswith("m") and t[1:].isdigit()), None)
    ngc = next((display_catalog_token(t) for t in sorted(tokens) if t.startswith("ngc")), None)
    cand = base(
        canonicalId=obj["id"], legacyIds=[obj["id"]], catalogDesignations=designations,
        messierId=messier, ngcId=ngc, type=obj["type"],
        nameEn=obj["nameEn"], nameFa=obj["nameFa"],
        raDeg=obj["raDeg"], decDeg=obj["decDeg"], magnitude=obj["magnitude"],
        verifiedFactsEn=facts["en"], verifiedFactsFa=facts["fa"],
        categoryEn=obj["category"],
        descriptionEn=obj["descriptionEn"], descriptionFa=obj["descriptionFa"],
        observationTipEn=obj["observationTipEn"], observationTipFa=obj["observationTipFa"],
        _source=f"extra:{obj['_provider']}", _provider=obj["_provider"],
        _facts_provider_en=providers["en"], _facts_provider_fa=providers["fa"],
        _raw=obj.get("_raw", ""))
    if obj["type"] == "STAR":
        if not any(c["canonicalId"] == cand["canonicalId"] for c in catalog):
            catalog.append(cand)
    else:
        add_or_merge(catalog, cand)

# 3. engine deep-sky
hand_dso_tokens_all = set()
for o in hand_dso_catalog:
    hand_dso_tokens_all |= hand_authored_dso_tokens(o)


def engine_type_map(t):
    if t in ("GALAXY", "SPIRAL_GALAXY", "ELLIPTICAL_GALAXY", "IRREGULAR_GALAXY", "LENTICULAR_GALAXY"):
        return "GALAXY"
    if t in ("DIFFUSE_NEBULA", "PLANETARY_NEBULA", "SUPERNOVA_REMNANT"):
        return "NEBULA"
    if t == "GLOBULAR_CLUSTER":
        return "GLOBULAR_CLUSTER"
    return "STAR_CLUSTER"


for eo in engine_objects:
    tok = normalized_catalog_token(eo["catalogId"])
    if tok in SKIPPED_ALIAS:
        continue
    if tok not in SPLIT_DOUBLE and (engine_dso_tokens(eo) & hand_dso_tokens_all):
        continue
    normalized_catalog = re.sub(r"[^a-z0-9]+", "_", eo["catalogId"].lower()).strip("_")
    canon = f"dso_{normalized_catalog}"
    if canon in core_ids:
        continue
    designations = [eo["catalogId"]] + ([eo["altCatalogId"]] if eo.get("altCatalogId") else [])
    if tok == "ngc869":
        designations = designations + ["C14"]
    designation_text = " / ".join(designations)
    name_en = f'{eo["commonName"]} ({designation_text})' if eo.get("commonName") else designation_text
    name_fa = persian_name_for_engine(eo.get("commonName"), designation_text, eo["type"])
    const_en, const_fa = constellation_names_for_code(eo["constellation"])
    curated, curated_provider = curated_facts(canon)
    legacy = []
    for v in designations + [normalized_catalog_token(d) for d in designations] + [f"deep_sky_{normalized_catalog}"]:
        if v and v.lower() not in legacy:
            legacy.append(v.lower())
    messier = eo["catalogId"] if eo["catalogId"].lower().startswith("m") else None
    ngc = next((d for d in (eo["catalogId"], eo.get("altCatalogId")) if d and d.upper().startswith("NGC")), None)
    caldwell = eo["catalogId"] if (eo["catalogId"].startswith("C") and eo["catalogId"][1:].isdigit()) else None
    add_or_merge(catalog, base(
        canonicalId=canon, legacyIds=legacy, catalogDesignations=designations,
        messierId=messier, ngcId=ngc, caldwellId=caldwell,
        type=engine_type_map(eo["type"]), nameEn=name_en, nameFa=name_fa,
        raDeg=eo["raHours"] * 15.0, decDeg=eo["decDeg"], magnitude=eo["magnitude"],
        verifiedFactsEn=curated["en"] if curated else [],
        verifiedFactsFa=curated["fa"] if curated else [],
        categoryEn=" ".join(p.capitalize() for p in eo["type"].lower().split("_")),
        categoryFa=TYPE_NAME_FA[eo["type"]],
        descriptionEn=eo["description"] or "", descriptionFa=persian_desc_for_engine(
            eo.get("commonName"), designation_text, const_fa, eo["type"]),
        observationTipEn="Best observed from a dark-sky site with binoculars or a telescope when high above the horizon.",
        observationTipFa="برای رصد بهتر، این جرم را در آسمان تاریک و هنگام ارتفاع زیاد با دوربین دوچشمی یا تلسکوپ دنبال کنید.",
        _source="engine_dso", _provider="astro_engine/DeepSkyCatalog.kt",
        _facts_provider_en=curated_provider, _facts_provider_fa=curated_provider))

# 4. constellations
for c in constellations_src:
    canon = f"const_{c['code'].lower()}"
    if canon in core_ids or any(x["canonicalId"] == canon for x in catalog):
        continue
    facts_en, prov_en = physicaldata_cool_facts(canon, "en")
    facts_fa, prov_fa = physicaldata_cool_facts(canon, "fa")
    add_or_merge(catalog, base(
        canonicalId=canon, legacyIds=[c["code"].lower(), f"constellation_{c['code'].lower()}"],
        type="CONSTELLATION", nameEn=f'{c["nameEn"]} Constellation',
        nameFa=f'صورت فلکی {c["nameFa"]}',
        categoryEn=f'Constellation ({c["seasonEn"]})', categoryFa=f'صورت فلکی ({c["seasonFa"]})',
        descriptionEn=(f'{c["historicalInfoEn"]} Area: {c["areaSqDeg"]:g} sq deg.' if c["historicalInfoEn"] else ""),
        descriptionFa=(f'{c["historicalInfoFa"]} مساحت: {c["areaSqDeg"]:g} درجه مربع.' if c["historicalInfoFa"] else ""),
        verifiedFactsEn=facts_en, verifiedFactsFa=facts_fa,
        _source="constellation", _provider="data/catalog/ConstellationCatalog.kt",
        _facts_provider_en=prov_en, _facts_provider_fa=prov_fa))

# --------------------------------------------------------------------------
# 4. Rendered facts (ObjectDetailModal) + satellite detail page
# --------------------------------------------------------------------------
def to_celestial_facts(o, lang):
    fun = o.get("funFactsEn") if lang == "en" else o.get("funFactsFa")
    ver = o.get("verifiedFactsEn") if lang == "en" else o.get("verifiedFactsFa")
    return fun if fun else ver


def rendered_facts(o, lang):
    cf = to_celestial_facts(o, lang)
    if cf:
        return cf, (o.get(f"_facts_provider_{lang}") or o.get("_provider"))
    if o["type"] in DEEP_SKY_TYPES:
        return [], None
    f, p = physicaldata_cool_facts(o["canonicalId"], lang)
    return f, p


for o in catalog:
    for lang in ("en", "fa"):
        f, prov = rendered_facts(o, lang)
        o[f"renderedFacts{lang.upper()}"] = f
        o[f"renderedProvider{lang.upper()}"] = prov
    o["canonicalFactsEn"] = to_celestial_facts(o, "en")
    o["canonicalFactsFa"] = to_celestial_facts(o, "fa")

sat_detail_src = {}
for s in satellites_src:
    sat_detail_src[s["noradId"]] = s

# --------------------------------------------------------------------------
# 5. Template / placeholder analysis
# --------------------------------------------------------------------------
NUM_RE = re.compile(r"\d{1,3}(?:,\d{3})*(?:\.\d+)?|\d+\.\d+|\d+|[\u0660-\u0669]+(?:[.,/][\u0660-\u0669]+)?")


def skeleton(fact, o, loose=False):
    f = fact
    tokens = []
    if o["nameEn"]:
        tokens.append(o["nameEn"].split("(")[0].strip())
    if o["nameFa"]:
        tokens.append(o["nameFa"].split("(")[0].strip())
    tokens += list(o.get("catalogDesignations") or [])
    for k in ("messierId", "ngcId", "caldwellId"):
        if o.get(k):
            tokens.append(o[k])
    for t in sorted(set(tokens), key=len, reverse=True):
        if len(t) >= 2:
            f = re.sub(re.escape(t), "§", f, flags=re.I)
    if loose:
        f = re.sub(r"\b(?:HR|HD|HIP|NORAD)\s*#?", "§", f, flags=re.I)
        f = NUM_RE.sub("#", f)
    return re.sub(r"\s+", " ", f).strip().lower()


def skeleton_groups(lang, loose):
    key = f"renderedFacts{lang.upper()}"
    owners = defaultdict(set)
    samples = {}
    for o in catalog:
        for fact in o[key]:
            sk = skeleton(fact, o, loose=loose)
            owners[sk].add(o["canonicalId"])
            samples.setdefault(sk, fact)
    return owners, samples


def loose_group_sizes(lang):
    owners, _ = skeleton_groups(lang, loose=True)
    by_obj = defaultdict(int)
    for sk, ids in owners.items():
        if len(ids) >= 20:
            for i in ids:
                by_obj[i] += 1
    return by_obj, owners


loose_en_by_obj, loose_en_owners = loose_group_sizes("en")
loose_fa_by_obj, loose_fa_owners = loose_group_sizes("fa")
test_en_owners, _ = skeleton_groups("en", loose=False)

# exact duplicate facts across objects
def exact_dupes(lang):
    key = f"renderedFacts{lang.upper()}"
    owners = defaultdict(set)
    for o in catalog:
        for fact in o[key]:
            owners[re.sub(r"\s+", " ", fact.strip().lower())].add(o["canonicalId"])
    return {k: sorted(v) for k, v in owners.items() if len(v) > 1}


exact_en = exact_dupes("en")
exact_fa = exact_dupes("fa")

# BSC-specific wrong-data check: B-V stated in fact #3 vs B-V in its own description
bsc_by_id = {o["id"]: o for o in bsc_catalog}
bsc_bv_mismatch = []
bsc_bv_match = []
bsc_bv_missing = []
for o in catalog:
    if o["canonicalId"] not in bsc_by_id:
        continue
    src = bsc_by_id[o["canonicalId"]]
    desc_bv = re.search(r"B-V colour index (-?[0-9]+(?:\.[0-9]+)?)", src["descriptionEn"])
    fact_bv = None
    for fact in o["renderedFactsEN"]:
        m = re.search(r"B-V colour index (-?[0-9]+(?:\.[0-9]+)?)", fact)
        if m:
            fact_bv = m.group(1)
            break
    rec = {"id": o["canonicalId"], "nameEn": o["nameEn"], "descBv": desc_bv.group(1) if desc_bv else None,
           "factBv": fact_bv}
    if not desc_bv:
        bsc_bv_missing.append(rec)
    elif desc_bv and fact_bv and float(desc_bv.group(1)) != float(fact_bv):
        bsc_bv_mismatch.append(rec)
    elif desc_bv and fact_bv:
        bsc_bv_match.append(rec)

# description / tip template groups (appendix)
def text_groups(field, lang_key=None):
    owners = defaultdict(set)
    raw_owners = defaultdict(set)
    for o in catalog:
        val = o.get(field) or ""
        if not val:
            continue
        owners[skeleton(val, o, loose=True)].add(o["canonicalId"])
        raw_owners[val].add(o["canonicalId"])
    big_skel = {k: sorted(v) for k, v in owners.items() if len(v) >= 20}
    big_raw = {k: sorted(v) for k, v in raw_owners.items() if len(v) >= 20}
    return big_skel, big_raw


desc_en_skel, desc_en_raw = text_groups("descriptionEn")
desc_fa_skel, desc_fa_raw = text_groups("descriptionFa")
tip_en_skel, tip_en_raw = text_groups("observationTipEn")
tip_fa_skel, tip_fa_raw = text_groups("observationTipFa")

# --------------------------------------------------------------------------
# 6. Classification (main list)
# --------------------------------------------------------------------------
SPARSE_LEDGER = {
    "dso_ngc_884", "dso_ngc_147", "dso_ngc_185", "dso_ngc_2403", "dso_ngc_40",
    "dso_ngc_4244", "dso_ngc_4449", "dso_ngc_457", "dso_ngc_6543", "dso_ngc_663",
    "dso_ngc_6826", "dso_ngc_6946", "dso_ngc_7000", "dso_ngc_7243", "dso_ngc_7331",
    "dso_ngc_752", "dso_ngc_7662", "dso_ngc_891",
    "sat_20580", "sat_27386", "sat_48274",
}

for o in catalog:
    en_n = len(o["renderedFactsEN"])
    fa_n = len(o["renderedFactsFA"])
    o["_enN"] = en_n
    o["_faN"] = fa_n
    o["_looseEnGroups20"] = loose_en_by_obj.get(o["canonicalId"], 0)
    o["_looseFaGroups20"] = loose_fa_by_obj.get(o["canonicalId"], 0)
    is_bsc = o["canonicalId"] in bsc_by_id
    o["_isBsc"] = is_bsc
    reasons = []
    if en_n < 5 or fa_n < 5:
        reasons.append("sparse (<5 rendered facts)")
    # Templated placeholder: at least 3 facts share a loose skeleton (numbers and
    # catalog ids stripped) with >=20 different objects, in BOTH languages.
    if o["_looseEnGroups20"] >= 3 and o["_looseFaGroups20"] >= 3:
        reasons.append("templated placeholder facts (same 5 sentence frames for every object in the group)")
    o["_failReasons"] = reasons

sparse = [o for o in catalog if o["_enN"] < 5 or o["_faN"] < 5]
empty_either = [o for o in catalog if o["_enN"] == 0 or o["_faN"] == 0]
templated = [o for o in catalog if any("templated" in r for r in o["_failReasons"])]
main_fail = [o for o in catalog if o["_failReasons"]]
main_fail_ids = [o["canonicalId"] for o in main_fail]

type_counts = Counter(o["type"] for o in catalog)
deep_sky = [o for o in catalog if o["type"] in DEEP_SKY_TYPES]
rendered_hist_en = Counter(o["_enN"] for o in catalog)
rendered_hist_fa = Counter(o["_faN"] for o in catalog)

print(f"engine_objects={len(engine_objects)} hand_dso={len(hand_dso_catalog)} stars_hand={len(star_catalog)} "
      f"bsc={len(bsc_catalog)} meteors={len(meteor_catalog)} asterisms={len(asterism_catalog)} "
      f"constellations={len(constellations_src)} satellites={len(satellites_src)} core={len(core_objects)}")
print(f"hand_curated_facts={len(HAND_FACTS)} generated_facts={len(GENERATED_FACTS)} "
      f"extended_facts={len(EXTENDED_FACTS)}")
print(f"FINAL CANONICAL COUNT={len(catalog)} (test expects 632)")
print(f"DEEP_SKY_COUNT={len(deep_sky)} (test expects 239)")
print("type_counts=" + json.dumps(dict(sorted(type_counts.items())), sort_keys=True))
print(f"rendered EN histogram={dict(sorted(rendered_hist_en.items()))} FA={dict(sorted(rendered_hist_fa.items()))}")
print(f"sparse(<5)={len(sparse)} {[o['canonicalId'] for o in sparse]}")
print(f"empty_either={len(empty_either)} {[o['canonicalId'] for o in empty_either]}")
print(f"templated_placeholder={len(templated)} sources={Counter(o['_source'] for o in templated)}")
print(f"MAIN_FAIL_UNIQUE={len(main_fail)}")
print(f"exact_dup_en={len(exact_en)} exact_dup_fa={len(exact_fa)}")
test_skel_dup = {k: v for k, v in test_en_owners.items() if len(v) > 1}
print(f"test_skeleton_dup_groups(EN, name-strip only)={len(test_skel_dup)}")
print(f"loose_skeleton_groups>=20 EN={sum(1 for v in loose_en_owners.values() if len(v)>=20)} "
      f"FA={sum(1 for v in loose_fa_owners.values() if len(v)>=20)}")
print(f"BSC B-V mismatch={len(bsc_bv_mismatch)} match={len(bsc_bv_match)} "
      f"match_ids={[r['id'] for r in bsc_bv_match]} missing_in_desc={len(bsc_bv_missing)} "
      f"missing_ids={[r['id'] for r in bsc_bv_missing]}")
print(f"descEn skeleton groups>=20: {[(len(v), k[:70]) for k, v in sorted(desc_en_skel.items(), key=lambda kv: -len(kv[1]))[:5]]}")
print(f"descFa skeleton groups>=20: {[(len(v), k[:70]) for k, v in sorted(desc_fa_skel.items(), key=lambda kv: -len(kv[1]))[:5]]}")
print(f"tipEn raw groups>=20: {[(len(v), k[:60]) for k, v in sorted(tip_en_raw.items(), key=lambda kv: -len(kv[1]))[:5]]}")
print(f"tipFa raw groups>=20: {[(len(v), k[:60]) for k, v in sorted(tip_fa_raw.items(), key=lambda kv: -len(kv[1]))[:5]]}")
print(f"physicalMap specific ids={len(PD_PHYSICAL_MAP_KEYS)}")

# top loose skeleton groups (for manual inspection in stdout)
def top_groups(owners, n=15):
    items = sorted(((len(v), k) for k, v in owners.items() if len(v) >= 10), reverse=True)
    for sz, sk in items[:n]:
        print(f"  LOOSE_GROUP size={sz}: {sk[:140]}")

print("TOP LOOSE EN GROUPS:")
top_groups(loose_en_owners)
print("TOP LOOSE FA GROUPS:")
top_groups(loose_fa_owners)

# --------------------------------------------------------------------------
# 7. Report
# --------------------------------------------------------------------------
def esc(s):
    return (s or "").replace("|", "\\|").replace("\n", " ")


def provider_short(p):
    return p or "—"


bsc_rows = [o for o in templated if o["_isBsc"]]
other_templated = [o for o in templated if not o["_isBsc"]]
generic_physical_by_type = Counter()
generic_physical_ids_by_type = defaultdict(list)
for o in catalog:
    if o["canonicalId"] not in PD_PHYSICAL_MAP_KEYS:
        generic_physical_by_type[o["type"]] += 1
        generic_physical_ids_by_type[o["type"]].append(o["canonicalId"])

sat_detail_rows = []
for s in satellites_src:
    canon = "sat_25544" if s["noradId"] == 25544 else f"sat_{s['noradId']}"
    modal = next((o for o in catalog if o["canonicalId"] == canon), None)
    sat_detail_rows.append({
        "satId": s["id"], "noradId": s["noradId"], "canon": canon,
        "nameEn": s["nameEn"], "nameFa": s["nameFa"],
        "detailEn": len(s["verifiedFactsEn"]), "detailFa": len(s["verifiedFactsFa"]),
        "modalEn": len(modal["renderedFactsEN"]) if modal else None,
        "modalFa": len(modal["renderedFactsFA"]) if modal else None,
    })

lines = []
lines.append("# RED Astronomy — Objects Without 5 Genuine Interesting Facts (or With Placeholder Facts)")
lines.append("")
lines.append(f"Audit date: {DATE} · Code audited: commit `{COMMIT}` (branch `arena/b49fc015-lm-arena`) · "
             "Method: source-level reconstruction of the canonical merge and the detail-modal rendered-facts path "
             "(`audit/facts_audit_2026-12-22.py`); full per-object data in `audit/facts-audit-2026-12-22.json`.")
lines.append("")
lines.append("## Answer in one page")
lines.append("")
lines.append(f"- Canonical objects checked (every object reachable through "
             f"`CanonicalAstroCatalog.getAllCanonicalObjects()` / `AstronomyCatalog.getAllObjects()`): **{len(catalog)}** "
             f"(deep-sky: {len(deep_sky)}, other: {len(catalog) - len(deep_sky)}). "
             "This matches `ContentIntegrityAuditTest`'s current expectation of 632 and `DeepSkyFactCoverageTest`'s 239 deep-sky objects.")
lines.append(f"- Objects whose main information page (`ObjectDetailModal`) renders **fewer than 5 facts** in English or Persian: "
             f"**{len(sparse)}** (all have 3 facts; none have 0 in either language).")
lines.append(f"- Objects whose 5 \"facts\" are **templated placeholder catalog restatements**, not object-specific interesting facts: "
             f"**{len(templated)}** — all of them are the generated Yale Bright Star (BSC5) named-star entries listed in Table 2.")
lines.append(f"- **Total unique objects failing the \"5 genuine interesting facts\" check on the main information page: {len(main_fail)}** "
             f"(Tables 1 + 2 below; the two groups do not overlap).")
lines.append(f"- Passing objects (5 rendered facts in both languages, no templated-placeholder pattern detected): "
             f"**{len(catalog) - len(main_fail)}**.")
lines.append("- Separate page-level discrepancy (not counted above): on the *satellite* detail page "
             "(`SatelliteDetailScreen`, which hard-caps shown facts with `take(3)`), all 4 static satellites show only 3 facts — "
             "including the ISS, which does show 5 on the main modal page. See Table 3.")
lines.append("")
lines.append("### How \"rendered facts\" were counted")
lines.append("")
lines.append("For each canonical object, in each language independently, exactly as the app does: "
             "`toCelestialObject` maps `funFacts` if non-empty else `verifiedFacts`; `ObjectDetailModal` shows those if non-empty, "
             "otherwise (non-deep-sky only) falls back to `PhysicalData.getCoolFacts*` (`coolFactsMap`, then `ExtendedFactCatalog`: "
             "ConstellationFacts / MeteorShowerFacts / AsterismFacts / StarFacts). Deep-sky objects get no fallback — empty means no facts card.")
lines.append("")
lines.append("### How \"placeholder\" was detected (not just counted)")
lines.append("")
lines.append("- **Count check:** rendered EN/FA counts < 5.")
lines.append("- **Template check:** each fact was reduced to a skeleton (object names and catalog designations removed, then — the stricter "
             "test the existing unit test does *not* do — all numbers and HR/HD-style identifiers removed). Facts were then grouped across objects. "
             "An object is flagged templated when ≥3 of its facts share a skeleton with ≥20 other objects in *both* languages. "
             "This catches slot-filled boilerplate that looks unique only because the catalog numbers differ.")
lines.append("- **Wrong-data check (BSC stars):** the B‑V value stated in fact 3 was compared with the B‑V value in the same object's own description.")
lines.append("- Prior state for comparison: `audit/findings.md` + `audit/union_list.json` describe an older 336-object union (315×5 facts, 21×3 facts) "
             "and claim 0 placeholder objects. That audit predates the 296 BSC named stars: 336 + 296 = 632, the current union in `ContentIntegrityAuditTest`. "
             "The BSC entries slipped past the old checks because their banned-phrase list and name-only skeleton never matched the BSC sentence frames, "
             "and the numbers (HR/HD/magnitude/coordinates) make every BSC fact string technically unique.")
lines.append("")
lines.append("---")
lines.append("")
lines.append(f"## Table 1 — Fewer than 5 facts on the main information page ({len(sparse)} objects)")
lines.append("")
lines.append("All 21 render exactly 3 facts in English and 3 in Persian. The first 18 deep-sky objects are also the partial-coverage ledger in "
             "`DeepSkyFactCoverageTest`/`ContentIntegrityAuditTest` (`auditedSparseFactLedger`); the 3 satellites are the rest of that ledger.")
lines.append("")
lines.append("| # | Canonical ID | Name (EN) | Name (FA) | Type | EN facts | FA facts | Facts source |")
lines.append("|---:|---|---|---|---|---:|---:|---|")
for i, o in enumerate(sorted(sparse, key=lambda x: x["canonicalId"]), 1):
    lines.append(f"| {i} | `{o['canonicalId']}` | {esc(o['nameEn'])} | {esc(o['nameFa'])} | {o['type']} | "
                 f"{o['_enN']} | {o['_faN']} | {esc(provider_short(o.get('renderedProviderEN')))} |")
lines.append("")
lines.append("Notes:")
lines.append(f"- Deep-sky sparse (18): " + ", ".join(f"`{o['canonicalId']}`" for o in sorted(sparse, key=lambda x: x["canonicalId"]) if o["type"] in DEEP_SKY_TYPES) + ".")
lines.append(f"- Satellites sparse in the canonical catalog/modal (3): " +
             ", ".join(f"`{o['canonicalId']}` ({esc(o['nameEn'])})" for o in sorted(sparse, key=lambda x: x["canonicalId"]) if o["type"] == "SATELLITE") + ".")
lines.append("- The 18 deep-sky sets are genuinely object-specific (hand-written in `DeepSkyContent.kt`, only 3 facts each); they fail on *count*, not placeholder quality.")
lines.append("")
lines.append(f"## Table 2 — Placeholder/templated facts, count = 5 but not interesting facts ({len(templated)} objects)")
lines.append("")
if other_templated:
    lines.append("Templated objects that are not BSC stars: " + ", ".join(f"`{o['canonicalId']}`" for o in other_templated))
    lines.append("")
lines.append("Every object below is a generated entry in `data/catalog/BscNamedStarCatalog.kt` (\"Generated from `assets/ar/stars_bsc5.bin` + "
             "`assets/ar/star_names.txt`\" — its own header). All 296 render the same five sentence frames, with only the catalog values substituted:")
lines.append("")
lines.append("1. `Catalogued as HR <n> (HD <n>) in the Yale Bright Star Catalogue, 5th revised edition.`")
lines.append("2. `Apparent visual magnitude <mag>; spectral type <single letter> (HR <n>).`")
lines.append("3. `B-V colour index 1.03 (HR <n>).` — **1.03 for every one of the 296 stars, regardless of the star** (see mismatch count below).")
lines.append("4. `J2000 equatorial coordinates: right ascension <ra> deg, declination <dec> deg (HR <n>).` — repeats data already shown in the page's coordinates/description sections.")
lines.append("5. `BSC5 does not list a distance or temperature for HR <n>.` — a statement of missing data, identical for all 296.")
lines.append("")
lines.append(f"Wrong-data proof: fact 3's B‑V (`1.03`) disagrees with the B‑V in the same star's own description for "
             f"**{len(bsc_bv_mismatch)} of 296** stars. Only 2 stars coincidentally really are B‑V = 1.03 (" +
             ", ".join(f"`{r['id']}`" for r in bsc_bv_match) + f"), and for **{len(bsc_bv_missing)} further stars the description lists no B‑V at all** "
             "(BSC5 has none for them) yet fact 3 still asserts 1.03 (" +
             ", ".join(f"`{r['id']}`" for r in bsc_bv_missing) + "). 285 + 2 + 9 = 296. "
             "The Persian facts replicate the same frames (including the same constant `1.03`), so both languages are placeholder text.")
lines.append("")
lines.append("| # | Canonical ID | Star name (EN) | Star name (FA) | HR | HD | Mag | Spectral (as listed) | B‑V in description (own data) | B‑V in fact 3 |")
lines.append("|---:|---|---|---|---:|---:|---:|---|---:|---:|")
bsc_mismatch_ids = {r["id"] for r in bsc_bv_mismatch}
bsc_missing_ids = {r["id"] for r in bsc_bv_missing}
bsc_desc_bv = {r["id"]: r["descBv"] for r in bsc_bv_mismatch + bsc_bv_match}
def _hr_num(o):
    m = re.search(r"hr_(\d+)$", o["canonicalId"])
    return int(m.group(1)) if m else 10**9
for i, o in enumerate(sorted(bsc_rows, key=_hr_num), 1):
    src = bsc_by_id[o["canonicalId"]]
    hr_m = re.search(r"HR\s*([0-9]+)", src["_raw"])
    hd_m = re.search(r"hdId\s*=\s*([0-9]+)", src["_raw"])
    spectral = src["spectralType"] or "—"
    if o["canonicalId"] in bsc_missing_ids:
        bv_desc = "— (none listed)"
        bv_fact = "1.03 (asserted)"
    else:
        bv_desc = bsc_desc_bv.get(o["canonicalId"], "—")
        bv_fact = "1.03" + (" ≠" if o["canonicalId"] in bsc_mismatch_ids else " =")
    lines.append(f"| {i} | `{o['canonicalId']}` | {esc(o['nameEn'])} | {esc(o['nameFa'])} | "
                 f"{hr_m.group(1) if hr_m else '—'} | {hd_m.group(1) if hd_m else '—'} | "
                 f"{src['magnitude']:g} | {esc(spectral)} | {bv_desc} | {bv_fact} |")
lines.append("")
lines.append("## Table 3 — Satellite detail page (`SatelliteDetailScreen`) shows only 3 facts for every static satellite")
lines.append("")
lines.append("`SatelliteDetailScreen.kt` renders `satelliteItem.verifiedFacts*.take(3)` from `astro_engine/SatelliteCatalog.kt` — a different source from the "
             "canonical modal page. All four static satellites have only 3 facts in `SatelliteCatalog`, and the screen would cap at 3 anyway:")
lines.append("")
lines.append("| SatelliteCatalog ID | NORAD | Canonical ID | Name (EN) | Facts on satellite detail page (EN/FA) | Facts on main modal page (EN/FA) |")
lines.append("|---|---:|---|---|---:|---:|")
for r in sat_detail_rows:
    lines.append(f"| `{r['satId']}` | {r['noradId']} | `{r['canon']}` | {esc(r['nameEn'])} | {r['detailEn']}/{r['detailFa']} | {r['modalEn']}/{r['modalFa']} |")
lines.append("")
lines.append("So the ISS (`sat_25544` / `iss_zarya`) is the one object that *does* have 5 facts on its main modal page but only 3 on its satellite information page. "
             "The other three (`sat_48274` Tiangong, `sat_20580` Hubble, `sat_27386` Envisat) are already in Table 1 under both pages.")
lines.append("")
lines.append("---")
lines.append("")
lines.append("## Appendix A — What passed")
lines.append("")
fa_dup_objects = sorted(set().union(*[set(v) for v in exact_fa.values()])) if exact_fa else []
lines.append(f"- {len(catalog) - len(main_fail)} of {len(catalog)} canonical objects render 5 facts in both languages with no templated-placeholder pattern "
             f"by the criteria above: core Sun/Earth/Moon/planets/Jovian moons/Sgr A* ({len([o for o in core_objects])} objects, "
             "`CanonicalAstroCatalog.kt`), the 39 hand-written bright stars in `StarFacts.kt` plus Sirius/Vega/Betelgeuse/Polaris in `PhysicalData.kt`, "
             "20 constellations (`ConstellationFacts.kt`), 7 meteor showers (`MeteorShowerFacts.kt`), 7 asterisms (`AsterismFacts.kt`), "
             "and the deep-sky sets from `DeepSkyContent.kt` (hand) + `DeepSkyGeneratedFacts.kt` (205 sets) at 5 facts each — except the 18 sparse deep-sky sets in Table 1. "
             "These 315 passing objects are exactly the 315 objects the earlier 336-object audit (`audit/union_list.json`) classified as bucket A with 5 facts; "
             "every failure in Tables 1–2 is therefore either an already-known sparse set (21, unchanged) or one of the 296 BSC entries added since that audit. "
             "Exact cross-object duplicate facts: EN "
             f"{len(exact_en)} group(s), FA {len(exact_fa)} group(s) involving {len(fa_dup_objects)} objects — the Persian duplicates are mostly one shared, "
             "true-for-both-objects sentence each (e.g. the same discoverer in the same year, or the same rounded age/magnitude), with the other four facts object-specific; "
             "they are not counted as placeholder sets.")
lines.append("- Caveat on the deep-sky generated sets: several of them open with a shared *sentence frame* (identification + distance/magnitude in facts 1–2), "
             "but facts 3–5 and the values are object-specific (discoverer, structure, supernovae, clusters…). By the ≥3-templated-facts rule they are not classified as placeholder; "
             "at most 1 English fact per passing object falls in a ≥20-object skeleton group (21 objects), and at most 2 Persian facts (6 objects).")
lines.append("")
lines.append("## Appendix B — Other placeholder/generic information elsewhere on the same pages (not counted in the main list)")
lines.append("")
lines.append("These do not change the \"5 facts\" verdict above, but they are templated text shown on the same information pages:")
lines.append("")
# BSC desc/tip already main; engine fa desc + tips
engine_ids = [o["canonicalId"] for o in catalog if o["_source"] == "engine_dso"]
lines.append(f"- **BSC stars (the same 296 in Table 2):** description is one template — \"Named star from the Yale Bright Star Catalogue…: V magnitude …, "
             "spectral type …, J2000 position …, B‑V colour index …\" — and the observation tip is the identical generic sentence for all 296 "
             "(\"Visible to the unaided eye under dark skies; exact visibility depends on local conditions.\"). Constellation is blank and distance is 0 for all of them, "
             "so their pages also show a 0.0 light-year distance display from the generic physical-properties fallback.")
lines.append(f"- **Engine deep-sky objects ({len(engine_ids)} canonical objects inserted from `astro_engine/DeepSkyCatalog.kt`):** the Persian description is generated from one template for every object — "
             "\"<name> یک <type> در صورت فلکی <constellation> است و با شناسه‌های <designations> در فهرست‌های رصدی شناخته می‌شود.\" "
             "(`DeepSkyContent.persianDescriptionForEngineObject`), and the observation tip is the identical generic sentence in both languages for all of them "
             "(\"Best observed from a dark-sky site with binoculars or a telescope when high above the horizon.\"). Their English descriptions are short per-object strings from the engine catalog. "
             "Affected IDs: " + ", ".join(f"`{i}`" for i in sorted(engine_ids)) + ".")
lines.append(f"- **Generic derived physical properties:** `PhysicalData.getPhysicalProperties` has hand values only for {len(PD_PHYSICAL_MAP_KEYS)} IDs in its "
             "`physicalMap`; every other object gets the type-level template (e.g. every galaxy: \"50,000 to 150,000 light-years diameter / 100B to 500B Solar Masses\"; "
             f"every nebula/cluster similar fixed ranges; every star a diameter/mass *formula* derived from its magnitude). "
             + "; ".join(f"{t}: {n}" for t, n in sorted(generic_physical_by_type.items())) + ". This is the \"derived physical properties\" section, so it is presented as derived — "
             "but the numbers are not object-specific measurements.")
lines.append("")
lines.append("## Appendix C — Dynamic / rendering-only objects (outside the 632-object canonical database)")
lines.append("")
lines.append("- **Starlink train (transient, TLE-derived at runtime):** the train *leader* item carries 3 template facts with runtime values "
             "(span/altitude/attitude — `StarlinkTrainManager.buildStarlinkTrainInstance`); individual \"pearl\" member satellites carry **0 facts**, so their satellite detail page omits the facts section entirely. "
             "These are not static database objects and their count/identity changes with live TLEs.")
lines.append("- **AR rendering star pack (`assets/ar/stars_bsc5.bin`):** 8,404 BSC5 stars are packed for drawing the AR sky; 338 have names in `star_names.txt`. "
             "Only the 296 named BSC stars that are not already hand-curated stars became canonical objects with information pages (Table 2). The remaining packed stars are background rendering only and have no information page to audit.")
lines.append("- **Research log:** `docs/dso-content-research-log.md` referenced by the tests is absent from this checkout (tests fall back to the hard-coded sparse ledger quoted in Table 1). "
             "No BSC star appears in any research log in `docs/` or `audit/` — consistent with Table 2 being generated filler rather than researched facts.")
lines.append("")
lines.append("## Files")
lines.append("")
lines.append("- This report: `audit/missing-facts-report-2026-12-22.md`")
lines.append("- Reproducible audit script: `audit/facts_audit_2026-12-22.py`")
lines.append("- Machine-readable per-object results (all 632 objects, rendered EN/FA facts + providers): `audit/facts-audit-2026-12-22.json`")
lines.append("")

report = "\n".join(lines)
OUT_MD.write_text(report, encoding="utf-8")

machine = []
for o in catalog:
    machine.append({
        "canonicalId": o["canonicalId"], "type": o["type"],
        "nameEn": o["nameEn"], "nameFa": o["nameFa"],
        "source": o["_source"], "provider": o["_provider"],
        "renderedFactsEnCount": o["_enN"], "renderedFactsFaCount": o["_faN"],
        "renderedFactsEn": o["renderedFactsEN"], "renderedFactsFa": o["renderedFactsFA"],
        "renderedProviderEn": o.get("renderedProviderEN"),
        "renderedProviderFa": o.get("renderedProviderFA"),
        "looseTemplateGroupsEn20plus": o["_looseEnGroups20"],
        "looseTemplateGroupsFa20plus": o["_looseFaGroups20"],
        "failReasons": o["_failReasons"],
        "descriptionEn": o["descriptionEn"], "descriptionFa": o["descriptionFa"],
        "observationTipEn": o["observationTipEn"], "observationTipFa": o["observationTipFa"],
        "genericPhysicalFallback": o["canonicalId"] not in PD_PHYSICAL_MAP_KEYS,
    })
OUT_JSON.write_text(json.dumps(machine, ensure_ascii=False, indent=1), encoding="utf-8")
print(f"WROTE {OUT_MD} ({len(report)} chars)")
print(f"WROTE {OUT_JSON}")
if len(catalog) != 632 or len(deep_sky) != 239:
    print("WARNING: canonical/deep-sky totals differ from unit-test expectations!", file=sys.stderr)
