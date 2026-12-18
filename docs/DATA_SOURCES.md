# Data sources

## Rule

**A source is collected only when `enabled: true` and `terms_verified: true` in `pipeline/sources.yaml`.** The pipeline enforces this. `terms_verified` means someone has checked, and written in `terms_notes` who checked what and when:

- [ ] The site's terms of use allow automated access to prices, **or** we have written permission, **or** we use an official API/feed within its licence.
- [ ] `robots.txt` allows the pages (enforced by `PoliteClient` anyway).
- [ ] No personal data is stored: for classifieds, only store accounts, never private sellers' names or phone numbers.
- [ ] Images: link to the store's image URL, or get permission before re-hosting.
- [ ] Rate: the source's `min_interval` / crawl-delay is respected; default is one request every 3 s per host and a run every 6 h.

## Candidates

| Source | Kind | Status | Route to access |
|---|---|---|---|
| Ouedkniss | classifieds marketplace | disabled | Ask for an API / data partnership; store accounts only |
| Jumia Algérie | marketplace | disabled | Ask for a partner or affiliate product feed |
| UNO | retailer | disabled | Partner feed (JSON export) |
| Ardis | retailer | disabled | Partner feed |
| Batolis | retailer | disabled | Partner feed |
| Local shops | retailer / shop | template `example_local_shop` | Shop sends a feed, or gives written permission for its pages (`html` kind) |

## Onboarding a store

1. **Best: a feed.** The store publishes a JSON file in the [feed format](FEED_FORMAT.md) at a URL (optionally behind a token). Add:
   ```yaml
   - id: shop_x
     name: Shop X
     kind: partner_feed
     enabled: true
     terms_verified: true
     terms_notes: "Partner agreement signed 2027-01-10 (A. B.)"
     options: {url: "https://shop-x.dz/sou9-feed.json", token_env: SHOP_X_FEED_TOKEN}
   ```
   and the secret `SHOP_X_FEED_TOKEN` in the repository, plus its line in `.github/workflows/pipeline.yml`.
2. **With permission to read pages:** copy `example_local_shop`, fill the CSS selectors, test with `python -m sou9_pipeline.run --source shop_x --dry-run` and look at `out/dry_run.json`.
3. Check the matching on the dry-run output: unmatched listings and new products show up in the run stats.
