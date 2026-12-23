# Physical Fire 7 (API 22) Expansion TLS & Live Schema Verification

- **Captured:** `2026-12-23` on physical Amazon Fire 7 (`KFFOWI` / `ford`), stock Fire OS `5.3.6.4` (Android `5.1.1`, API 22).
- **Method:** Pure-Java `HttpsURLConnection` probe compiled with `d8 --min-api 22` and executed directly under stock Fire OS ART (`app_process`) using the default platform `SSLContext` and `/system/etc/security/cacerts/` (zero TLS bypasses, zero modification to installed signed `v1.0.0` APK or Fire OS).
- **Request Budget Used:** `3` LL2 GETs (`previous`, `detail`, `launcher_configurations`), `1` CelesTrak GET, `1` SNAPI v4 GET, `1` NASA APOD GET, `1` `apod.nasa.gov` HEAD. Raw captures stored locally in gitignored `evidence/tls-probe/`.
- **Source Flag Boundary:** `FeatureFlags.VERIFIED` remains empty until Codex completes adapter verification and Neil approves activation per release bundle.

---

## 1. TLS & HTTP Results Summary (Stock Fire OS 5.3.6.4 / API 22)

| Candidate Source | Endpoint Probed | HTTP | Latency | TLS Cipher & Chain Root | API 22 TLS Verdict |
|---|---|---|---|---|---|
| `LL2_PREVIOUS` (`B15A`) | `https://ll.thespacedevs.com/2.3.0/launches/previous/?limit=2&ordering=-net&mode=normal` | **200** | `434 ms` | `TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256` · `WE1` → `GTS Root R4` → `GlobalSign Root CA` | **PASS** |
| `LL2_DETAIL` (`B14D`, `B16A–D`) | `https://ll.thespacedevs.com/2.3.0/launches/{uuid}/?mode=detailed` | **200** | `480 ms` | `TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256` · `WE1` → `GTS Root R4` → `GlobalSign Root CA` | **PASS** |
| `LL2_CONFIGS` (`B18A`, `B18B`) | `https://ll.thespacedevs.com/2.3.0/launcher_configurations/?limit=2` | **200** | `476 ms` | `TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256` · `WE1` → `GTS Root R4` → `GlobalSign Root CA` | **PASS** *(see `mode=detailed` note below)* |
| `CELESTRAK_ISS_GP` (`B19A`, `B19B`) | `https://celestrak.org/NORAD/elements/gp.php?CATNR=25544&FORMAT=JSON` | **200** | `1,716 ms` | `TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384` · `Sectigo R36` → `Sectigo Root R46` → `USERTrust RSA` | **PASS** |
| `SNAPI_V4_NEWS` (`B20A`) | `https://api.spaceflightnewsapi.net/v4/articles/?limit=2` | **200** | `757 ms` | `TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256` · `WE1` → `GTS Root R4` → `GlobalSign Root CA` (`Cache-Control: max-age=600`) | **PASS** |
| `NASA_APOD` (`B20B`) | `https://api.nasa.gov/planetary/apod?api_key=DEMO_KEY` | **503** *(transient upstream timeout)* | `3,547 ms` | `TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256` · `YR1 (Let's Encrypt)` → `Root YR` → `ISRG Root X1` | **TLS PASS / SCHEMA PENDING RETRY** (`X-RateLimit-Limit: 10`) |
| `APOD_IMAGE_HOST` (`B20B`) | `https://apod.nasa.gov/apod/astropix.html` (HEAD) | **301** → `https://science.nasa.gov/apod/` | `766 ms` | `TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256` · `YE1 (Let's Encrypt)` → `ISRG Root X2` → `ISRG Root X1` | **TLS PASS / IMAGE PATH PENDING** |

---

## 2. Verified Live Schema Observations for Codex (`EXP_05_07_INTEGRATION.md`)

1. **LL2 v2.3.0 `launches/previous/?mode=normal`:**
   - Envelope: `{count, next, previous, results[]}` (`count=7711`).
   - Matches existing `Ll2Adapter` launch fields (`id`, `name`, `status.{id,name,abbrev,description}`, `net`, `net_precision`, `window_start`, `window_end`, `last_updated`, `launch_service_provider`, `rocket`, `mission`, `pad`).
