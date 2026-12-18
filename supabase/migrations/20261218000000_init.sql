-- Sou9 DZ: price-comparison catalogue.
--
-- Writers: only the pipeline, with the service-role key (bypasses RLS).
-- Readers: the Android app, with the anon key: SELECT on public tables/views + the search RPC.

create extension if not exists pg_trgm;
create extension if not exists unaccent;

-- unaccent() is STABLE; wrap it so it can be used in an index expression.
create or replace function public.f_unaccent(text) returns text
language sql immutable parallel safe strict
as $$ select public.unaccent('public.unaccent'::regdictionary, $1) $$;

-- ---------------------------------------------------------------- reference data

create table public.categories (
  slug     text primary key,
  name_fr  text not null,
  name_ar  text not null,
  sort     int  not null default 0
);

create table public.wilayas (
  code     int  primary key,
  name_fr  text not null,
  name_ar  text not null
);

-- Where listings come from. A source is only collected when enabled AND its terms
-- (API licence, partner agreement, or written permission) have been checked.
create table public.sources (
  id              text primary key,             -- 'jumia_dz', 'partner_feed_x', ...
  name            text not null,
  kind            text not null check (kind in ('api', 'partner_feed', 'html', 'manual')),
  base_url        text,
  enabled         boolean not null default false,
  terms_verified  boolean not null default false,
  terms_notes     text,
  min_interval_minutes int not null default 360,
  created_at      timestamptz not null default now()
);

-- ---------------------------------------------------------------- catalogue

create table public.sellers (
  id                  uuid primary key default gen_random_uuid(),
  source_id           text not null references public.sources(id),
  external_id         text not null,
  name                text not null,
  kind                text not null default 'retailer' check (kind in ('marketplace', 'retailer', 'local_shop')),
  wilaya_code         int references public.wilayas(code),
  delivers_nationwide boolean not null default false,
  delivery_wilayas    int[] not null default '{}',
  rating              numeric(2,1),
  verified            boolean not null default false,
  website             text,
  phone               text,
  description         text,
  created_at          timestamptz not null default now(),
  updated_at          timestamptz not null default now(),
  unique (source_id, external_id)
);

-- Canonical products: one row per real-world product, whatever the store.
create table public.products (
  id               uuid primary key default gen_random_uuid(),
  match_key        text not null unique,          -- deterministic key from the matcher (brand|model|variant)
  name             text not null,
  brand            text,
  model            text,
  category_slug    text references public.categories(slug),
  image_url        text,
  specs            jsonb not null default '{}',
  reference_price  bigint,                        -- 30-day median of the daily best price, maintained by the pipeline
  created_at       timestamptz not null default now(),
  updated_at       timestamptz not null default now()
);
create index products_name_trgm on public.products using gin (public.f_unaccent(lower(name || ' ' || coalesce(brand, ''))) gin_trgm_ops);
create index products_category on public.products (category_slug);

-- One store's listing. Prices are integer dinars (DZD).
create table public.listings (
  id                uuid primary key default gen_random_uuid(),
  source_id         text not null references public.sources(id),
  external_id       text not null,
  seller_id         uuid not null references public.sellers(id) on delete cascade,
  product_id        uuid references public.products(id) on delete set null,
  match_confidence  real,
  title             text not null,
  url               text,
  image_url         text,
  price             bigint not null check (price > 0),
  old_price         bigint,
  condition         text not null default 'new' check (condition in ('new', 'used', 'refurbished')),
  in_stock          boolean not null default true,
  wilaya_code       int references public.wilayas(code),
  first_seen_at     timestamptz not null default now(),
  last_seen_at      timestamptz not null default now(),
  is_active         boolean not null default true,  -- false once the listing disappeared from its source
  unique (source_id, external_id)
);
create index listings_product on public.listings (product_id) where is_active;
create index listings_seller on public.listings (seller_id) where is_active;

-- Every observed price change of a listing (only written when price or stock changes).
create table public.listing_prices (
  listing_id   uuid not null references public.listings(id) on delete cascade,
  observed_at  timestamptz not null default now(),
  price        bigint not null,
  in_stock     boolean not null,
  primary key (listing_id, observed_at)
);

