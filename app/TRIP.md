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

## 1.62
Public beta still limited to 60 actual requests/day/device, 1.2s spacing and server backoff. Cached responses retained 24h with the existing 40-file/32MB bounds. Long trips skip single-stop verification when fuel required exceeds usable capacity; multi-stop routes group up to 8 points per request. Optional explicit HTTPS OSRM endpoint under Informazioni e fonti, separately namespaced cache, no local public beta quota on an authorized dedicated server. No endpoint or infrastructure is provided. Public demo aliases are rejected. Dedicated endpoint still honors spacing and HTTP 429/403 backoff. Route coordinates sent only after user configuration. Commercial release requires a deployed authorized server; no real-device or live dedicated endpoint verification yet.

## 1.63 — BRouter companion (experimental)
Opt-in local Android service via published IBRouterService AIDL contract: https://github.com/abrensch/brouter/blob/master/brouter-routing-app/src/main/aidl/btools/routingapp/IBRouterService.aidl . Separate official BRouter app and downloaded segments required (https://f-droid.org/packages/btools.routingapp/). Uses explicit car-fast profile, GeoJSON track-length/total-time, compressed result if supported, verified two-point legs with separate cache and strict endpoint/connection checks. No silent online fallback. Geocoder and MIMIT still may use internet. No embedded motor, map manager or redistribution of map data yet. Public OSRM limits unchanged. JVM test covers joined leg totals and disconnected rejection; real Binder, long trip, profile and map coverage require device validation. BRouter is MIT; OSM data remains ODbL; see upstream notices. No upstream code bundled.

## 1.64 — embedded BRouter experiment
Pin upstream 1.7.10 commit 4d2639af77ea5ed9c30d3e400764eb6f9e8522da; compile five Java core modules and use D8. Include upstream MIT notice and derived car-fast profile; no road data bundled. Import existing .rd5 files via Android Storage Access Framework to private storage. Separate embedded route cache; strict road endpoint/leg checks retained. No automatic downloads, no guarantee of map compatibility or Android runtime yet. Companion mode remains the previous tested option. Geocoder and MIMIT may still require network. Commercial release requires data-license compliance, authenticated distribution/signing, and real-device validation.

## 1.65 — integrated map downloads
User-initiated Italy tile groups or single 5x5-degree segments, one sequential HTTPS transfer at a time, explicit confirmation, no background fetch or auto retry. Beta source https://brouter.de/brouter/segments4/ as documented upstream; maintainer explicitly limits third-party use to testing without service guarantees (https://github.com/abrensch/brouter/issues/1002). No commercial deployment on community infrastructure. File-size and free-space bounds, temp file then upstream lookup version and internal checksum verification before atomic replacement, map-cache generation changed on writes/deletions. Existing imports remain available. Full file refresh, no differential updates or background transfers. Device and network tests pending.

## 1.66
Progressive disclosure across the app. Integrated engine is the default for new preferences only; explicit previous selections remain unchanged. No maps opens map manager; no automatic geographic tile detection yet. Trip budget/reserve/engine under options, warnings and source attribution retained. No route algorithm changes.

## 1.67
Reuse station projections; evaluate up to five distinct multi-stop variants on the embedded engine (two online/companion), including narrow corridor and legacy choices. Every shown plan still passes road-leg and fuel-reserve validation. Selection favors recent prices, feasible budget where available, and profile-dependent generalized cost; normalize pump cost by final fuel above reserve, so detour fuel is not charged twice. The fastest policy chooses the shortest verified additional time. No global optimum guarantee. Embedded BRouter fast/eco profiles from pinned upstream, toll avoidance uses explicit avoid_toll=true in fast profile; profile-separated cache. Toll tags may be incomplete, external navigation can differ; no toll price data, no live traffic. Economy and toll avoidance require embedded engine. No new map infrastructure or commercial readiness claim.

## 1.67.1
Progress is weighted work-unit completion, not a time estimate. Update after geocoding, outbound/return, price refresh, station filtering and shortlist, each considered single-stop or multi-stop combination (including rejected/duplicate combinations), each completed offline road leg, and final selection. Online requests report leg completion only after a response. Cancel/error reset the UI, generation checks reject stale callbacks. JVM tests cover interpolation and clamping; device UX not yet validated.

