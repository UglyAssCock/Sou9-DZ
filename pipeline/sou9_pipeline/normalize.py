"""Turn messy listing text into numbers and comparable features."""
from __future__ import annotations

import re
from typing import Optional

from .models import Features, Listing, RawListing
from .reference import fold, guess_category, wilaya_code

# ---------------------------------------------------------------- prices

_CURRENCY = re.compile(r"(dzd|da|dinars?|دج|د\.ج|centimes?)", re.IGNORECASE)


def parse_price(value: object) -> Optional[int]:
    """Parse an Algerian price to whole dinars.

    Handles "78 900 DA", "78.900,00 DZD", "78900", "149 900 دج" and the colloquial
    "millions" (of centimes): 1 million = 10 000 DA, so "4,5 millions" = 45 000 DA.
    """
    if value is None:
        return None
    if isinstance(value, (int, float)):
        return int(round(value)) if value > 0 else None
    s = str(value).strip().lower()
    if not s:
        return None

    m = re.search(r"(\d+(?:[.,]\d+)?)\s*(millions?|mlns?|مليون)", s)
    if m:
        return int(round(float(m.group(1).replace(",", ".")) * 10_000))

    s = _CURRENCY.sub("", s)
    s = s.replace("\u202f", " ").replace("\xa0", " ")
    m = re.search(r"\d[\d\s.,']*", s)
    if not m:
        return None
    num = m.group(0).strip().replace(" ", "").replace("'", "")
    # Decimal part: a final separator followed by exactly 1-2 digits ("78900,00", "1.234,5").
    dec = re.search(r"[.,](\d{1,2})$", num)
    if dec:
        num = num[: dec.start()]
    num = num.replace(".", "").replace(",", "")
    if not num.isdigit():
        return None
    v = int(num)
    return v if v > 0 else None


# ---------------------------------------------------------------- titles

BRANDS = {
    "samsung": ["samsung", "galaxy"],
    "apple": ["apple", "iphone", "ipad", "macbook", "airpods"],
    "xiaomi": ["xiaomi", "redmi", "poco", "mi"],
    "oppo": ["oppo"], "realme": ["realme"], "infinix": ["infinix"], "tecno": ["tecno"],
    "honor": ["honor"], "huawei": ["huawei"], "google": ["pixel"], "nokia": ["nokia"], "itel": ["itel"],
    "vivo": ["vivo"], "motorola": ["motorola", "moto"], "oneplus": ["oneplus"],
    "sony": ["sony", "playstation", "ps5", "ps4"], "microsoft": ["xbox"], "nintendo": ["nintendo"],
    "lenovo": ["lenovo", "ideapad", "thinkpad", "legion"], "hp": ["hp", "pavilion", "victus", "omen"],
    "dell": ["dell", "inspiron", "latitude", "vostro"], "asus": ["asus", "rog", "tuf", "vivobook", "zenbook"],
    "acer": ["acer", "aspire", "nitro"], "msi": ["msi"],
    "condor": ["condor"], "iris": ["iris"], "brandt": ["brandt"], "lg": ["lg"], "beko": ["beko"],
    "geant": ["geant"], "stream": ["stream system", "streamsystem"], "enie": ["enie"], "raylan": ["raylan"],
    "jbl": ["jbl"], "logitech": ["logitech"], "philips": ["philips"], "michelin": ["michelin"],
    "adidas": ["adidas"], "nike": ["nike"], "puma": ["puma"],
}
_BRAND_LOOKUP = {alias: brand for brand, aliases in BRANDS.items() for alias in aliases}

COLORS = {
    "noir", "black", "blanc", "white", "bleu", "blue", "vert", "green", "rouge", "red", "gris", "gray", "grey",
    "argent", "silver", "or", "gold", "rose", "pink", "violet", "purple", "jaune", "yellow", "orange", "beige",
    "graphite", "titane", "titanium", "midnight", "starlight", "lavande", "lavender", "creme", "cream", "navy",
    "awesome", "iceblue", "lilac", "lime",
}
STOPWORDS = {
    "neuf", "new", "nouveau", "original", "officiel", "garantie", "an", "ans", "mois", "prix", "promo", "promotion",
    "livraison", "gratuite", "disponible", "dispo", "dz", "algerie", "cachete", "cachetee", "scelle", "sealed", "box",
    "boite", "version", "global", "globale", "edition", "de", "du", "la", "le", "les", "et", "avec", "pour", "en",
    "a", "the", "with", "smartphone", "telephone", "portable", "mobile", "go", "gb", "to", "tb", "ram", "rom",
    "stockage", "memoire", "dual", "sim", "ds", "4g", "5g", "lte", "wifi", "nfc", "occasion", "utilise", "used",
    "reconditionne", "refurbished", "comme", "etat", "tres", "bon", "bonne", "km", "pcs", "piece", "pieces", "x",
}
# Common shorthands rewritten to one spelling before matching.
MODEL_ALIASES = [
    (r"\bps\s?([2-5])\b", r"playstation \1"),
    (r"\bplaystation([2-5])\b", r"playstation \1"),
    (r"\b(iphone|galaxy|pixel|note)(\d{1,2})\b", r"\1 \2"),
    (r"\bsamsung\s+([asmz]\d{2,3})\b", r"samsung galaxy \1"),
]

