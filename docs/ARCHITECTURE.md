# Architecture — NetData Mobile Monitoring Platform

Companion to `PRODUCT_BACKLOG.md` and `SPRINT_PLAN.md`. This document is the contract that lets the Android side (Sprints 1-3) and the backend/ML side (Sprints 4-6) be built without waiting on each other — it should be updated as decisions are confirmed during Sprint 0, and finalized as part of US-11.3.

## 1. System context

```mermaid
flowchart TD
    A[Android device<br/>collectors + foreground service] -->|writes| B[(Room / SQLite<br/>local DB)]
    B -->|WorkManager periodic sync| C[Retrofit client<br/>HTTPS + JWT]
    C -->|JSON batch POST| D[Flask REST API]
    D -->|writes raw metrics| E[(MongoDB)]
    D -->|invokes| F[ML inference module]
    F -->|reads training data| E
    F -->|writes predictions| E
    D -->|GET predictions| C
    C -->|updates| B
    B -->|reads| G[Dashboard UI<br/>MPAndroidChart + Maps]
```

Two independently-deployable halves: the **Android app** (offline-capable, syncs opportunistically) and the **Flask + MongoDB + ML backend**. The REST contract in §3 is the seam between them — build to the contract, not to each other's current implementation.

## 2. Mobile app architecture (MVVM)

```
app/
├── ui/                  # Activities/Fragments, MPAndroidChart views, Settings screen
├── viewmodel/           # One ViewModel per screen, exposes LiveData/Flow to ui/
├── data/
│   ├── local/           # Room: entities, DAOs, Database class
│   ├── remote/          # Retrofit interfaces, DTOs, auth interceptor
│   └── repository/      # Single source of truth per domain (System, Network, Gps, Predictions)
├── service/             # Foreground service / WorkManager workers for collection + sync
└── collector/           # CpuCollector, RamCollector, BatteryCollector, StorageCollector,
                         # TemperatureCollector, MobileNetworkCollector, WifiCollector, GpsCollector
```

**Rule enforced by US-10.3:** `ui/` never talks to `data/` directly; `collector/` never talks to `data/local/` directly — it goes through a `repository/`. This is what "MVVM compliance" means concretely for this project, and it's what the Sprint 7 audit checks.

## 3. Room database schema (local)

| Table | Key fields | Notes |
|---|---|---|
| `device_info` | `device_id` (PK), `model`, `os_version`, `app_version` | One row per install; created on first launch |
| `system_metrics` | `id` (PK), `device_id`, `timestamp`, `cpu_global_pct`, `cpu_per_core_json`, `cpu_load_avg`, `ram_total`, `ram_used`, `ram_pct`, `battery_level`, `battery_temp`, `battery_health`, `battery_charging`, `battery_voltage`, `battery_current`, `battery_time_remaining`, `storage_total`, `storage_used`, `storage_pct`, `temp_cpu`, `temp_battery`, `temp_system`, `synced` | `synced` boolean flag drives US-5.2's sync worker |
| `network_metrics` | `id` (PK), `device_id`, `timestamp`, `network_type`, `signal_level`, `throughput_up`, `throughput_down`, `latency_ms`, `jitter_ms`, `packet_loss_pct`, `wifi_ssid`, `wifi_bssid`, `wifi_rssi`, `wifi_band`, `wifi_ip`, `synced` | Mobile and Wi-Fi fields coexist nullable — a row reflects whichever transport was active |
| `gps_metrics` | `id` (PK), `device_id`, `timestamp`, `latitude`, `longitude`, `altitude`, `speed`, `heading`, `synced` | |
| `ml_predictions` | `id` (PK), `device_id`, `timestamp`, `prediction_type` (`anomaly`/`battery`/`network_quality`), `payload_json`, `model_version` | Synced *from* server to device (read-only on the app side) |

**Linkage strategy (US-1.4, US-3.4, US-4.3):** every metric row carries `device_id` + `timestamp`. Cross-table joins (e.g. "what was the GPS position for this network sample?") use a nearest-timestamp match within a tolerance window (default: half the configured refresh interval), not a hard foreign key — collectors run on independent timers and won't always tick in lockstep.

## 4. REST API contract (Android ↔ Flask)

Base path: `/api/v1`. All endpoints except `/auth/*` and `/health` require `Authorization: Bearer <JWT>`.

### `POST /auth/register`
Request: `{ "device_id": "string", "model": "string", "os_version": "string" }`
Response `201`: `{ "device_id": "string", "registered_at": "ISO8601" }`

### `POST /auth/token`
Request: `{ "device_id": "string" }`
Response `200`: `{ "access_token": "string", "expires_in": 3600 }`

