#!/usr/bin/env python3
"""Offline integrity checks for the bundled YouTube channel catalogue."""
import json
import re
from pathlib import Path
from urllib.parse import urlparse

catalogue_path = Path("app/src/main/assets/youtube_channels_catalogue.json")
data = json.loads(catalogue_path.read_text(encoding="utf-8"))
assert data.get("format") == "LeafYoutubeRecovery", "Invalid catalogue format"
channels = data.get("channels")
assert isinstance(channels, list), "channels must be a JSON array"
assert len(channels) >= 60, f"Expected at least 60 starter channels, got {len(channels)}"

seen = set()
for index, channel in enumerate(channels):
    assert isinstance(channel, dict), f"Channel #{index + 1} must be an object"
    name = str(channel.get("name", "")).strip()
    url = str(channel.get("url", "")).strip()
    category = str(channel.get("category", "")).strip()
    assert name and category, f"Channel #{index + 1} is missing name/category"
    parsed = urlparse(url)
    assert parsed.scheme == "https" and parsed.hostname in {"youtube.com", "www.youtube.com"}, f"Invalid YouTube URL: {url}"
    path = parsed.path.strip("/")
    assert path.startswith("@") or re.fullmatch(r"channel/UC[A-Za-z0-9_-]{22}", path) or path.startswith(("c/", "user/")), f"Invalid channel path: {url}"
    key = path.split("/", 1)[0].lower()
    assert key not in seen, f"Duplicate channel identity: {key}"
    seen.add(key)

assert len(data.get("categories", [])) > 0, "Catalogue categories are missing"
print(f"Catalogue OK: {len(channels)} chaînes, {len(seen)} identifiants uniques, {len(data['categories'])} catégories.")
