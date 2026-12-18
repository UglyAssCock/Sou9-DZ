"""Wilayas and categories, shared with the app (see /shared)."""
from __future__ import annotations

import json
import re
import unicodedata
from functools import lru_cache
from pathlib import Path
from typing import Optional

SHARED = Path(__file__).resolve().parents[2] / "shared"


def fold(s: str) -> str:
    """Lowercase, strip accents, keep letters/digits separated by single spaces."""
    s = unicodedata.normalize("NFKD", s.lower())
    s = "".join(c for c in s if not unicodedata.combining(c))
    return re.sub(r"[^\w]+", " ", s, flags=re.UNICODE).strip()


@lru_cache
def wilayas() -> list[tuple[int, str, str]]:
    return [tuple(w) for w in json.loads((SHARED / "wilayas.json").read_text(encoding="utf-8"))]


@lru_cache
def categories() -> list[dict]:
    return json.loads((SHARED / "categories.json").read_text(encoding="utf-8"))


_ALIASES = {
    "alger": 16, "algiers": 16, "dzair": 16, "bab ezzouar": 16, "hydra": 16,
    "wahran": 31, "bejaia": 6, "bgayet": 6, "tizi": 15, "bba": 34, "bordj": 34, "sba": 22, "constantine": 25, "qacentina": 25,
}


def wilaya_code(text: object) -> Optional[int]:
    """'16', '16 - Alger', 'Oran', 'وهران', 'Bordj Bou Arreridj' -> code."""
    if text is None:
        return None
    if isinstance(text, int):
        return text if 1 <= text <= len(wilayas()) else None
    raw = str(text).strip()
    m = re.match(r"^\s*(\d{1,2})\b", raw)
    if m and 1 <= int(m.group(1)) <= len(wilayas()):
        return int(m.group(1))
    f = fold(raw)
    for code, fr, ar in wilayas():
        if f == fold(fr) or raw == ar:
            return code
    # Longest names first so "sidi bel abbes" wins over shorter partial hits.
    for code, fr, ar in sorted(wilayas(), key=lambda w: -len(w[1])):
        if re.search(rf"\b{re.escape(fold(fr))}\b", f) or ar in raw:
            return code
    for alias, code in _ALIASES.items():
        if re.search(rf"\b{alias}\b", f):
            return code
    return None


def guess_category(title: str, hint: Optional[str] = None) -> Optional[str]:
    slugs = {c["slug"] for c in categories()}
    if hint and hint in slugs:
        return hint
    f = f" {fold(title)} "
    best, best_len = None, 0
    for c in categories():
        for kw in c["keywords"]:
            k = f" {fold(kw)} "
            if k in f and len(k) > best_len:
                best, best_len = c["slug"], len(k)
    return best
