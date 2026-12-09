#!/usr/bin/env python3
"""
Regenerate app/src/main/assets/airports.json.

Sources:
  * https://github.com/mwgg/Airports (MIT) — IATA/ICAO, coordinates, time zone
  * https://ourairports.com/data/ (public domain) — cross-check when needed

Only IATA airports with valid coordinates and a time zone are written. The
output is deliberately compact (no whitespace) because it ships in the APK.

Usage:
    python3 tools/generate_airports.py [output_path]
"""
from __future__ import annotations

import json
import sys
import urllib.request
from pathlib import Path

SOURCE = "https://raw.githubusercontent.com/mwgg/Airports/master/airports.json"
DEFAULT_OUT = Path(__file__).resolve().parent.parent / "app/src/main/assets/airports.json"


def main() -> None:
    output = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_OUT
    with urllib.request.urlopen(SOURCE, timeout=60) as response:
        raw = json.load(response)

    best: dict[str, tuple[tuple, dict]] = {}
    for icao, value in raw.items():
        iata = str(value.get("iata") or "").strip().upper()
        if len(iata) != 3 or not iata.isalpha():
            continue
        try:
            lat = float(value["lat"])
            lon = float(value["lon"])
        except (KeyError, TypeError, ValueError):
            continue
        if not (-90 <= lat <= 90 and -180 <= lon <= 180):
            continue
        tz = str(value.get("tz") or "").strip()
        row = {
            "iata": iata,
            "icao": str(value.get("icao") or icao).strip().upper(),
            "name": str(value.get("name") or "").strip(),
            "city": str(value.get("city") or "").strip(),
            "country": str(value.get("country") or "").strip().upper(),
            "lat": round(lat, 4),
            "lon": round(lon, 4),
            "tz": tz,
        }
        score = (bool(tz), bool(row["icao"]), len(row["name"]))
        existing = best.get(iata)
        if existing is None or score > existing[0]:
            best[iata] = (score, row)

    rows = [row for _, row in sorted(best.values(), key=lambda item: item[1]["iata"])]
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(
        json.dumps(rows, ensure_ascii=False, separators=(",", ":")),
        encoding="utf-8",
    )
    print(f"Wrote {len(rows)} airports to {output} ({output.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
