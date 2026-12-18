"""Configurable listing-page adapter, for stores that gave written permission.

Selectors live in sources.yaml, so onboarding a permitted shop needs no code:

    options:
      seller: {external_id: shop-x, name: "Shop X", wilaya: "Oran"}
      pages: ["https://shop-x.dz/telephones?page={n}"]
      max_pages: 5
      item: "div.product"
      fields: {title: "h2", price: ".price", url: "a@href", image_url: "img@src", external_id: "@data-id"}

Requests go through PoliteClient (robots.txt, crawl-delay, identified user agent).
"""
from __future__ import annotations

from typing import Iterator, Optional
from urllib.parse import urljoin

from selectolax.parser import HTMLParser, Node

from ..http import Disallowed, PoliteClient
from ..models import RawListing, RawSeller
from ..reference import wilaya_code
from .base import NotConfigured, Source


def _extract(node: Node, spec: str) -> Optional[str]:
    """'h2' -> text of h2; 'a@href' -> attribute; '@data-id' -> attribute of the item itself."""
    sel, _, attr = spec.partition("@")
    target = node.css_first(sel) if sel else node
    if target is None:
        return None
    if attr:
        return target.attributes.get(attr)
    return target.text(strip=True)


class HtmlSource(Source):
    def fetch(self) -> Iterator[RawListing]:
        o = self.config.options
        for key in ("seller", "pages", "item", "fields"):
            if key not in o:
                raise NotConfigured(f"{self.config.id}: options.{key} is required")
        s = o["seller"]
        seller = RawSeller(
            external_id=str(s["external_id"]), name=s["name"], kind=s.get("kind", "local_shop"),
            wilaya_code=wilaya_code(s.get("wilaya")), delivers_nationwide=bool(s.get("delivers_nationwide", False)),
            website=self.config.base_url,
        )
        client = PoliteClient(min_delay_s=float(o.get("delay_s", 3)))
        try:
            for template in o["pages"]:
                for n in range(1, int(o.get("max_pages", 1)) + 1):
                    url = template.format(n=n)
                    try:
                        html = client.get(url).text
                    except Disallowed:
                        break
                    items = HTMLParser(html).css(o["item"])
                    if not items:
                        break
                    for node in items:
                        f = {k: _extract(node, v) for k, v in o["fields"].items()}
                        link = urljoin(url, f["url"]) if f.get("url") else None
                        ext = f.get("external_id") or link
                        if not ext or not f.get("title"):
                            continue
                        yield RawListing(
                            source_id=self.config.id, external_id=ext, seller=seller, title=f["title"],
                            price=f.get("price"), old_price=f.get("old_price"), url=link,
                            image_url=urljoin(url, f["image_url"]) if f.get("image_url") else None,
                            in_stock=not (f.get("stock") or "").lower().startswith(("rupture", "epuise", "épuisé")),
                            category_hint=o.get("category"),
                        )
                    if "{n}" not in template:
                        break
        finally:
            client.close()
