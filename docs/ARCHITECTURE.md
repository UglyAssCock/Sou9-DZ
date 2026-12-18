# Architecture

```
 stores / marketplaces                GitHub Actions (every 6 h)                 Supabase                  Android app
┌──────────────────────┐   feed   ┌────────────────────────────────┐  service ┌──────────────────┐  anon  ┌──────────────┐
│ partner JSON feeds   │ ───────▶ │ collect → clean → match →      │  role    │ products         │  key   │ search RPC   │
│ permitted HTML pages │          │ store → deactivate stale →     │ ───────▶ │ listings         │ ◀───── │ offer_details│
│ official APIs        │          │ roll up daily prices           │          │ product_daily_.. │ (read  │ daily prices │
└──────────────────────┘          └────────────────────────────────┘          └──────────────────┘  only) └──────────────┘
                                                                                                       │ WorkManager: alerts
                                                                                                       ▼ every 6 h
```

## Data model (`supabase/migrations`)

| Table | One row per |
|---|---|
| `sources` | data source, with `enabled` / `terms_verified` |
| `sellers` | store or marketplace vendor (location, delivery wilayas, rating) |
| `products` | **canonical** product, identified by a deterministic `match_key` |
| `listings` | a seller's offer for a product (price in whole DZD, stock, condition, last seen) |
| `listing_prices` | each observed price/stock **change** of a listing (private) |
| `product_daily_prices` | daily best/worst price per product: the chart |
| `pipeline_runs` | run log with per-source statistics (private) |

`products.reference_price` is the 30-day median of the daily best price. A product is a *deal* when today's best price is below it; `discount_pct` is computed in `search_products`.

`search_products(...)` is the app's single read entry point: text (accent-insensitive `ilike` + trigram similarity for typos), category, wilaya, seller, id list, minimum discount, sort. Prices are aggregated **over the offers available in the chosen wilaya**: a seller counts if it delivers nationwide, is located there, or lists the wilaya in `delivery_wilayas`. Headline prices use new items; used ones only count when nothing new is offered.

RLS: anonymous users can only `SELECT` public tables (active listings only). Writes go through the service-role key, used only by the pipeline.

## Pipeline (`pipeline/sou9_pipeline`)

1. **Collect** (`sources/`): `FeedSource` (partner JSON / API exports) or `HtmlSource` (CSS selectors from `sources.yaml`, through `PoliteClient`: identified user agent, robots.txt, crawl-delay, per-host rate limit, backoff on 429/503).
2. **Clean** (`normalize.py`):
   * prices: `"78 900 DA"`, `"168 000,00 DZD"`, `"149 900 دج"`, and the colloquial **millions of centimes** (`"7,2 millions"` = 72 000 DA);
   * condition: new / used / refurbished from the title;
   * wilaya from a code, a French name, an Arabic name or a common alias;
   * category from keywords when the source gives none.
3. **Match** (`matching.py`): a title becomes *features*: brand (with sub-brand aliases: Redmi → Xiaomi), storage and RAM (`8/256`, `8GB+256GB`, `256go/8go`, `1To`), and the remaining significant model words (colours, marketing words and warranty text removed; `PS5` → `playstation 5`).
   * **exact**: same `brand|model words|storage|ram` key;
   * **fuzzy**: same brand, storage and RAM, *identical numbers* and *identical variant words* (pro, max, ultra, lite, plus…), and `token_sort_ratio ≥ 88`. So *Galaxy A54* never joins *A55*, and *Note 13* never joins *Note 13 Pro*;
   * otherwise a new canonical product is created.
   * Accessories (*Coque pour iPhone 15*) are stored but never attached to the product.
   * **Outliers**: an offer below 45 % of the median of the product's other new offers is unmatched (usually an accessory or bait), so it never shows as "best price".
4. **Store**: sellers and listings are upserted; a `listing_prices` row is written only when price or stock changed.
5. **Deactivate** listings not seen for `stale_after_hours` (default 48).
6. **Roll up**: `refresh_product_prices` updates today's daily prices and the reference prices.

A failing source is logged in the run stats and doesn't stop the others.

## App (`app/`)

* `data/` – models, `CatalogRepository` with two implementations: `SupabaseCatalog` (PostgREST over OkHttp) and `SampleCatalog` (demo data). `UserPrefs` (DataStore) keeps wishlist, alerts, wilaya and recent searches.
* `work/PriceAlertWorker` – every 6 h, fetches current best prices of alerted products and notifies once when a target is reached (`AlertRules`, unit-tested).
* `ui/` – Compose screens (Accueil, Recherche, Promos, Favoris, Alertes, Produit, Vendeur), a small design system (`theme/`, `components/`): cream background, ink text, saturated category colours, Bricolage Grotesque display type, starburst price stickers, scrolling ribbons.

`shared/*.json` is the single source for wilayas and categories; `scripts/gen_reference.py` generates the Kotlin and SQL copies, and CI fails if they drift.