### `POST /metrics`
Request:
```json
{
  "device_id": "string",
  "system_metrics": [ { "timestamp": "ISO8601", "cpu_global_pct": 0.0, "...": "..." } ],
  "network_metrics": [ { "timestamp": "ISO8601", "network_type": "5G_SA", "...": "..." } ],
  "gps_metrics": [ { "timestamp": "ISO8601", "latitude": 0.0, "longitude": 0.0, "...": "..." } ]
}
```
Response `207` (multi-status): `{ "accepted": 42, "rejected": [ { "index": 3, "reason": "string" } ] }`

### `GET /predictions/{device_id}?since=ISO8601&type=anomaly|battery|network_quality`
Response `200`: `{ "predictions": [ { "timestamp": "ISO8601", "prediction_type": "string", "payload": {}, "model_version": "string" } ] }`

### `POST /predict/anomaly` *(internal, called by the Flask app itself after ingestion, not by the phone directly)*
Request: feature vector derived from latest `system_metrics`. Response: `{ "is_anomaly": bool, "score": float, "contributing_metric": "string" }`

### `POST /predict/battery` / `POST /predict/network-quality` *(internal, same pattern)*

### `GET /health`
Response `200`: `{ "status": "ok" }` — no auth required, used by US-1.5's build verification.

**Versioning:** the `/api/v1` prefix exists from day one so a breaking change later doesn't require an in-place migration of the mobile client mid-stage.

## 5. MongoDB schema (server-side)

Collections mirror the Room tables 1:1 (`device_info`, `system_metrics`, `network_metrics`, `gps_metrics`, `ml_predictions`), each document including `device_id` and `timestamp`.

Indices:
- `system_metrics`, `network_metrics`, `gps_metrics`: compound index on `(device_id, timestamp)` — every query pattern (sync ingestion, ETL for training, dashboard history) filters by device and time range.
- `ml_predictions`: compound index on `(device_id, prediction_type, timestamp)`.

## 6. ML pipeline & serving

Training is **offline/batch** (run manually or on a schedule by the developer during Sprints 5-6, not triggered per-request); inference is **online** via the Flask endpoints in §4.

```mermaid
flowchart LR
    M[(MongoDB raw metrics)] --> ETL[ETL: Pandas cleaning + feature engineering]
    ETL --> TRAIN[Training scripts<br/>scikit-learn / TensorFlow]
    TRAIN --> ART[Serialized model artifacts<br/>joblib / SavedModel]
    ART --> SERVE[Flask inference endpoints]
    SERVE -->|writes| M
```

| Use case | Models (per cahier des charges §6) | Serving endpoint |
|---|---|---|
| Anomaly detection (overheating, CPU saturation, battery drain) | Isolation Forest (primary), One-Class SVM (comparison) | `POST /predict/anomaly` |
| Battery discharge prediction | Linear Regression (baseline) → Random Forest / XGBoost (production candidate) | `POST /predict/battery` |
| Network quality prediction | Random Forest (signal-loss probability, coverage zones), LSTM (throughput forecasting) | `POST /predict/network-quality` |

Model artifacts are versioned by filename/folder (e.g. `models/anomaly_isolation_forest_v1.joblib`) and the version string is stored alongside each prediction in `ml_predictions.model_version` — this is what makes US-9.6's "in-app recommendation" traceable back to which model produced it, which matters for the final report's experimental-results section (US-11.7).

## 7. Security architecture (§7 Sécurité)

| Layer | Mechanism | Story |
|---|---|---|
| Transport | HTTPS / TLS 1.3 | US-7.3 |
| API auth | JWT (device-scoped, expiring, refreshable) | US-7.2 |
| Data at rest (sensitive fields: precise GPS, device identifiers) | AES-256 | US-7.5 |
| Android permissions | Scoped per-feature requests, graceful degradation on denial | US-2.7, US-4.2 |

## 8. Non-functional targets (§7, tracked by US-10.1)

| Metric | Target |
|---|---|
| Dashboard render time | < 500 ms |
| App CPU usage | < 10% |
| App memory usage | < 300 MB |
| Data transmission | Asynchronous (never blocks UI thread) |
| Availability | > 99% |

## 9. Tech stack reference

| Layer | Technology |
|---|---|
| Mobile | Android Studio, Java 17, Android SDK, Gradle, XML layouts, Retrofit, Room, WorkManager, MPAndroidChart |
| Backend | Python 3.12, Flask |
| ML | Pandas, NumPy, Scikit-Learn, TensorFlow |
| Database | SQLite/Room (client), MongoDB (server) |

## 10. Open decisions to confirm during Sprint 0

These are flagged in `PRODUCT_BACKLOG.md` AC text as "decision recorded" — list them here once settled:

- [ ] Throughput measurement method: active probe vs. passive byte-delta sampling (US-3.2).
- [ ] Synced-row retention: delete after successful sync vs. retain with `synced=true` flag (US-5.2).
- [ ] AES key management approach for US-7.5 (e.g. Android Keystore on-device, server-side KMS/env-secret for backend).
- [ ] Timestamp-join tolerance window default value (§3 linkage strategy).
