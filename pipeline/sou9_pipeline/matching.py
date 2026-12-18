"""Decide which canonical product a listing is.

1. Exact: the listing's match key (brand|model words|storage|ram) is already known.
2. Fuzzy: same brand, storage and RAM, same numbers and same variant words
   (pro/max/ultra...), and a close model string. "Redmi Note 13" never matches
   "Redmi Note 13 Pro", and "A54" never matches "A55".
3. Otherwise a new product is created.

A final sanity pass (see `flag_outliers`) unmatches listings whose price is wildly
below the product's other offers: usually an accessory ("coque iPhone 15") or bait.
"""
from __future__ import annotations

import re
import statistics
from dataclasses import dataclass
from typing import Iterable, Optional

from rapidfuzz import fuzz

from .models import Features, Listing, ProductRef
from .normalize import COLORS, VARIANT_WORDS
from .reference import fold

FUZZY_THRESHOLD = 88
ACCESSORY_WORDS = {"coque", "etui", "housse", "protection", "verre", "trempe", "film", "chargeur", "cable", "case",
                   "cover", "support", "adaptateur", "manette"}


def _numbers(tokens: Iterable[str]) -> set[str]:
    return {n for t in tokens for n in re.findall(r"\d+", t)}


def _variants(tokens: Iterable[str]) -> set[str]:
    return {t for t in tokens if t in VARIANT_WORDS}


@dataclass
class Match:
    product: Optional[ProductRef]
    key: Optional[str]
    confidence: float
    is_new: bool


class Matcher:
    def __init__(self, products: Iterable[ProductRef]):
        self.by_key: dict[str, ProductRef] = {}
        self.features: dict[str, Features] = {}
        for p in products:
            self.add(p)

    def add(self, p: ProductRef) -> None:
        self.by_key[p.match_key] = p
        self.features[p.match_key] = _features_from_key(p.match_key)

    def match(self, listing: Listing) -> Match:
        f = listing.features
        key = f.match_key
        if key is None or is_accessory(listing.title, listing.category):
            return Match(None, None, 0.0, False)
        if key in self.by_key:
            return Match(self.by_key[key], key, 1.0, False)

        best, best_score = None, 0.0
        for k, other in self.features.items():
            if other.brand != f.brand or other.storage_gb != f.storage_gb:
                continue
            if f.ram_gb and other.ram_gb and f.ram_gb != other.ram_gb:
                continue
            if _numbers(other.model_tokens) != _numbers(f.model_tokens):
                continue
            if _variants(other.model_tokens) != _variants(f.model_tokens):
                continue
            score = fuzz.token_sort_ratio(other.model, f.model)
            if score > best_score:
                best, best_score = k, score
        if best is not None and best_score >= FUZZY_THRESHOLD:
            return Match(self.by_key[best], best, best_score / 100, False)
        return Match(None, key, 1.0, True)


def _features_from_key(key: str) -> Features:
    brand, model, storage, ram = (key.split("|") + ["-", "-", "-", "-"])[:4]
    to_int = lambda s: int(s[:-2]) if s.endswith("gb") and s[:-2].isdigit() else None  # noqa: E731
    return Features(brand=None if brand == "-" else brand, model_tokens=tuple(model.split()),
                    storage_gb=to_int(storage), ram_gb=to_int(ram))


def is_accessory(title: str, category: Optional[str] = None) -> bool:
    """"Coque iPhone 15", "Chargeur pour Galaxy A55": listings *for* a product, not the product."""
    words = fold(title).split()
    if not words:
        return False
    return words[0] in ACCESSORY_WORDS or (bool(set(words) & ACCESSORY_WORDS) and "pour" in words)


def product_name(listing: Listing) -> str:
    """A tidy display name for a new canonical product, from its first listing."""
    t = listing.title
    t = re.sub(r"\b(neuf|new|cachet[ée]e?|scell[ée]e?|original|officiel|promo|prix\s*\w*|livraison[\w ]*|garantie[\w ]*)\b", "", t, flags=re.I)
    colors = "|".join(sorted(c for c in COLORS if len(c) > 2))
    t = re.sub(rf"\b({colors})\b", "", t, flags=re.I)
    t = re.sub(r"\(\s*\)|\[\s*\]|[!*|#]+", " ", t)
    t = re.sub(r"\s+", " ", t).strip(" -–,/")
    return t[:120] or listing.title[:120]


def flag_outliers(prices: list[int], ratio: float = 0.45) -> list[bool]:
    """True for prices that are implausibly low next to the product's other offers."""
    if len(prices) < 3:
        return [False] * len(prices)
    med = statistics.median(prices)
    return [p < med * ratio for p in prices]
