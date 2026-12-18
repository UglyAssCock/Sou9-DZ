"""Partner feeds: stores push (or host) a JSON file in the Sou9 feed format.

This is the preferred way to onboard a store: no scraping, accurate stock and prices.
Format (see docs/FEED_FORMAT.md):

    {"sellers": [{"external_id": "...", "name": "...", "kind": "retailer",
                  "wilaya": "Alger", "delivers_nationwide": true,
                  "listings": [{"external_id": "...", "title": "...", "price": "78 900 DA", ...}]}]}
"""
from __future__ import annotations

import json
import os
from pathlib import Path
from typing import Iterator

import httpx

from ..http import USER_AGENT
from ..models import RawListing, RawSeller
from ..reference import wilaya_code
from .base import NotConfigured, Source


class FeedSource(Source):
    def _load(self) -> dict:
        opts = self.config.options
        if "path" in opts:
            path = Path(opts["path"])
            if not path.is_absolute():
                path = Path(__file__).resolve().parents[2] / path
            return json.loads(path.read_text(encoding="utf-8"))
        url = opts.get("url") or self.config.base_url
        if not url:
            raise NotConfigured(f"{self.config.id}: feed needs options.url or options.path")
        headers = {"User-Agent": USER_AGENT}
        token_env = opts.get("token_env")
        if token_env:
            token = os.environ.get(token_env)
            if not token:
                raise NotConfigured(f"{self.config.id}: secret {token_env} is not set")
            headers["Authorization"] = f"Bearer {token}"
        r = httpx.get(url, headers=headers, timeout=60, follow_redirects=True)
        r.raise_for_status()
        return r.json()

    def fetch(self) -> Iterator[RawListing]:
        data = self._load()
        for s in data.get("sellers", []):
            seller = RawSeller(
                external_id=str(s["external_id"]),
                name=s["name"],
                kind=s.get("kind", "retailer"),
                wilaya_code=wilaya_code(s.get("wilaya")),
                delivers_nationwide=bool(s.get("delivers_nationwide", False)),
                delivery_wilayas=[c for c in (wilaya_code(w) for w in s.get("delivery_wilayas", [])) if c],
                rating=s.get("rating"),
                website=s.get("website"),
                phone=s.get("phone"),
                description=s.get("description"),
            )
            for item in s.get("listings", []):
                yield RawListing(
                    source_id=self.config.id,
                    external_id=str(item["external_id"]),
                    seller=seller,
                    title=item.get("title", ""),
                    price=item.get("price"),
                    old_price=item.get("old_price"),
                    url=item.get("url"),
                    image_url=item.get("image_url"),
                    in_stock=item.get("in_stock", True),
                    category_hint=item.get("category"),
                    brand_hint=item.get("brand"),
                    location=item.get("wilaya"),
                    condition_hint=item.get("condition"),
                )