-- Daily roll-up per canonical product: what the app charts.
create table public.product_daily_prices (
  product_id   uuid not null references public.products(id) on delete cascade,
  day          date not null,
  min_price    bigint not null,
  max_price    bigint not null,
  offer_count  int not null,
  primary key (product_id, day)
);

create table public.pipeline_runs (
  id           bigserial primary key,
  started_at   timestamptz not null default now(),
  finished_at  timestamptz,
  status       text not null default 'running' check (status in ('running', 'ok', 'failed')),
  stats        jsonb not null default '{}',
  error        text
);

-- ---------------------------------------------------------------- public read models

create view public.sellers_public with (security_invoker = true) as
  select s.id, s.name, s.kind, s.wilaya_code, s.delivers_nationwide, s.delivery_wilayas,
         s.rating, s.verified, s.website, s.phone, s.description, src.name as source_name
  from public.sellers s join public.sources src on src.id = s.source_id;

create view public.offer_details with (security_invoker = true) as
  select l.id, l.product_id, l.title, l.url, l.price, l.old_price, l.in_stock, l.condition,
         l.wilaya_code, l.last_seen_at, l.source_id,
         s.id as seller_id, s.name as seller_name, s.kind as seller_kind,
         s.wilaya_code as seller_wilaya_code, s.delivers_nationwide, s.delivery_wilayas,
         s.rating as seller_rating, s.verified as seller_verified,
         src.name as source_name
  from public.listings l
  join public.sellers s on s.id = l.seller_id
  join public.sources src on src.id = l.source_id
  where l.is_active and l.product_id is not null;

-- One search entry point for the app: text, category, wilaya, seller, id list, deals.
-- Prices are aggregated per product over the offers available in the chosen wilaya.
create or replace function public.search_products(
  p_query         text    default null,
  p_category      text    default null,
  p_wilaya        int     default null,
  p_sort          text    default 'relevance',   -- relevance | price_asc | price_desc | discount
  p_in_stock_only boolean default true,
  p_min_discount  int     default 0,
  p_seller        uuid    default null,
  p_ids           uuid[]  default null,
  p_limit         int     default 40,
  p_offset        int     default 0
)
returns table (
  id uuid, name text, brand text, category_slug text, image_url text,
  best_price bigint, max_price bigint, offer_count int, reference_price bigint,
  discount_pct int, in_stock boolean, updated_at timestamptz
)
language sql stable
set search_path = public
as $$
  with q as (
    select nullif(btrim(public.f_unaccent(lower(coalesce(p_query, '')))), '') as qt
  ),
  offers as (
    select l.product_id, l.price, l.in_stock, l.condition, l.last_seen_at
    from public.listings l
    join public.sellers s on s.id = l.seller_id
    where l.is_active and l.product_id is not null
      and (not p_in_stock_only or l.in_stock)
      and (p_seller is null or l.seller_id = p_seller)
      and (p_ids is null or l.product_id = any(p_ids))
      and (p_wilaya is null or s.delivers_nationwide
           or coalesce(l.wilaya_code, s.wilaya_code) = p_wilaya
           or p_wilaya = any(s.delivery_wilayas))
  ),
  agg as (
    select o.product_id,
           -- headline prices compare new items; used ones only when nothing new is offered
           coalesce(min(o.price) filter (where o.condition = 'new'), min(o.price)) as best,
           coalesce(max(o.price) filter (where o.condition = 'new'), max(o.price)) as worst,
           count(*)::int as n,
           bool_or(o.in_stock) as stock,
           max(o.last_seen_at) as upd
    from offers o
    group by o.product_id
  ),
  ranked as (
    select p.id, p.name, p.brand, p.category_slug, p.image_url,
           a.best, a.worst, a.n, p.reference_price,
           case when p.reference_price > a.best
                then floor(100.0 * (p.reference_price - a.best) / p.reference_price)::int else 0 end as disc,
           a.stock, a.upd,
           case when (select qt from q) is null then 0
                else similarity(public.f_unaccent(lower(p.name || ' ' || coalesce(p.brand, ''))), (select qt from q)) end as score
    from public.products p
    join agg a on a.product_id = p.id
    where (p_category is null or p.category_slug = p_category)
      and ((select qt from q) is null
           or public.f_unaccent(lower(p.name || ' ' || coalesce(p.brand, ''))) ilike '%' || (select qt from q) || '%'
           or public.f_unaccent(lower(p.name || ' ' || coalesce(p.brand, ''))) % (select qt from q))
  )
  select r.id, r.name, r.brand, r.category_slug, r.image_url, r.best, r.worst, r.n, r.reference_price,
         r.disc, r.stock, r.upd
  from ranked r
  where r.disc >= coalesce(p_min_discount, 0)
  order by
    case when p_sort = 'price_asc'  then r.best end asc  nulls last,
    case when p_sort = 'price_desc' then r.best end desc nulls last,
    case when p_sort = 'discount'   then r.disc end desc nulls last,
    r.score desc,
    r.n desc,
    r.best asc
  limit least(greatest(coalesce(p_limit, 40), 1), 100)
  offset greatest(coalesce(p_offset, 0), 0);