# Words that change the product itself: never fuzzy-match across them.
VARIANT_WORDS = {"pro", "max", "plus", "ultra", "lite", "mini", "fe", "se", "neo", "prime", "air", "slim", "digital", "edge", "fold", "flip"}


def _units(t: str) -> str:
    t = re.sub(r"\b([45])g\b", r"\1g_net", t)          # "5G" is the network, not a size
    t = re.sub(r"(\d+)\s*(?:go|gb)\b", r"\1gb", t)
    t = re.sub(r"(\d+)\s*(?:to|tb)\b", lambda m: f"{int(m.group(1)) * 1024}gb", t)
    t = t.replace("g_net", "g")
    return t


def extract_features(title: str, brand_hint: Optional[str] = None) -> Features:
    t = title.lower()
    # Warranty and delivery mentions carry numbers that are not part of the model.
    t = re.sub(r"garantie\s*:?\s*\d+\s*(ans?|mois)\b", " ", t)
    t = re.sub(r"\b\d+\s*(ans?|mois)\s+de\s+garantie\b", " ", t)

    ram = storage = None
    # "8/256", "8+256", "8gb/256gb", "(8GB+256GB)", "256go/8go": two sizes joined by / or +
    m = re.search(r"\b(\d{1,4})\s*(?:go|gb)?\s*[/+]\s*(\d{1,4})\s*(?:go|gb|to|tb)?\b", t)
    if m:
        a, b = int(m.group(1)), int(m.group(2))
        small, big = min(a, b), max(a, b)
        if small <= 24 and big >= 16:
            ram, storage = small, big
            t = t[: m.start()] + " " + t[m.end():]

    t = _units(fold(t))
    for pattern, repl in MODEL_ALIASES:
        t = re.sub(pattern, repl, t)
    sizes = [int(x) for x in re.findall(r"\b(\d{1,5})gb\b", t)]
    if storage is None and sizes:
        big = [s for s in sizes if s >= 32]
        small = [s for s in sizes if s <= 24]
        storage = max(big) if big else None
        ram = ram or (max(small) if small else None)
    t = re.sub(r"\b\d{1,5}gb\b", " ", t)

    words = t.split()
    brand = None
    if brand_hint:
        brand = _BRAND_LOOKUP.get(fold(brand_hint), fold(brand_hint))
    for i, w in enumerate(words):
        two = " ".join(words[i:i + 2])
        if brand is None and (two in _BRAND_LOOKUP or w in _BRAND_LOOKUP):
            brand = _BRAND_LOOKUP.get(two) or _BRAND_LOOKUP[w]

    brand_words = set()
    if brand:
        brand_words = {brand, *[a for a, b in _BRAND_LOOKUP.items() if b == brand and " " not in a and a not in VARIANT_WORDS]}
        # Keep sub-brands that identify a line (redmi, galaxy, iphone, poco...) as model words.
        brand_words -= {"redmi", "poco", "galaxy", "iphone", "ipad", "macbook", "pixel", "ideapad", "thinkpad",
                        "legion", "pavilion", "victus", "omen", "inspiron", "rog", "tuf", "vivobook", "zenbook",
                        "aspire", "nitro", "playstation", "xbox"}
    model = [
        w for w in words
        if w not in STOPWORDS and w not in COLORS and w not in brand_words and len(w) > 0
        and not re.fullmatch(r"\d{4,}", w)          # long numbers are usually SKUs/phones/prices
    ]
    return Features(brand=brand, model_tokens=tuple(sorted(set(model))), storage_gb=storage, ram_gb=ram)


def detect_condition(title: str, hint: Optional[str] = None) -> str:
    h = fold(hint or "")
    f = f" {fold(title)} {h} "
    if any(k in f for k in (" reconditionne", " refurbished", " refurb ")):
        return "refurbished"
    if any(k in f for k in (" occasion ", " utilise ", " used ", " comme neuf ", " d occasion ", " مستعمل ")):
        return "used"
    return "new"


def clean(raw: RawListing) -> Optional[Listing]:
    """Validate and normalise one raw listing. Returns None when it is unusable."""
    price = parse_price(raw.price)
    title = (raw.title or "").strip()
    if not price or not title or price < 50 or price > 50_000_000:
        return None
    old = parse_price(raw.old_price)
    if old is not None and old <= price:
        old = None
    return Listing(
        source_id=raw.source_id,
        external_id=str(raw.external_id),
        seller=raw.seller,
        title=re.sub(r"\s+", " ", title)[:300],
        price=price,
        old_price=old,
        url=raw.url,
        image_url=raw.image_url,
        in_stock=bool(raw.in_stock),
        condition=detect_condition(title, raw.condition_hint),
        wilaya_code=wilaya_code(raw.location) if raw.location is not None else raw.seller.wilaya_code,
        category=guess_category(title, raw.category_hint),
        features=extract_features(title, raw.brand_hint),
    )
