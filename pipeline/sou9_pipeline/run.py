"""Run the pipeline.

    python -m sou9_pipeline.run                 # all collectable sources, dry run unless Supabase env is set
    python -m sou9_pipeline.run --source demo   # one source
    python -m sou9_pipeline.run --dry-run       # never write to Supabase; dump to out/dry_run.json

Env: SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY (GitHub Actions secrets).
"""
from __future__ import annotations

import argparse
import datetime as dt
import logging
import os
import sys
from collections import defaultdict
from pathlib import Path

import yaml

from .matching import Matcher, flag_outliers, product_name
from .models import Listing, ProductRef
from .normalize import clean
from .sources import SourceConfig, build_source
from .sources.base import NotConfigured
from .store import MemoryStore, NewProduct, Store, SupabaseStore

log = logging.getLogger("sou9")
ROOT = Path(__file__).resolve().parent.parent


def load_configs(path: Path) -> list[SourceConfig]:
    data = yaml.safe_load(path.read_text(encoding="utf-8"))
    return [SourceConfig(**s) for s in data["sources"]]


def process(listings: list[Listing], source_id: str, store: Store) -> tuple[dict, list[str]]:
    """Match and store one source's cleaned listings. Returns (statistics, touched product ids)."""
    stats = defaultdict(int)
    # Last occurrence wins when a source repeats a listing.
    listings = list({l.external_id: l for l in listings}.values())

    matcher = Matcher(store.load_products())
    pending: dict[str, NewProduct] = {}
    assigned: dict[str, tuple[str | None, float]] = {}   # external_id -> (match_key, confidence)
    for l in listings:
        m = matcher.match(l)
        if m.product is not None:
            assigned[l.external_id] = (m.product.match_key, m.confidence)
            stats["matched_existing" if m.key not in pending else "matched_new"] += 1
        elif m.is_new and m.key:
            pending.setdefault(m.key, NewProduct(m.key, product_name(l), l.features.brand, l.features.model, l.category, l.image_url))
            # Register right away so later listings of the same product in this batch match it.
            matcher.add(ProductRef("pending:" + m.key, m.key, pending[m.key].name, l.features.brand, l.category))
            assigned[l.external_id] = (m.key, 1.0)
            stats["new_products"] += 1
        else:
            assigned[l.external_id] = (None, 0.0)
            stats["unmatched"] += 1

    key_to_id = {p.match_key: p.id for p in store.load_products()}
    if pending:
        key_to_id.update(store.create_products(list(pending.values())))

    # Sanity: implausibly cheap offers are unmatched rather than shown as "best price".
    by_product: dict[str, list[Listing]] = defaultdict(list)
    for l in listings:
        k = assigned[l.external_id][0]
        if k:
            by_product[k].append(l)
    for k, group in by_product.items():
        new = [g for g in group if g.condition == "new"]
        for g, bad in zip(new, flag_outliers([g.price for g in new])):
            if bad:
                assigned[g.external_id] = (None, 0.0)
                stats["outliers"] += 1

    sellers = {l.seller.external_id: l.seller for l in listings}
    seller_ids = store.upsert_sellers(source_id, list(sellers.values()))
    existing = store.load_listings(source_id)
    now = dt.datetime.now(dt.timezone.utc).isoformat()

    rows, touched = [], set()
    for l in listings:
        key, conf = assigned[l.external_id]
        pid = key_to_id.get(key) if key else None
        if pid:
            touched.add(pid)
        rows.append({
            "source_id": source_id, "external_id": l.external_id, "seller_id": seller_ids[l.seller.external_id],
            "product_id": pid, "match_confidence": round(conf, 3), "title": l.title, "url": l.url, "image_url": l.image_url,
            "price": l.price, "old_price": l.old_price, "condition": l.condition, "in_stock": l.in_stock,
            "wilaya_code": l.wilaya_code, "last_seen_at": now, "is_active": True,
        })
    ids = store.upsert_listings(rows)

    price_rows = []
    for l in listings:
        before = existing.get(l.external_id)
        if before is None or before.price != l.price or before.in_stock != l.in_stock:
            price_rows.append({"listing_id": ids[l.external_id], "observed_at": now, "price": l.price, "in_stock": l.in_stock})
            if before is not None:
                stats["price_changes"] += 1
    store.insert_prices(price_rows)
    stats["listings"] = len(listings)
    return dict(stats), sorted(touched)


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--config", default=str(ROOT / "sources.yaml"))
    ap.add_argument("--source", action="append", help="only these source ids")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--include-fixtures", action="store_true",
                    help="also write fixture sources to Supabase (staging only: fixtures are fictional)")
    args = ap.parse_args(argv)
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")

    configs = load_configs(Path(args.config))
    url, key = os.environ.get("SUPABASE_URL"), os.environ.get("SUPABASE_SERVICE_ROLE_KEY")
    dry = args.dry_run or not (url and key)
    store: Store = MemoryStore() if dry else SupabaseStore(url, key)
    log.info("mode: %s", "dry run (memory)" if dry else "supabase")

    store.upsert_sources([c for c in configs if c.kind != "fixture" or dry])
    run = store.start_run()
    summary, failures, all_touched = {}, 0, set()
    for cfg in configs:
        if args.source and cfg.id not in args.source:
            continue
        if cfg.kind == "fixture" and not dry and not args.include_fixtures:
            log.info("skip %s (fixture data is never written to the live database)", cfg.id)
            continue
        if not cfg.collectable:
            reason = "disabled" if not cfg.enabled else "terms not verified"
            log.info("skip %s (%s)", cfg.id, reason)
            continue
        try:
            raws = list(build_source(cfg).fetch())
            cleaned = [c for c in (clean(r) for r in raws) if c]
            stats, touched = process(cleaned, cfg.id, store)
            stats["raw"], stats["rejected"] = len(raws), len(raws) - len(cleaned)
            stats["deactivated"] = store.deactivate_stale(cfg.id, cfg.stale_after_hours)
            all_touched.update(touched)
            summary[cfg.id] = stats
            log.info("%s: %s", cfg.id, stats)
        except NotConfigured as e:
            log.warning("skip %s: %s", cfg.id, e)
        except Exception as e:  # one broken source must not stop the others
            failures += 1
            summary[cfg.id] = {"error": str(e)[:500]}
            log.exception("source %s failed", cfg.id)

    if all_touched:
        store.refresh_prices(sorted(all_touched))
    status = "failed" if failures and len(summary) == failures else "ok"
    store.finish_run(run, status, summary)
    if isinstance(store, MemoryStore):
        store.dump(ROOT / "out" / "dry_run.json")
        log.info("dry run written to out/dry_run.json")
    return 1 if status == "failed" else 0


if __name__ == "__main__":
    sys.exit(main())
