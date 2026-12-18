-- Product photos and longer browsing.
--
-- 1. Products take their photo from their listings: the most recently seen in-stock
--    listing that has an image. Runs with every price refresh, so a product gets a
--    photo as soon as any store's feed provides one.
-- 2. search_products returns up to 500 rows per call (the app pages by 40).

create or replace function public.backfill_product_images(p_ids uuid[] default null)
returns int
language sql
set search_path = public
as $$
  with pick as (
    select distinct on (l.product_id) l.product_id, l.image_url
    from public.listings l
    where l.is_active and l.product_id is not null
      and l.image_url is not null and l.image_url like 'https://%'
      and (p_ids is null or l.product_id = any(p_ids))
    order by l.product_id, l.in_stock desc, l.last_seen_at desc
  ), upd as (
    update public.products p set image_url = pick.image_url, updated_at = now()
    from pick
    where pick.product_id = p.id and p.image_url is distinct from pick.image_url
      and (p.image_url is null or not exists (
        select 1 from public.listings l2
        where l2.product_id = p.id and l2.is_active and l2.image_url = p.image_url))
    returning 1
  )
  select count(*)::int from upd;
$$;

revoke execute on function public.backfill_product_images(uuid[]) from public, anon, authenticated;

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
  limit least(greatest(coalesce(p_limit, 40), 1), 500)
  offset greatest(coalesce(p_offset, 0), 0);
$$;

