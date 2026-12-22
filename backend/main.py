"""
Optional lightweight FastAPI backend proxy for Global Education News.
Aggregates verified RSS/Atom feeds server-side, deduplicates items, and exposes
REST endpoints (/news, /news/{id}, /search, /sources) for the Android app.
"""
import hashlib
import json
import os
import time
from pathlib import Path
from typing import List, Optional

import feedparser
from dotenv import load_dotenv
from fastapi import FastAPI, HTTPException, Query

load_dotenv()

app = FastAPI(title="Global Education News API", version="1.0.0")

SOURCES_FILE = Path(__file__).resolve().parent.parent / "app/src/main/assets/education_sources.json"
CACHE: List[dict] = []
LAST_FETCH = 0.0
CACHE_TTL_SECONDS = 900


def load_sources() -> List[dict]:
    if SOURCES_FILE.exists():
        return json.loads(SOURCES_FILE.read_text(encoding="utf-8"))
    return []


def refresh_cache_if_needed() -> None:
    global CACHE, LAST_FETCH
    now = time.time()
    if CACHE and (now - LAST_FETCH) < CACHE_TTL_SECONDS:
        return

    seen_urls = set()
    articles = []
    for src in load_sources():
        if not src.get("isActive", True):
            continue
        parsed = feedparser.parse(src["feedUrl"])
        for entry in parsed.entries[:15]:
            link = entry.get("link", "")
            if not link.startswith("https://") or link in seen_urls:
                continue
            seen_urls.add(link)
            article_id = hashlib.sha256(link.encode("utf-8")).hexdigest()[:24]
            pub_ts = int(now * 1000)
            if entry.get("published_parsed"):
                pub_ts = int(time.mktime(entry.published_parsed) * 1000)
            summary = (entry.get("summary") or "")[:220]
            articles.append({
                "id": article_id,
                "title": entry.get("title", "").strip(),
                "summary": summary,
                "content": summary,
                "sourceName": src["name"],
                "sourceUrl": src["feedUrl"],
                "sourceType": src["type"],
                "sourceTier": src["trustTier"],
                "publicationDate": pub_ts,
                "retrievalDate": int(now * 1000),
                "url": link,
                "imageUrl": None,
                "language": src["language"],
                "country": src["country"],
                "region": src["region"],
                "institutionName": src["name"],
                "categoryTags": [],
                "location": src["region"],
                "verificationStatus": "VERIFIED" if src["trustTier"] == 1 else "UNVERIFIED",
                "duplicateGroupId": article_id,
            })

    articles.sort(key=lambda a: a["publicationDate"], reverse=True)
    CACHE = articles
    LAST_FETCH = now


@app.get("/sources")
def list_sources():
    return {"sources": load_sources()}


@app.get("/news")
def get_news(
    country: Optional[str] = None,
    region: Optional[str] = None,
    category: Optional[str] = None,
    language: Optional[str] = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=50),
):
    refresh_cache_if_needed()
    items = CACHE
    if country:
        items = [a for a in items if a["country"].lower() == country.lower()]
    if region:
        items = [a for a in items if a["region"].lower() == region.lower()]
    if language:
        items = [a for a in items if a["language"].lower() == language.lower()]
    if category:
        items = [a for a in items if category.lower() in [c.lower() for c in a["categoryTags"]]]

    start = (page - 1) * page_size
    return {"items": items[start:start + page_size], "total": len(items), "page": page}


@app.get("/news/{article_id}")
def get_article(article_id: str):
    refresh_cache_if_needed()
    for a in CACHE:
        if a["id"] == article_id:
            return a
    raise HTTPException(status_code=404, detail="Article not found")


@app.get("/search")
def search_news(q: str = Query(..., min_length=2), page: int = Query(1, ge=1)):
    refresh_cache_if_needed()
    ql = q.lower()
    matches = [a for a in CACHE if ql in a["title"].lower() or ql in a["summary"].lower()]
    start = (page - 1) * 20
    return {"items": matches[start:start + 20], "total": len(matches), "page": page}
