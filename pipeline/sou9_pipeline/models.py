from __future__ import annotations

from dataclasses import dataclass, field
from typing import Optional


@dataclass
class RawSeller:
    external_id: str
    name: str
    kind: str = "retailer"  # marketplace | retailer | local_shop
    wilaya_code: Optional[int] = None
    delivers_nationwide: bool = False
    delivery_wilayas: list[int] = field(default_factory=list)
    rating: Optional[float] = None
    website: Optional[str] = None
    phone: Optional[str] = None
    description: Optional[str] = None


@dataclass
class RawListing:
    """A listing as a source gives it, before any cleaning."""

    source_id: str
    external_id: str
    seller: RawSeller
    title: str
    price: object                     # "78 900 DA", 78900, "7,89 millions", ...
    old_price: object = None
    url: Optional[str] = None
    image_url: Optional[str] = None
    in_stock: bool = True
    category_hint: Optional[str] = None
    brand_hint: Optional[str] = None
    location: Optional[str] = None    # free text or wilaya code
    condition_hint: Optional[str] = None


@dataclass
class Listing:
    """A cleaned listing, ready to match and store."""

    source_id: str
    external_id: str
    seller: RawSeller
    title: str
    price: int                        # dinars
    old_price: Optional[int]
    url: Optional[str]
    image_url: Optional[str]
    in_stock: bool
    condition: str                    # new | used | refurbished
    wilaya_code: Optional[int]
    category: Optional[str]
    features: "Features"


@dataclass(frozen=True)
class Features:
    """What the matcher extracts from a title."""

    brand: Optional[str]
    model_tokens: tuple[str, ...]     # sorted, significant words of the model ("a55", "galaxy")
    storage_gb: Optional[int]
    ram_gb: Optional[int]

    @property
    def model(self) -> str:
        return " ".join(self.model_tokens)

    @property
    def match_key(self) -> Optional[str]:
        if not self.model_tokens:
            return None
        parts = [self.brand or "-", self.model, f"{self.storage_gb}gb" if self.storage_gb else "-", f"{self.ram_gb}gb" if self.ram_gb else "-"]
        return "|".join(parts)


@dataclass
class ProductRef:
    id: str
    match_key: str
    name: str
    brand: Optional[str]
    category: Optional[str]
