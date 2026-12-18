"""Where the pipeline writes. MemoryStore for tests and dry runs, SupabaseStore for production."""
from __future__ import annotations

import datetime as dt
import json
import statistics
import uuid
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Iterable, Optional, Protocol

import httpx

from .models import ProductRef, RawSeller
from .sources.base import SourceConfig


@dataclass
class ExistingListing:
    id: str
    price: int
    in_stock: bool


@dataclass
class NewProduct:
    match_key: str
    name: str
    brand: Optional[str]
    model: Optional[str]
    category_slug: Optional[str]
    image_url: Optional[str]


class Store(Protocol):
    def start_run(self) -> object: ...
    def finish_run(self, run: object, status: str, stats: dict, error: Optional[str] = None) -> None: ...
    def upsert_sources(self, configs: Iterable[SourceConfig]) -> None: ...
    def load_products(self) -> list[ProductRef]: ...
    def create_products(self, items: list[NewProduct]) -> dict[str, str]: ...      # match_key -> id
    def upsert_sellers(self, source_id: str, sellers: list[RawSeller]) -> dict[str, str]: ...  # external_id -> id
    def load_listings(self, source_id: str) -> dict[str, ExistingListing]: ...
    def upsert_listings(self, rows: list[dict]) -> dict[str, str]: ...             # external_id -> id
    def insert_prices(self, rows: list[dict]) -> None: ...
    def deactivate_stale(self, source_id: str, hours: int) -> int: ...
    def refresh_prices(self, product_ids: list[str]) -> None: ...


def _now() -> str:
    return dt.datetime.now(dt.timezone.utc).isoformat()


# ---------------------------------------------------------------- memory

class MemoryStore:
    def __init__(self):
        self.sources: dict[str, dict] = {}
        self.products: dict[str, dict] = {}
        self.sellers: dict[tuple[str, str], dict] = {}
        self.listings: dict[tuple[str, str], dict] = {}
        self.prices: list[dict] = []
        self.daily: dict[tuple[str, str], dict] = {}
        self.runs: list[dict] = []

    def start_run(self):
        self.runs.append({"status": "running", "started_at": _now()})
        return len(self.runs) - 1

    def finish_run(self, run, status, stats, error=None):
        self.runs[run].update(status=status, stats=stats, error=error, finished_at=_now())

    def upsert_sources(self, configs):
        for c in configs:
            self.sources[c.id] = {"id": c.id, "name": c.name, "kind": c.kind, "enabled": c.enabled}

    def load_products(self):
        return [ProductRef(p["id"], p["match_key"], p["name"], p["brand"], p["category_slug"]) for p in self.products.values()]

    def create_products(self, items):
        out = {}
        for it in items:
            existing = next((p for p in self.products.values() if p["match_key"] == it.match_key), None)
            if existing is None:
                pid = str(uuid.uuid4())
                existing = self.products[pid] = {"id": pid, **asdict(it), "reference_price": None}
            out[it.match_key] = existing["id"]
        return out

    def upsert_sellers(self, source_id, sellers):
        out = {}
        for s in sellers:
            key = (source_id, s.external_id)
            row = self.sellers.get(key) or {"id": str(uuid.uuid4())}
            row.update(asdict(s), source_id=source_id)
            self.sellers[key] = row
            out[s.external_id] = row["id"]
        return out

    def load_listings(self, source_id):
        return {ext: ExistingListing(r["id"], r["price"], r["in_stock"])
                for (src, ext), r in self.listings.items() if src == source_id}

    def upsert_listings(self, rows):
        out = {}
        for r in rows:
            key = (r["source_id"], r["external_id"])
            row = self.listings.get(key) or {"id": str(uuid.uuid4()), "first_seen_at": r["last_seen_at"]}
            row.update(r)
            self.listings[key] = row
            out[r["external_id"]] = row["id"]
        return out

    def insert_prices(self, rows):
        self.prices.extend(rows)

    def deactivate_stale(self, source_id, hours):
        cutoff = dt.datetime.now(dt.timezone.utc) - dt.timedelta(hours=hours)
        n = 0
        for (src, _), r in self.listings.items():
            if src == source_id and r["is_active"] and dt.datetime.fromisoformat(r["last_seen_at"]) < cutoff:
                r["is_active"] = False
                n += 1
        return n

    def refresh_prices(self, product_ids):
        day = dt.date.today().isoformat()
        for pid in product_ids:
            offers = [r for r in self.listings.values() if r.get("product_id") == pid and r["is_active"] and r["in_stock"]]
            if not offers:
                continue
            new = [o["price"] for o in offers if o["condition"] == "new"] or [o["price"] for o in offers]
            self.daily[(pid, day)] = {"min_price": min(new), "max_price": max(new), "offer_count": len(offers)}
            hist = [v["min_price"] for (p, _), v in self.daily.items() if p == pid]
            self.products[pid]["reference_price"] = int(statistics.median_low(hist))
            if not self.products[pid].get("image_url"):
                imgs = [o["image_url"] for o in sorted(offers, key=lambda o: o["last_seen_at"], reverse=True) if o.get("image_url")]
                if imgs:
                    self.products[pid]["image_url"] = imgs[0]

    def dump(self, path: Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps({
            "products": list(self.products.values()),
            "sellers": list(self.sellers.values()),
            "listings": list(self.listings.values()),
            "runs": self.runs,
        }, ensure_ascii=False, indent=2, default=str), encoding="utf-8")


