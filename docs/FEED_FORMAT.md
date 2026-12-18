# Sou9 DZ feed format

A store (or a marketplace, for several vendors) publishes one JSON document. UTF-8, any URL; we fetch it up to every 6 hours.

```json
{
  "sellers": [
    {
      "external_id": "shop-x",
      "name": "Shop X",
      "kind": "retailer",
      "wilaya": "Oran",
      "delivers_nationwide": false,
      "delivery_wilayas": ["Mostaganem", "Tlemcen", 22],
      "website": "https://shop-x.dz",
      "phone": "0550 00 00 00",
      "listings": [
        {
          "external_id": "SKU-123",
          "title": "Samsung Galaxy A55 5G 8/256 Go",
          "price": 69900,
          "old_price": 78900,
          "in_stock": true,
          "condition": "new",
          "category": "smartphones",
          "brand": "Samsung",
          "url": "https://shop-x.dz/p/sku-123",
          "image_url": "https://shop-x.dz/img/sku-123.jpg"
        }
      ]
    }
  ]
}
```

| Field | Required | Notes |
|---|---|---|
| `sellers[].external_id`, `name` | yes | stable id within the feed |
| `kind` | no | `retailer` (default), `marketplace`, `local_shop` |
| `wilaya`, `delivery_wilayas[]` | no | code (`16`), French name (`Alger`) or Arabic name (`الجزائر`) |
| `delivers_nationwide` | no | `true` makes the offers visible in every wilaya |
| `listings[].external_id` | yes | stable id (SKU). A listing missing from the feed for 48 h is deactivated |
| `title` | yes | full product title, with storage/RAM for phones and PCs |
| `price` | yes | dinars, number or text (`"69 900 DA"`, `"6,99 millions"`) |
| `old_price` | no | crossed-out price, ignored unless higher than `price` |
| `in_stock` | no | default `true` |
| `condition` | no | `new` (default), `used`, `refurbished` |
| `category` | no | one of the slugs in `shared/categories.json`; guessed from the title otherwise |
| `brand`, `url`, `image_url`, per-listing `wilaya` | no | |
