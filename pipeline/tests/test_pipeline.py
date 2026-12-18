from pathlib import Path

from sou9_pipeline.normalize import clean
from sou9_pipeline.run import load_configs, process
from sou9_pipeline.sources import build_source
from sou9_pipeline.store import MemoryStore

ROOT = Path(__file__).resolve().parent.parent


def run_demo(store):
    cfg = next(c for c in load_configs(ROOT / "sources.yaml") if c.id == "demo")
    raws = list(build_source(cfg).fetch())
    cleaned = [c for c in (clean(r) for r in raws) if c]
    stats, touched = process(cleaned, "demo", store)
    store.refresh_prices(touched)
    return raws, cleaned, stats


def products_by_name(store):
    return {p["match_key"]: p for p in store.products.values()}


def test_demo_feed_end_to_end():
    store = MemoryStore()
    raws, cleaned, stats = run_demo(store)

    assert len(raws) - len(cleaned) == 1                     # the empty-title row is rejected
    assert stats["outliers"] == 1                            # the 9 900 DA "Galaxy A55"

    # Three stores list the Galaxy A55 under different spellings: one product, three live offers.
    a55 = next(p for k, p in products_by_name(store).items() if k.startswith("samsung|a55 galaxy|256gb"))
    offers = [l for l in store.listings.values() if l["product_id"] == a55["id"]]
    assert sorted(o["price"] for o in offers) == [69900, 71500, 72000]

    # Redmi Note 13 and Note 13 Pro stay separate; Pro is listed by two stores.
    keys = list(products_by_name(store))
    assert sum(k.startswith("xiaomi|") for k in keys) == 2
    pro = next(p for k, p in products_by_name(store).items() if k.startswith("xiaomi|") and " pro" in k)
    assert len([l for l in store.listings.values() if l["product_id"] == pro["id"]]) == 2

    # PS5 written two ways is one product.
    assert sum(k.startswith("sony|") for k in keys) == 1

    # The accessory is stored but never attached to a product.
    coque = store.listings[("demo", "BT-005")]
    assert coque["product_id"] is None

    # Wilayas resolved from "16 - Alger", "Oran" and Arabic "قسنطينة".
    assert {s["name"]: s["wilaya_code"] for s in store.sellers.values()} == {
        "Bab Ezzouar Tech": 16, "Wahran Mobile": 31, "Cirta Électro": 25}

    # Daily roll-up uses new, in-stock offers: the used iPhone and the out-of-stock one don't set the price.
    ip15 = next(p for k, p in products_by_name(store).items() if k.startswith("apple|"))
    day = next(v for (pid, _), v in store.daily.items() if pid == ip15["id"])
    assert day["min_price"] == 168000


def test_second_run_records_only_changes():
    store = MemoryStore()
    run_demo(store)
    first = len(store.prices)
    _, _, stats = run_demo(store)
    assert len(store.prices) == first           # nothing changed, nothing recorded
    assert stats.get("price_changes", 0) == 0
    assert stats.get("new_products", 0) == 0    # everything matches existing products now


def test_products_get_a_photo_from_any_store_listing():
    store = MemoryStore()
    run_demo(store)
    a55 = next(p for k, p in products_by_name(store).items() if k.startswith("samsung|a55"))
    # The first listing seen had no image; another store's listing provides one.
    assert a55["image_url"] == "https://cdn.example.dz/galaxy-a55.jpg"
