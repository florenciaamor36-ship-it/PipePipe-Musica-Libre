#!/usr/bin/env python3
"""Live, no-key smoke tests for the Internet Archive source used by this plugin."""
from __future__ import annotations
import json
import urllib.parse
import urllib.request

LICENSES = [
    "http://creativecommons.org/licenses/by/4.0/",
    "https://creativecommons.org/licenses/by/4.0/",
    "http://creativecommons.org/licenses/by-sa/4.0/",
    "https://creativecommons.org/licenses/by-sa/4.0/",
    "http://creativecommons.org/licenses/by/3.0/",
    "https://creativecommons.org/licenses/by/3.0/",
    "http://creativecommons.org/licenses/by-sa/3.0/",
    "https://creativecommons.org/licenses/by-sa/3.0/",
    "http://creativecommons.org/publicdomain/zero/1.0/",
    "https://creativecommons.org/publicdomain/zero/1.0/",
]
MUSIC_SUBJECTS = (
    "(subject:electronic OR subject:ambient OR subject:techno OR subject:house "
    "OR subject:music OR subject:rock OR subject:jazz OR subject:hip-hop "
    "OR subject:classical OR subject:experimental OR subject:drum-and-bass OR subject:metal)"
)


def get_json(url: str) -> dict:
    request = urllib.request.Request(url, headers={"User-Agent": "PipePipe-Musica-Libre-SmokeTest/0.1"})
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def search_url(query: str = "", page: int = 1) -> str:
    license_clause = " OR ".join(f'licenseurl:"{license_url}"' for license_url in LICENSES)
    archive_query = f"collection:netlabels AND mediatype:audio AND {MUSIC_SUBJECTS} AND ({license_clause})"
    if query:
        safe_query = query.replace("\\", " ").replace('"', " ").replace("\n", " ").strip()
        archive_query += f' AND (title:"{safe_query}" OR creator:"{safe_query}")'
    params = [
        ("q", archive_query), ("fl[]", "identifier"), ("fl[]", "title"),
        ("fl[]", "creator"), ("fl[]", "licenseurl"), ("rows", "6"),
        ("page", str(page)), ("output", "json"), ("sort[]", "downloads desc"),
    ]
    return "https://archive.org/advancedsearch.php?" + urllib.parse.urlencode(params)


def main() -> None:
    data = get_json(search_url())["response"]
    records = data.get("docs", [])
    print(f"Search OK; catalog reports {data.get('numFound', 0)} openly licensed Netlabels records.")
    if not records:
        raise SystemExit("The public catalog returned no first-page records.")

    candidate = None
    for record in records:
        identifier = record.get("identifier")
        if not identifier:
            continue
        metadata = get_json("https://archive.org/metadata/" + urllib.parse.quote(identifier, safe=""))
        item_meta = metadata.get("metadata", {})
        declared = item_meta.get("licenseurl", "").strip().lower()
        if declared not in {value.lower() for value in LICENSES}:
            continue
        if "netlabels" not in item_meta.get("collection", []):
            continue
        for file in metadata.get("files", []):
            if (file.get("name", "").lower().endswith(".mp3")
                    and "mp3" in file.get("format", "").lower()):
                candidate = (identifier, item_meta, file, record)
                break
        if candidate:
            break
    if not candidate:
        raise SystemExit("No compatible MP3 record was found on the first result page.")

    identifier, item_meta, file, record = candidate
    search_term = record.get("creator") or record.get("title", "").split(" - ")[0]
    filtered = get_json(search_url(search_term))["response"]
    if not any(r.get("identifier") == identifier for r in filtered.get("docs", [])):
        raise SystemExit(f"Search by title/artist did not return the expected item: {search_term}")
    print(f"Filtered search OK for: {search_term}")

    audio_url = (
        "https://archive.org/download/" + urllib.parse.quote(identifier, safe="")
        + "/" + urllib.parse.quote(file["name"], safe="")
    )
    request = urllib.request.Request(audio_url, headers={
        "User-Agent": "PipePipe-Musica-Libre-SmokeTest/0.1",
        "Range": "bytes=0-1023",
    })
    with urllib.request.urlopen(request, timeout=30) as response:
        sample = response.read(1024)
        content_type = response.headers.get("Content-Type", "unknown")
        if not sample or response.status not in (200, 206):
            raise SystemExit("Audio endpoint returned an invalid or empty response.")
        print(f"Audio OK; HTTP {response.status}, {content_type}; sample={len(sample)} bytes.")

    print("Sample track:", file.get("title", file["name"]), "—",
          file.get("artist", item_meta.get("creator", "Unknown artist")))
    print("Archive item:", "https://archive.org/details/" + identifier)
    print("Declared license:", item_meta.get("licenseurl", ""))


if __name__ == "__main__":
    main()
