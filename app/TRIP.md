# Viaggio 1.46 — beta
OSRM/FOSSGIS routing.openstreetmap.de, usage policy https://routing.openstreetmap.de/about.html ; attribution © OpenStreetMap contributors, link to correct map. Public community service for light noncommercial testing only, no background requests. First-use consent, one request per 1.2 seconds minimum, max 10 manually initiated plans/day/device, one station per category (max 6 route requests per plan), 30-second cooldown, 5-minute backoff on HTTP 429/403, in-memory 10-minute route cache. Android Geocoder handles addresses; user can input coordinates. No registration or keys. No guaranteed service availability, no offline routing or traffic. Before wider distribution replace public routing with dedicated hosting or embedded BRouter. No real API request verified from development environment. Existing MIMIT data and estimated range calculation unchanged.

## 1.48
Maximum 6 candidates per plan; 7-day price recency policy, reference fastest verified recent stop, conventional time value 0.15 EUR/min. Older prices not eligible for recommendation. Existing request spacing and daily cap unchanged.

## 1.49
Local beta quota counts actual network requests (60/day), not plans; cached routes do not count. Private Android cache directory stores route responses up to 6h, 40 files/32MB; no background requests. Automatic mode targets reserve, one stop maximum. Existing rate spacing and server backoff maintained.

## 1.52
Fallback up to three corridor stops, two bounded candidate plans; verify each leg with OSRM and simulate fuel before/after stops. Budget is total; insufficient amount is explicitly flagged. Not global optimum. Existing 1200 km ceiling and service quota remain.

## 1.54
Removed app-level 1200 km distance cap. Up to 12 stops; OSRM requests overlap at endpoints and contain at most five points. Maps directions split into sections with at most three intermediate waypoints. Italian coverage, service limits, and bounded heuristic search remain.

## 1.55
Reserve 15/20/25/30% explicit across planning. ACI estimate uses base distance, per-vehicle manually confirmed annual rate or narrowly matched 2026 conventional Panda reference (GU 297, 23 Dec 2025, code 23520); official expense service requires authentication and changes weekly. No automatic ACI retrieval.
