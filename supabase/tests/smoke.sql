-- Smoke test for the schema: run after the migration and seed on an empty database.
-- Fails (raises) on the first broken expectation.
\set ON_ERROR_STOP on

insert into sources (id, name, kind, enabled, terms_verified) values ('t', 'Test', 'manual', true, true);
insert into sellers (id, source_id, external_id, name, kind, wilaya_code, delivers_nationwide, delivery_wilayas) values
  ('00000000-0000-0000-0000-00000000000a', 't', 'a', 'Alger Shop', 'retailer', 16, true, '{}'),
  ('00000000-0000-0000-0000-00000000000b', 't', 'b', 'Oran Shop', 'local_shop', 31, false, '{13}'),
  ('00000000-0000-0000-0000-00000000000c', 't', 'c', 'Sétif Shop', 'local_shop', 19, false, '{}');
insert into products (id, match_key, name, brand, category_slug) values
  ('00000000-0000-0000-0000-0000000000a1', 'samsung|a55 galaxy|256gb|8gb', 'Samsung Galaxy A55 8/256', 'samsung', 'smartphones'),
  ('00000000-0000-0000-0000-0000000000b1', 'condor|12000 btu climatiseur inverter|-|-', 'Climatiseur Condor 12000 BTU', 'condor', 'home-appliances');
insert into listings (source_id, external_id, seller_id, product_id, title, price, condition, in_stock) values
  ('t', '1', '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a1', 'A55', 72000, 'new', true),
  ('t', '2', '00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-0000000000a1', 'A55', 69000, 'new', true),
  ('t', '3', '00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-0000000000a1', 'A55', 65000, 'new', true),
  ('t', '4', '00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-0000000000a1', 'A55 occasion', 50000, 'used', true),
  ('t', '5', '00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-0000000000b1', 'Clim', 60000, 'new', true);

select refresh_product_prices(null);
insert into product_daily_prices (product_id, day, min_price, max_price, offer_count)
  select product_id, day - 5, 80000, 90000, 3 from product_daily_prices
  where product_id = '00000000-0000-0000-0000-0000000000a1';
insert into product_daily_prices (product_id, day, min_price, max_price, offer_count)
  select product_id, day - 6, 80000, 90000, 3 from product_daily_prices
  where product_id = '00000000-0000-0000-0000-0000000000a1' and day = (now() at time zone 'Africa/Algiers')::date;
select refresh_product_prices(null);

do $$
declare r record; n int;
begin
  -- Whole country: best new price wins over the cheaper used one.
  select * into r from search_products(p_query => 'galaxy A55');
  assert r.best_price = 65000, format('best price %s', r.best_price);
  assert r.offer_count = 4, format('offer count %s', r.offer_count);

  -- Tlemcen (13): the Sétif shop does not deliver there, the Oran shop does.
  select * into r from search_products(p_query => 'a55', p_wilaya => 13);
  assert r.best_price = 69000, format('wilaya best price %s', r.best_price);

  -- Typo tolerance and accents.
  select count(*) into n from search_products(p_query => 'climatiseur condr');
  assert n = 1, 'trigram search';

  -- Deals: reference price is the 30-day median (80000), so the A55 is -18%; the clim is not a deal.
  select count(*) into n from search_products(p_min_discount => 10);
  assert n = 1, format('deals %s', n);
  select * into r from search_products(p_min_discount => 10);
  assert r.discount_pct = 18, format('discount %s', r.discount_pct);

  -- Stale listings get deactivated and disappear from results.
  update listings set last_seen_at = now() - interval '3 days' where external_id = '5';
  assert deactivate_stale_listings('t', 48) = 1, 'stale';
  select count(*) into n from search_products(p_category => 'home-appliances');
  assert n = 0, 'stale listing still searchable';

  raise notice 'smoke test passed';
end $$;

-- Product photos come from listings.
update listings set image_url = 'https://cdn.example/a55.jpg' where external_id = '2';
do $$
begin
  assert backfill_product_images(null) = 1, 'one product gets a photo';
  assert (select image_url from products where id = '00000000-0000-0000-0000-0000000000a1') = 'https://cdn.example/a55.jpg', 'photo set';
  assert backfill_product_images(null) = 0, 'idempotent';
  assert (select count(*) from search_products(p_limit => 1000)) >= 1, 'large limits accepted';
  raise notice 'image smoke test passed';
end $$;