# ---------------------------------------------------------------- supabase

def _chunks(xs: list, n: int = 500):
    for i in range(0, len(xs), n):
        yield xs[i:i + n]


class SupabaseStore:
    """Writes through PostgREST with the service-role key (never shipped in the app)."""

    def __init__(self, url: str, service_key: str):
        self.rest = url.rstrip("/") + "/rest/v1"
        self.http = httpx.Client(timeout=60, headers={
            "apikey": service_key,
            "Authorization": f"Bearer {service_key}",
            "Content-Type": "application/json",
        })

    def _req(self, method: str, path: str, *, params=None, json_body=None, prefer: Optional[str] = None):
        headers = {"Prefer": prefer} if prefer else {}
        r = self.http.request(method, f"{self.rest}/{path}", params=params, json=json_body, headers=headers)
        if r.status_code >= 400:
            raise RuntimeError(f"Supabase {method} {path}: {r.status_code} {r.text[:300]}")
        return r.json() if r.content else None

    def _select_all(self, path: str, params: dict) -> list[dict]:
        out, offset = [], 0
        while True:
            page = self._req("GET", path, params={**params, "limit": 1000, "offset": offset, "order": "id"})
            out += page
            if len(page) < 1000:
                return out
            offset += 1000

    def start_run(self):
        return self._req("POST", "pipeline_runs", json_body={"status": "running"}, prefer="return=representation")[0]["id"]

    def finish_run(self, run, status, stats, error=None):
        self._req("PATCH", "pipeline_runs", params={"id": f"eq.{run}"},
                  json_body={"status": status, "stats": stats, "error": error, "finished_at": _now()})

    def upsert_sources(self, configs):
        rows = [{"id": c.id, "name": c.name, "kind": c.kind if c.kind != "fixture" else "manual", "base_url": c.base_url,
                 "enabled": c.enabled, "terms_verified": c.terms_verified, "terms_notes": c.terms_notes} for c in configs]
        self._req("POST", "sources", params={"on_conflict": "id"}, json_body=rows, prefer="resolution=merge-duplicates")

    def load_products(self):
        rows = self._select_all("products", {"select": "id,match_key,name,brand,category_slug"})
        return [ProductRef(r["id"], r["match_key"], r["name"], r["brand"], r["category_slug"]) for r in rows]

    def create_products(self, items):
        out: dict[str, str] = {}
        for chunk in _chunks([asdict(i) for i in items]):
            for r in self._req("POST", "products", params={"on_conflict": "match_key", "select": "id,match_key"},
                               json_body=chunk, prefer="resolution=ignore-duplicates,return=representation") or []:
                out[r["match_key"]] = r["id"]
        missing = [i.match_key for i in items if i.match_key not in out]
        for chunk in _chunks(missing, 100):
            quoted = ",".join('"' + k.replace('"', '\\"') + '"' for k in chunk)
            for r in self._req("GET", "products", params={"select": "id,match_key", "match_key": f"in.({quoted})"}):
                out[r["match_key"]] = r["id"]
        return out

    def upsert_sellers(self, source_id, sellers):
        rows = [{**asdict(s), "source_id": source_id, "updated_at": _now()} for s in sellers]
        out = {}
        for chunk in _chunks(rows):
            for r in self._req("POST", "sellers", params={"on_conflict": "source_id,external_id", "select": "id,external_id"},
                               json_body=chunk, prefer="resolution=merge-duplicates,return=representation"):
                out[r["external_id"]] = r["id"]
        return out

    def load_listings(self, source_id):
        rows = self._select_all("listings", {"select": "id,external_id,price,in_stock", "source_id": f"eq.{source_id}"})
        return {r["external_id"]: ExistingListing(r["id"], r["price"], r["in_stock"]) for r in rows}

    def upsert_listings(self, rows):
        out = {}
        for chunk in _chunks(rows):
            for r in self._req("POST", "listings", params={"on_conflict": "source_id,external_id", "select": "id,external_id"},
                               json_body=chunk, prefer="resolution=merge-duplicates,return=representation"):
                out[r["external_id"]] = r["id"]
        return out

    def insert_prices(self, rows):
        for chunk in _chunks(rows):
            self._req("POST", "listing_prices", json_body=chunk, prefer="resolution=ignore-duplicates")

    def deactivate_stale(self, source_id, hours):
        return self._req("POST", "rpc/deactivate_stale_listings", json_body={"p_source": source_id, "p_hours": hours}) or 0

    def refresh_prices(self, product_ids):
        for chunk in _chunks(product_ids, 1000):
            self._req("POST", "rpc/refresh_product_prices", json_body={"p_ids": chunk})
            self._req("POST", "rpc/backfill_product_images", json_body={"p_ids": chunk})
