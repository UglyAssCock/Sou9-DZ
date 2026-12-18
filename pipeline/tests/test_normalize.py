import pytest

from sou9_pipeline.normalize import detect_condition, extract_features, parse_price
from sou9_pipeline.reference import guess_category, wilaya_code


@pytest.mark.parametrize("raw,expected", [
    ("78 900 DA", 78900),
    ("78\u202f900 DA", 78900),
    ("168 000,00 DZD", 168000),
    ("1.234.500 DA", 1234500),
    ("44500", 44500),
    (44500, 44500),
    ("149 900 دج", 149900),
    ("7,2 millions", 72000),       # millions of centimes
    ("16.5 millions", 165000),
    ("4 million", 40000),
    ("prix: 3 500 da", 3500),
    ("", None), (None, None), ("sur demande", None), (0, None),
])
def test_parse_price(raw, expected):
    assert parse_price(raw) == expected


def test_features_storage_ram_and_brand():
    f = extract_features("Samsung Galaxy A55 5G 8/256Go Noir - Garantie 1 an")
    assert (f.brand, f.storage_gb, f.ram_gb) == ("samsung", 256, 8)
    assert "a55" in f.model_tokens and "galaxy" in f.model_tokens
    assert "noir" not in f.model_tokens and "5g" not in f.model_tokens


def test_same_product_different_spellings_share_a_key():
    a = extract_features("Samsung Galaxy A55 5G 8/256Go Noir")
    b = extract_features("GALAXY A55 5G (8GB+256GB) Awesome Navy NEUF", brand_hint="Samsung")
    c = extract_features("Samsung Galaxy A55 8/256 Go")
    assert a.match_key == b.match_key == c.match_key


def test_terabytes_and_reverse_order():
    assert extract_features("Sony PlayStation 5 Slim 1To").storage_gb == 1024
    f = extract_features("Redmi Note 13 Pro 256go/8go")
    assert (f.storage_gb, f.ram_gb) == (256, 8)


def test_variants_stay_distinct():
    assert extract_features("Redmi Note 13 Pro 8/256").match_key != extract_features("Redmi Note 13 8/256").match_key


def test_condition():
    assert detect_condition("iPhone 15 128Go occasion très bon état") == "used"
    assert detect_condition("MacBook Air reconditionné") == "refurbished"
    assert detect_condition("Galaxy A55 neuf cacheté") == "new"


@pytest.mark.parametrize("raw,code", [
    ("16 - Alger", 16), ("Oran", 31), ("قسنطينة", 25), ("Bordj Bou Arreridj", 34), ("sidi bel abbes", 22),
    ("Bab Ezzouar, Alger", 16), (31, 31), ("Paris", None), ("99", None),
])
def test_wilaya(raw, code):
    assert wilaya_code(raw) == code


def test_category_guess():
    assert guess_category("Climatiseur Condor 12000 BTU") == "home-appliances"
    assert guess_category("Sony PlayStation 5 Slim") == "computers-gaming"
    assert guess_category("anything", hint="beauty") == "beauty"
