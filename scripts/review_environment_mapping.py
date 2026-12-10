"""Manual offline review from public evidence. No HTTP, database access, or active mapping writes."""
import json
import math
from pathlib import Path
import struct

ROOT = Path(__file__).resolve().parent.parent
RADIUS_KM = 6371.00877
GUIDE_URL = "https://www.data.go.kr/data/15084084/openapi.do"
GUIDE_SHA256 = "9dfd7dc2d422318154d3484fb00142afa3c5271fc14d079adf997043a14b86ba"


def single(value):
    return struct.unpack("f", struct.pack("f", value))[0]


def grid(latitude, longitude):
    """Forward branch (code=0) of the official 261019 guide C sample, including float casts."""
    if not math.isfinite(latitude) or not math.isfinite(longitude):
        raise ValueError("Finite coordinates required")
    if not (31.651814 <= latitude <= 43.393490 and 123.310165 <= longitude <= 132.774963):
        raise ValueError("Outside documented KMA coordinate extent")
    radians = math.asin(1.0) * 2.0 / 180.0
    re = single(single(RADIUS_KM) / single(5.0))
    slat1, slat2 = 30.0 * radians, 60.0 * radians
    sn = math.log(math.cos(slat1) / math.cos(slat2)) / math.log(
        math.tan(math.pi / 4 + slat2 / 2) / math.tan(math.pi / 4 + slat1 / 2))
    sf = math.tan(math.pi / 4 + slat1 / 2) ** sn * math.cos(slat1) / sn
    ro = re * sf / math.tan(math.pi / 4 + 38.0 * radians / 2) ** sn
    ra = re * sf / math.tan(math.pi / 4 + single(latitude) * radians / 2) ** sn
    theta = single(longitude) * radians - 126.0 * radians
    if theta > math.pi:
        theta -= 2 * math.pi
    if theta < -math.pi:
        theta += 2 * math.pi
    theta *= sn
    # Official C uses zero-based xo=42/yo=135 and int(value+1.5) for one-based grid indices.
    x = single(single(ra * math.sin(theta)) + single(42.0))
    y = single(single(ro - ra * math.cos(theta)) + single(135.0))
    nx, ny = int(x + 1.5), int(y + 1.5)
    if not (1 <= nx <= 149 and 1 <= ny <= 253):
        raise ValueError("Grid outside KMA extent")
    return {"nx": nx, "ny": ny}


def distance_km(lat1, lon1, lat2, lon2):
    """Approximate spherical great-circle distance; not road distance or representativeness."""
    a, b = math.radians(lat1), math.radians(lat2)
    dlat, dlon = b - a, math.radians(lon2 - lon1)
    h = math.sin(dlat / 2) ** 2 + math.cos(a) * math.cos(b) * math.sin(dlon / 2) ** 2
    return 2 * RADIUS_KM * math.asin(math.sqrt(min(1.0, max(0.0, h))))


def main():
    administrative = json.loads((ROOT / "docs/grid_evidence_review.json").read_text(encoding="utf-8"))
    references = []
    for row in administrative["rows"]:
        result = grid(float(row["administrativeLatitude"]), float(row["administrativeLongitude"]))
        expected = {"nx": row["nx"], "ny": row["ny"]}
        references.append({"sheetRow": row["sheetRow"], "name": row["administrativeDong"],
                           "expected": expected, "calculated": result, "matches": expected == result})
    guide_example = grid(37.488201, 126.929810)
    if (not all(row["matches"] for row in references)
            or grid(38.0, 126.0) != {"nx": 43, "ny": 136}
            or guide_example != {"nx": 59, "ny": 125}):
        raise SystemExit("Reference mismatch; no proposal emitted")
    places = json.loads((ROOT / "docs/forest_candidates_review.json").read_text(encoding="utf-8"))
    station_evidence = json.loads((ROOT / "docs/station_evidence_review.json").read_text(encoding="utf-8"))
    proposals = []
    for place in places["candidates"]:
        if place.get("databaseId") not in {"1", "2"}:
            continue
        city = "수원" if place["databaseId"] == "1" else "안산"
        stations = next(c["stations"] for c in station_evidence["cities"] if c["city"] == city)
        distances = []
        for station in stations:
            if station["latitude"] is None or station["longitude"] is None:
                continue
            km = distance_km(place["latitude"], place["longitude"], station["latitude"], station["longitude"])
            distances.append({"name": station["name"], "network": station["network"],
                              "distanceKmApprox": round(km, 3), "distanceKmUnrounded": km})
        distances.sort(key=lambda s: s["distanceKmUnrounded"])
        urban = next((s for s in distances if s["network"] == "도시대기"), None)
        proposals.append({"forestId": place["databaseId"], "name": place["name"],
                          "latitude": place["latitude"], "longitude": place["longitude"],
                          "weatherGridCandidate": grid(place["latitude"], place["longitude"]),
                          "nearestUrbanStationCandidate": urban, "cityStationsByDistance": distances,
                          "representativeness": "UNCONFIRMED", "approvedForRuntime": False})
    result = {"status": "REVIEW_ONLY_NOT_RUNTIME_MAPPING", "databaseAccess": False,
              "networkAccess": False, "activeMappingWritten": False,
              "projectionGuideSource": GUIDE_URL, "projectionGuideZipSha256": GUIDE_SHA256,
              "referencePoints": references, "referenceMatched": sum(r["matches"] for r in references),
              "guideExample": {"latitude": 37.488201, "longitude": 126.929810, "grid": guide_example},
              "distanceMethod": "HAVERSINE_SPHERE_APPROXIMATION", "radiusKm": RADIUS_KM,
              "stationSource": station_evidence["source"], "stationCheckedAt": station_evidence["checkedAt"],
              "proposals": proposals}
    output = ROOT / ".runtime/environment-mapping-review.json"
    output.parent.mkdir(exist_ok=True)
    output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(json.dumps({"referenceMatched": result["referenceMatched"], "proposals": [
        {"forestId": p["forestId"], "grid": p["weatherGridCandidate"],
         "station": p["nearestUrbanStationCandidate"]} for p in proposals]}, ensure_ascii=True))


if __name__ == "__main__":
    main()