$$;

-- ---------------------------------------------------------------- pipeline helpers

-- Recompute daily roll-ups and reference prices for the given products (or all when null).
create or replace function public.refresh_product_prices(p_ids uuid[] default null)
returns void
language sql
set search_path = public
as $$
  insert into public.product_daily_prices (product_id, day, min_price, max_price, offer_count)
  select l.product_id, (now() at time zone 'Africa/Algiers')::date,
         coalesce(min(l.price) filter (where l.condition = 'new'), min(l.price)),
         coalesce(max(l.price) filter (where l.condition = 'new'), max(l.price)),
         count(*)
  from public.listings l
  where l.is_active and l.in_stock and l.product_id is not null
    and (p_ids is null or l.product_id = any(p_ids))
  group by l.product_id
  on conflict (product_id, day) do update
    set min_price = excluded.min_price, max_price = excluded.max_price, offer_count = excluded.offer_count;

  update public.products p
  set reference_price = sub.median, updated_at = now()
  from (
    select product_id, percentile_disc(0.5) within group (order by min_price) as median
    from public.product_daily_prices
    where day >= (now() at time zone 'Africa/Algiers')::date - 30
      and (p_ids is null or product_id = any(p_ids))
    group by product_id
  ) sub
  where sub.product_id = p.id;
$$;

-- Listings not seen for p_hours are considered gone.
create or replace function public.deactivate_stale_listings(p_source text, p_hours int default 48)
returns int
language sql
set search_path = public
as $$
  with gone as (
    update public.listings set is_active = false
    where source_id = p_source and is_active and last_seen_at < now() - make_interval(hours => p_hours)
    returning 1
  )
  select count(*)::int from gone;
$$;

-- ---------------------------------------------------------------- security

alter table public.categories            enable row level security;
alter table public.wilayas               enable row level security;
alter table public.sources               enable row level security;
alter table public.sellers               enable row level security;
alter table public.products              enable row level security;
alter table public.listings              enable row level security;
alter table public.listing_prices        enable row level security;
alter table public.product_daily_prices  enable row level security;
alter table public.pipeline_runs         enable row level security;

create policy "public read" on public.categories           for select to anon, authenticated using (true);
create policy "public read" on public.wilayas              for select to anon, authenticated using (true);
create policy "public read" on public.sources              for select to anon, authenticated using (true);
create policy "public read" on public.sellers              for select to anon, authenticated using (true);
create policy "public read" on public.products             for select to anon, authenticated using (true);
create policy "public read" on public.listings             for select to anon, authenticated using (is_active);
create policy "public read" on public.product_daily_prices for select to anon, authenticated using (true);
-- listing_prices and pipeline_runs: no public policy, so they stay private.

revoke execute on function public.refresh_product_prices(uuid[]) from public, anon, authenticated;
revoke execute on function public.deactivate_stale_listings(text, int) from public, anon, authenticated;
grant execute on function public.search_products(text, text, int, text, boolean, int, uuid, uuid[], int, int) to anon, authenticated;

-- Explicit read grants (Supabase grants these by default; stated here so the intent is visible).
grant usage on schema public to anon, authenticated;
grant select on public.categories, public.wilayas, public.sources, public.sellers, public.products,
                public.listings, public.product_daily_prices, public.sellers_public, public.offer_details
  to anon, authenticated;