## 1.68
Savings estimate compares same-input verified plans against the fastest verified detour, requires a distinct eligible alternative, recent prices, known fuel, and respects a feasible chosen budget. If the selected plan is already fastest, no additional saving is claimed. Normalize to the larger final fuel amount using the mean recent corridor price; no double counting detours or monetized time. Display costs, reference stops, residual fuel and delta km/min; not a claim against typical drivers or realized expenses. No refueling is not free travel. Toll amounts and traffic excluded. Algorithm selection unchanged.

## 1.69
Explicit dir./direzione cardinal labels are checked against local full-resolution route heading, both corridor and verified via route. Ambiguous or incompatible labels are excluded; unlabeled stations remain dependent on road routing and user verification. This is not a lane-level access guarantee. Bounded per-calculation decoded route cache (24 entries, 80k points); disk writes serialized, invalid coordinates and inconsistent leg totals rejected. Nearby corridor projections reused up to 4096 per corridor. CSV cancellation and download size bound. Reserve calculation unified for known vehicle fuel; invalid vehicle inputs rejected. Device validation and measured performance pending.

## 1.70.4.5
Endpoint recovery is opt-in and embedded-only. Eight candidate coordinates at 150/300 m, actual routed endpoint within 80 m of candidate and 400 m of original; verify both directions when requested. A successful alternative is offered for explicit consent; the input and navigation use the accepted coordinate. No automatic shift of station positions or routing profile. No guarantee of legal access/parking or recovery. Reverse base leg errors map to the original origin/destination. Tests cover candidate geometry and error mapping; real maps/device tests pending.

## 1.70.5
Mixed fuel mode is default for two-fuel profiles. Requires both tank capacities, consumptions and levels. Fixed consumption priority per candidate with switching at reserve, searches up to six variants and twelve stops; exact road distances replayed with separate fuel balances. Reduced purchase targets are replayed, and zero-purchase stops removed and revalidated once. No global optimum, no physical vehicle control, no predeparture station routing yet. Initial levels below either reserve block automatic planning. Monofuel at reserve shows refuel-first message; existing single-fuel engine otherwise unchanged. Device tests pending.

## 1.70.6
Initial tank below reserve is valid data, but its usable range is zero until replenished. The other tank may be used. Refueling must reach reserve; unused initially deficient tanks may remain below reserve at arrival with explicit warning. No further consumption below reserve, no silent lowering of reserve. Both unusable tanks still require predeparture refueling. Consumption change events are recorded during exact distance replay and shown as approximate distances, not vehicle control. Synthetic tests include empty methane, empty petrol and both empty.

## 1.70.7
Presentation-only changes to mixed and multi-stop plans, no-stop summary and ACI panel. Fuel distances shown from existing replay events; no changes to route scoring, reserve or purchase logic. Navigation actions grouped by leg. Footer shared across primary tabs. Single-stop alternative details preserved. Visual/device validation pending.

## 1.70.8
A locality-only query matching the Android geocoder locality permits an automatic, bounded offline recovery on destination island failures (12 candidate points; road endpoint within 1.5 km of original and 80 m of candidate). Explicit address and coordinate queries retain manual recovery within 400 m. The user must confirm the new point; legal access and parking are not guaranteed. Missing/damaged maps and resource errors are propagated; no online routing fallback. Real-map verification pending.

## 1.70.9
Presentation refinement: alternative destination display metadata kept separate from actual coordinates, explicit external map preview, continuous itinerary rail across expandable rows, shared compact footer without internal line, shortened visible vehicle names. No route or fuel scoring changes. Device validation pending.

## 1.70.10
Single-stop and zero-stop successful results share the same UI components as multi-stop and dual-fuel plans. Single-stop distance uses beforeKm + afterKm, displayed time uses base time plus existing nonnegative extraMin; ACI remains base distance. Unknown range and stale price remain explicit; alternative plans remain expandable with navigation. No changes to selection, scoring, or reserve logic. Device validation pending.