2. **LL2 v2.3.0 `launches/{uuid}/?mode=detailed`:**
   - Confirmed root fields: `id`, `last_updated`, `updates[]`, `vid_urls[]`, `timeline[]`, `rocket`, `mission`.
   - `updates[]`: `{id, comment, info_url, created_on, created_by, profile_image}` — exact match for `Updates.java`.
   - `vid_urls[]`: `{priority, source, publisher, title, url, type: {id: 1, name: "Official Webcast"}, live, start_time, end_time}` — confirms explicit `type.id == 1 && "Official Webcast".equals(type.name)` check.
   - `rocket`: `{id, configuration, launcher_stage[], payloads[], spacecraft_stage[]}` — confirms dedicated `rocket.payloads[]` array exists alongside `spacecraft_stage[]` and `launcher_stage[]`.
   - `rocket.configuration` (when `response_mode: "detailed"`): includes numeric `length` (metres, e.g. `18.0`), `diameter` (`1.2`), `leo_capacity` (kg, e.g. `300.0`), `gto_capacity`, `geo_capacity`, `sso_capacity` (`225.0`), `to_thrust` (`162.0`), `launch_mass` (tonnes, `13.0`), `active` (`true`), `is_placeholder` (`false`), `reusable` (`false`), `maiden_flight`, `total_launch_count`, `successful_launches`, `failed_launches`.
   - `timeline[]`: `{type: {id, abbrev, description}, relative_time}` (ISO-8601 duration strings such as `"-PT2M"`, `"-PT2S"`).
3. **LL2 v2.3.0 `launcher_configurations/` (CRITICAL CONTRACT FINDING):**
   - Default `launcher_configurations/?limit=2` returns `response_mode: "normal"` with **ONLY** `{id, url, name, full_name, variant, active, is_placeholder, reusable, families, manufacturer, program, info_url, wiki_url, image, response_mode}` — **`length`, `diameter`, `leo_capacity`, `launch_mass` are OMITTED unless `?mode=detailed` (or per-ID detail `/launcher_configurations/{id}/`) is requested!**
4. **CelesTrak ISS GP JSON (`gp.php?CATNR=25544&FORMAT=JSON`):**
   - Returns 1-element JSON array (`418 B`) with keys: `OBJECT_NAME`, `OBJECT_ID`, `EPOCH` (ISO-8601 **without** trailing `Z`, e.g. `"2026-12-23T12:15:03.526272"`), `MEAN_MOTION`, `ECCENTRICITY`, `INCLINATION`, `RA_OF_ASC_NODE`, `ARG_OF_PERICENTER`, `MEAN_ANOMALY`, `EPHEMERIS_TYPE`, `CLASSIFICATION_TYPE`, `NORAD_CAT_ID` (integer `25544`), `ELEMENT_SET_NO`, `REV_AT_EPOCH`, `BSTAR`, `MEAN_MOTION_DOT`, `MEAN_MOTION_DDOT`.
   - Confirms `REF_FRAME`, `TIME_SYSTEM`, `CENTER_NAME`, `MEAN_ELEMENT_THEORY` are omitted in CelesTrak GP JSON (matching `IssOrbit.Elements` default handling).
5. **SNAPI v4 (`v4/articles/?limit=2`):**
   - Envelope `{count, next, previous, results[]}`; each item has `{id, title, url, news_site, published_at, updated_at, summary, image_url, authors, launches, events}` — exact match for `Discovery.parse(Feed.NEWS, ...)`.
6. **NASA APOD (`api.nasa.gov` + `apod.nasa.gov`):**
   - Both hosts pass stock Fire OS 5.3.6.4 TLS via `ISRG Root X1`.
   - `DEMO_KEY` returned `X-RateLimit-Limit: 10` (`Remaining: 9`) and transient `HTTP 503` (`upstream connect error or disconnect/reset before headers`).
   - `apod.nasa.gov/apod/astropix.html` returned `HTTP 301` → `https://science.nasa.gov/apod/`. Image path (`/apod/image/...`) and live APOD JSON payload require one retry when NASA's upstream recovers before activating `Source.APOD` / `Source.APOD_IMAGE`.

---

## 3. Round-2 Positive Provider Captures (`2026-12-23`, Stock Fire OS 5.3.6.4 / API 22)

- **Request Budget Used (Round 2):** `3` LL2 GETs (`launches/previous/?limit=5&ordering=-net&mode=detailed`, `launcher_configurations/?mode=detailed&limit=3`, `events/?program=1&limit=3&ordering=-date`) + `1` NASA APOD GET (`setInstanceFollowRedirects(false)`, zero TLS bypasses). Local captures saved in gitignored `evidence/tls-probe/p2_*.json`.

| Endpoint Probed | HTTP | Latency | Bytes | TLS Verdict |
|---|---|---|---|---|
| `launches/previous/?limit=5&ordering=-net&mode=detailed` | **200** | `2,527 ms` | `190,973 B` | **PASS** (`WE1 → GTS Root R4`) |
| `launcher_configurations/?mode=detailed&limit=3` | **200** | `491 ms` | `41,785 B` | **PASS** (`WE1 → GTS Root R4`) |
| `events/?program=1&limit=3&ordering=-date` | **200** | `313 ms` | `15,099 B` | **PASS** (`WE1 → GTS Root R4`) |
| `https://api.nasa.gov/planetary/apod?api_key=DEMO_KEY` | **503** | `19,830 ms` | `95 B` | **TLS PASS / UPSTREAM 503** (`X-RateLimit-Remaining: 8`) |

