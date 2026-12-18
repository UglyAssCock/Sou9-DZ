from sou9_pipeline.matching import Matcher, flag_outliers, is_accessory
from sou9_pipeline.models import ProductRef, RawListing, RawSeller
from sou9_pipeline.normalize import clean, extract_features

S = RawSeller("s", "Shop")


def listing(title, price=50000, **kw):
    return clean(RawListing("src", title, S, title, price, **kw))


def test_exact_and_fuzzy_matching():
    key = extract_features("Samsung Galaxy A55 8/256").match_key
    m = Matcher([ProductRef("p1", key, "Galaxy A55", "samsung", "smartphones")])
    assert m.match(listing("Samsung Galaxy A55 5G 8GB 256GB Bleu")).product.id == "p1"


def test_never_matches_across_numbers_or_variants():
    a55 = extract_features("Samsung Galaxy A55 8/256").match_key
    rn13 = extract_features("Redmi Note 13 8/256").match_key
    m = Matcher([ProductRef("a55", a55, "", "samsung", None), ProductRef("rn13", rn13, "", "xiaomi", None)])
    assert m.match(listing("Samsung Galaxy A54 8/256")).product is None
    assert m.match(listing("Xiaomi Redmi Note 13 Pro 8/256")).product is None
    assert m.match(listing("Samsung Galaxy A55 8/128")).product is None   # other storage = other product


def test_accessories_are_not_products():
    assert is_accessory("Coque silicone pour iPhone 15")
    assert is_accessory("Chargeur rapide pour Samsung Galaxy A55")
    assert not is_accessory("Apple iPhone 15 128Go")
    m = Matcher([])
    r = m.match(listing("Coque silicone pour iPhone 15", 1200))
    assert r.product is None and not r.is_new


def test_outliers():
    assert flag_outliers([69900, 72000, 71500, 9900]) == [False, False, False, True]
    assert flag_outliers([100, 10]) == [False, False]   # too few offers to judge


def test_product_name_is_tidy():
    from sou9_pipeline.matching import product_name
    assert product_name(listing("Apple iPhone 15 128Go Bleu (cacheté)")) == "Apple iPhone 15 128Go"
    assert product_name(listing("Samsung Galaxy A55 5G 8/256Go Noir - Garantie 1 an")) == "Samsung Galaxy A55 5G 8/256Go"
