# Sou9 DZ

**Le bon prix, partout.** Sou9 DZ helps people in Algeria find a product, compare its price across stores and marketplaces, follow its price history and get told when it drops, without visiting ten websites.

![Accueil, Recherche, Produit, Bons plans](docs/screens.png)

*Rendered from the real Compose screens by `ScreenshotTest` (demo data).*

| | |
|---|---|
| **App** | Android, Kotlin + Jetpack Compose (`app/`) |
| **Backend** | Supabase (PostgreSQL + PostgREST) (`supabase/`) |
| **Automation** | Python pipeline run by GitHub Actions every 6 h (`pipeline/`) |
| **APK** | Built by GitHub Actions on every push; attached to a GitHub release on `v*` tags |

## Features

| Feature | Where |
|---|---|
| Product discovery by category | Home → Catégories, Recherche filters |
| Price comparison between sellers | Product page → *Les offres*, best price highlighted |
| Best deals | *Promos* tab: best price vs. the product's 30-day median |
| Price history | Product page chart (30 days / 3 months / 1 year), touch to read a day |
| Price alerts | Product page → *Alerte prix*; checked every 6 h on the phone, notification when reached |
| Wilaya filter | Wilaya chip (all 58), applied to search, deals and offers |
| Smart search | Accent- and typo-tolerant (`pg_trgm` + `unaccent`) |
| Wishlist | Heart on any product; *Favoris* tab |
| Seller profiles | Tap a seller: location, delivery area, rating, products |
| Availability | Out-of-stock and stale listings are flagged or removed automatically |

The app works without an account: wishlist, alerts and wilaya are stored on the device.

## Repository layout

```
app/                  Android app (Compose, Material 3)
pipeline/             Data pipeline: collect → clean → match → store → roll up
  sources.yaml        Which sources exist, and whether we're allowed to collect them
supabase/
  migrations/         Schema, search RPC, RLS
  seed.sql            Wilayas + categories (generated)
  tests/smoke.sql     DB assertions run in CI
shared/               Wilayas and categories: single source of truth
scripts/              gen_reference.py: shared/*.json → Kotlin + seed.sql
docs/                 Architecture, data sources, feed format
.github/workflows/    APK build, pipeline schedule, checks, DB deploy
```

## Quick start

### Run the app on demo data

Open the project in Android Studio (or `./gradlew assembleDebug`). With no backend configured the app uses a bundled demo catalogue with **fictional sellers and illustrative prices** and says so on the home screen.

### Connect the backend

1. Create a Supabase project.
2. Apply the schema: run the **Deploy database** workflow (needs the `SUPABASE_DB_URL` secret), or paste `supabase/migrations/*.sql` then `supabase/seed.sql` in the SQL editor.
3. Point the app at it. Locally, in `local.properties`:
   ```properties
   SUPABASE_URL=https://xxxx.supabase.co
   SUPABASE_ANON_KEY=eyJ...
   ```
   In CI, set the repository **variables** `SUPABASE_URL` and `SUPABASE_ANON_KEY` (the anon key is public by design; RLS only allows reads).
4. Let the pipeline write: set the repository **secrets** `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY`. The service-role key must never go into the app.

### Run the pipeline locally

```bash
cd pipeline
pip install -r requirements.txt
python -m pytest
python -m sou9_pipeline.run --dry-run     # writes out/dry_run.json, touches nothing
```

## Getting the APK

* **Every push** touching the app: *Actions → Android APK → run → Artifacts → `sou9-dz-debug-…`*.
* **Releases**: push a tag `v0.1.0` → the workflow builds debug + release APKs and attaches them to a GitHub release.
* **Signing**: add secrets `SIGNING_KEYSTORE_BASE64` (`base64 -w0 release.jks`), `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`. Without them the release APK is unsigned; the debug APK is always installable.

## Data sources and permissions

No store is collected until someone has checked that we are allowed to. Each source in `pipeline/sources.yaml` has `enabled` and `terms_verified` flags, and the pipeline refuses to collect a source unless both are true. Ouedkniss, Jumia, UNO, Ardis and Batolis are listed but **disabled** until access is confirmed. The preferred route is a **partner feed** the store sends us (see [docs/FEED_FORMAT.md](docs/FEED_FORMAT.md)). Read [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md) before enabling anything.

## More

* [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): how the parts fit, the matching algorithm, the data model
* [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md): onboarding a source, legal checklist
* [docs/FEED_FORMAT.md](docs/FEED_FORMAT.md): the JSON format stores can send