### Verified Positive Schema Details for Codex
1. **Non-empty `rocket.launcher_stage[]` (Falcon 9 & Super Heavy — `p2_ll2_prev_detailed.json`):**
   - Confirmed on `9b9db235-8ffb-4569-b09b-0e852ad231a0` (`Falcon 9 Block 5 | Amazon Leo (LF-04)`) and `82873f6f-dc68-46bd-a3cb-456a3871ed27` (`Starship | Starlink Group 31-3 (Starship Flight 16)`):
     - Stage fields: `id` (int, e.g. `1058`), `type` (`"Core"`), `reused` (boolean), `launcher_flight_number` (int, e.g. `30`), `previous_flight` (object or `null`), `previous_flight_date`, `turn_around_time`, `launcher` (object), `landing` (object).
     - `stage.launcher`: `{id: 123, serial_number: "B1080", status: {id: 3, name: "active"}, flights: 30, successful_landings: 30, attempted_landings: 30, flight_proven: true, is_placeholder: false, response_mode: "normal", first_launch_date, last_launch_date, url}`. **Note:** `launcher.status` is an object `{id, name}`, not a bare string.
     - `stage.landing`: `{id: 1994, attempt: true, success: true, description: "...", downrange_distance: 600.0, type: {id: 1, name: "Autonomous Spaceport Drone Ship", abbrev: "ASDS"}, landing_location: {id: 17, name: "A Shortfall of Gravitas", abbrev: "ASOG", active: true, location: <obj|null>}}`. Also confirmed `RTLS` (`type: {id: 2, name: "Return to Launch Site", abbrev: "RTLS"}`, `landing_location.abbrev: "OLM-B"`).
   - **Payloads note:** Across all 5 detailed previous launches (Electron, Starship, Kuaizhou 1A, Long March 8A, Falcon 9), `rocket.payloads` was present and empty (`[]`). Mission-level metadata (`mission.name`, `mission.type`, `mission.description`, `mission.orbit.{id,name,abbrev}`) is populated, while `rocket.payloads` carries no populated entries in these 5 samples (keep `payloads` conservatively uninferred unless non-empty records are captured).
2. **Detailed Catalogue List (`launcher_configurations/?mode=detailed&limit=3` — `p2_ll2_configs_detailed.json`):**
   - Confirmed `?mode=detailed` works directly on the list route (`count: 532`, `response_mode: "detailed"`).
   - Verified numeric fields (nullable floats/ints): `length` (m, e.g. `41.5`, `40.4`, `55.4`), `diameter` (m, `2.9`, `8.86`), `leo_capacity` (kg, `3700.0`, `null`, `24500.0`), `gto_capacity`, `geo_capacity`, `sso_capacity`, `launch_mass` (t, `171.0`, `773.0`), `to_thrust` (kN, `1920.0`, `9600.0`), `total_launch_count`, `successful_launches`, `failed_launches`, `active` (boolean), `is_placeholder` (boolean), `reusable` (boolean), `maiden_flight`.
3. **Starship Non-Launch Events (`events/?program=1&limit=3&ordering=-date` — `p2_ll2_starship_events.json`):**
   - Confirmed route works (`count: 126`, `response_mode: "normal"`).
   - Verified item fields: `id` (int, e.g. `1584`, `1581`, `1570`), `name`, `date` (ISO-8601 UTC), `date_precision: {id, name, abbrev}` (`0=SEC`, `1=MIN`, `2=HR`), `type: {id, name}` (e.g. `9=Spacecraft Landing`, `27=Rollout`), `url` (`https://ll.thespacedevs.com/2.3.0/events/{id}/`), `last_updated` (ISO-8601 UTC), `location`, `description`, `updates[]`, `vid_urls[]`, `webcast_live`. **Note:** In `mode=normal`, `events/` omits `program[]` even when filtered by `?program=1`; event IDs can be namespaced as `LL2:event:{id}` only if program attribution is verified (e.g. via `?mode=detailed` or per-query policy).
4. **NASA APOD Retry (`p2_nasa_apod_retry.json`):**
   - Second independent probe confirmed ongoing upstream NASA API outage (`HTTP 503`, `upstream connect error or disconnect/reset before headers`, `X-RateLimit-Remaining: 8`). Keep `Source.APOD` and `Source.APOD_IMAGE` disabled so optional NASA outages degrade gracefully and never block release.
