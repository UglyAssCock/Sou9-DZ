"""A polite HTTP client: identifies itself, honours robots.txt, rate-limits per host."""
from __future__ import annotations

import time
import urllib.robotparser
from urllib.parse import urlsplit

import httpx

USER_AGENT = "Sou9DZ-PriceBot/0.1 (+https://github.com/UglyAssCock/Sou9-DZ)"


class Disallowed(Exception):
    pass


class PoliteClient:
    def __init__(self, min_delay_s: float = 3.0, timeout_s: float = 20.0):
        self.min_delay_s = min_delay_s
        self._client = httpx.Client(headers={"User-Agent": USER_AGENT}, timeout=timeout_s, follow_redirects=True)
        self._robots: dict[str, urllib.robotparser.RobotFileParser] = {}
        self._last: dict[str, float] = {}

    def _allowed(self, url: str) -> bool:
        parts = urlsplit(url)
        base = f"{parts.scheme}://{parts.netloc}"
        rp = self._robots.get(base)
        if rp is None:
            rp = urllib.robotparser.RobotFileParser()
            try:
                r = self._client.get(base + "/robots.txt")
                rp.parse(r.text.splitlines() if r.status_code == 200 else [])
            except httpx.HTTPError:
                rp.parse([])
            self._robots[base] = rp
            delay = rp.crawl_delay(USER_AGENT)
            if delay:
                self.min_delay_s = max(self.min_delay_s, float(delay))
        return rp.can_fetch(USER_AGENT, url)

    def get(self, url: str, **kw) -> httpx.Response:
        if not self._allowed(url):
            raise Disallowed(f"robots.txt disallows {url}")
        host = urlsplit(url).netloc
        wait = self._last.get(host, 0) + self.min_delay_s - time.monotonic()
        if wait > 0:
            time.sleep(wait)
        for attempt in range(3):
            try:
                r = self._client.get(url, **kw)
                self._last[host] = time.monotonic()
                if r.status_code in (429, 503):
                    time.sleep(10 * (attempt + 1))
                    continue
                r.raise_for_status()
                return r
            except httpx.TransportError:
                if attempt == 2:
                    raise
                time.sleep(2 ** attempt)
        r.raise_for_status()
        return r

    def close(self) -> None:
        self._client.close()
