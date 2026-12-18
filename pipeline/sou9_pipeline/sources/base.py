from __future__ import annotations

from abc import ABC, abstractmethod
from dataclasses import dataclass, field
from typing import Iterator, Optional

from ..models import RawListing


@dataclass
class SourceConfig:
    id: str
    name: str
    kind: str                       # api | partner_feed | html | manual | fixture
    enabled: bool = False
    terms_verified: bool = False
    base_url: Optional[str] = None
    terms_notes: Optional[str] = None
    stale_after_hours: int = 48
    options: dict = field(default_factory=dict)

    @property
    def collectable(self) -> bool:
        """Only collect what we have the right to collect."""
        return self.enabled and (self.terms_verified or self.kind == "fixture")


class Source(ABC):
    def __init__(self, config: SourceConfig):
        self.config = config

    @abstractmethod
    def fetch(self) -> Iterator[RawListing]:
        ...


class NotConfigured(Exception):
    pass


def build_source(cfg: SourceConfig) -> Source:
    from .feed import FeedSource
    from .html import HtmlSource

    if cfg.kind in ("partner_feed", "fixture", "api"):
        return FeedSource(cfg)
    if cfg.kind == "html":
        return HtmlSource(cfg)
    raise NotConfigured(f"{cfg.id}: no adapter for kind '{cfg.kind}'")
