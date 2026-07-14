# Product Backlog — NetData Mobile Monitoring Platform

Source spec: `spec/NETDATA_INNOVATION_cahier_des_charges_developpement_plateforme_gestion_mobile_2026.pdf`

## How to read this backlog

- **Epic** — a functional area from the cahier des charges (section reference noted).
- **Story ID** — `US-<epic>.<n>`, stable across sprint re-planning.
- **Priority** — MoSCoW: **Must** (blocks validation criteria in §11), **Should**, **Could**, **Won't** (this stage).
- **Points** — Fibonacci (1/2/3/5/8/13), sized for a solo intern.
- **Sprint** — see `SPRINT_PLAN.md` for the mapping rationale; can shift during refinement.

Total backlog: 11 epics, 56 stories, ~285 points over 8 delivery sprints + Sprint 0.

---

## Epic map

| Epic | Name | Spec ref | Priority | Sprint(s) |
|---|---|---|---|---|
| E1 | Foundation & Architecture | §3, §4 | Must | 0 |
| E2 | System Performance Monitoring | §5.1 | Must | 1 |
| E3 | Network Monitoring | §5.2 | Must | 2 |
| E4 | Geolocation | §5.3 | Must | 3 |
| E5 | Local Storage & Sync | §5.5 | Must | 1, 4 |
| E6 | Real-Time Dashboard | §5.4 | Must | 1, 2, 3, 5, 6 (incremental) |
| E7 | Backend API & Security | §5.5, §7 (Sécurité) | Must | 4 |
| E8 | ML — Anomaly Detection | §6 | Must | 5 |
| E9 | ML — Battery & Network Prediction | §6 | Must | 6 |
| E10 | Non-Functional Hardening & Testing | §7, §8 | Must | 7 |
| E11 | Field Validation, Docs & Delivery | §8, §9, §10, §11 | Must | 8 |

---

## E1 — Foundation & Architecture

### US-1.1 — Android project scaffolding
**As a** developer, **I want** an Android Studio project with the agreed package structure and MVVM skeleton, **so that** every later feature has a consistent place to live.
- AC: Project builds with Gradle, targets `minSdk 29` (Android 10) / `compileSdk` latest stable for Android 15.
- AC: Java 17 toolchain configured; MVVM packages (`ui`, `viewmodel`, `data.local`, `data.remote`, `data.repository`, `service`) exist with placeholder classes.
- AC: Dependencies declared: Retrofit, Room, WorkManager, MPAndroidChart.
- Priority: Must · Points: 5

### US-1.2 — Flask backend skeleton & MongoDB connection
**As a** developer, **I want** a runnable Flask app connected to a local MongoDB instance, **so that** API endpoints have a backend to attach to.
- AC: `flask run` starts a health-check endpoint `GET /api/v1/health` returning 200.
- AC: MongoDB connection configured via environment variable, not hardcoded.
- AC: Project structured for later modules (`routes/`, `models/`, `ml/`, `config.py`).
- Priority: Must · Points: 3

### US-1.3 — REST API contract definition
**As a** tech lead, **I want** the Android↔Flask API contract documented before either side hardcodes assumptions, **so that** the mobile and backend work can proceed independently.
- AC: Documented in `ARCHITECTURE.md`: endpoints, request/response JSON schemas, auth header, status codes.
- AC: Covers metric upload, prediction retrieval, and device registration.
- Priority: Must · Points: 3

### US-1.4 — Room database schema definition
**As a** developer, **I want** the 5 Room tables (`device_info`, `system_metrics`, `network_metrics`, `gps_metrics`, `ml_predictions`) defined as entities, **so that** collectors have a persistence target from day one.
- AC: Entity classes + DAOs created; foreign-key/timestamp linkage strategy decided (session id or timestamp join).
- AC: Migration strategy noted (even if v1 has no prior version to migrate from).
- Priority: Must · Points: 5

### US-1.5 — Local build verification script
**As a** developer, **I want** a one-command check that both the Android project and the Flask app build/run cleanly, **so that** regressions are caught early without full CI.
- AC: Script (or documented commands) builds APK debug variant and runs Flask smoke test.
- Priority: Could · Points: 2

---

## E2 — System Performance Monitoring (§5.1)

### US-2.1 — CPU usage collector
**As a** user, **I want** to see global and per-core CPU usage with a rolling load average, **so that** I can spot CPU saturation.
- AC: Global CPU % sampled at the configured refresh interval.
- AC: Per-core CPU % exposed where the OS allows reading `/proc/stat`-equivalent data; graceful fallback (global only) on restricted devices/API levels.
- AC: Rolling average (e.g. last 1/5 min) computed and stored.
- AC: Each sample written to `system_metrics`.
- Priority: Must · Points: 8

### US-2.2 — RAM usage collector
**As a** user, **I want** total/available/used RAM and usage %, **so that** I understand memory pressure.
- AC: Values sourced from `ActivityManager.MemoryInfo`.
- AC: Updates at the configured refresh interval and persists to `system_metrics`.
- Priority: Must · Points: 3

### US-2.3 — Battery telemetry collector
**As a** user, **I want** battery level, temperature, health, charge state, voltage, current draw, and estimated time remaining, **so that** I can monitor battery condition.
- AC: All 7 fields read via `BatteryManager`/`ACTION_BATTERY_CHANGED` intent.
- AC: "Time remaining" is computed (discharge rate based) when no OS API provides it directly; documented as an estimate.
- AC: Persists to `system_metrics`.
- Priority: Must · Points: 5

### US-2.4 — Storage usage collector
**As a** user, **I want** total/used/free internal storage and occupancy %, **so that** I can monitor disk pressure.
- AC: Uses `StatFs` on internal storage path.
- AC: Persists to `system_metrics`.
- Priority: Must · Points: 2

### US-2.5 — Temperature collector
**As a** user, **I want** CPU (if exposed), battery, and system thermal-zone temperatures, **so that** I can detect overheating.
- AC: Battery temperature via `BatteryManager`.
- AC: Thermal zones read via `HardwarePropertiesManager` or `/sys/class/thermal/*` where permitted; unavailable sources marked `null`/`unsupported` rather than silently omitted.
- AC: Persists to `system_metrics`.
- Priority: Must · Points: 5

### US-2.6 — Background collection service
**As a** user, **I want** metrics collected continuously even when the app is backgrounded, **so that** monitoring doesn't stop when I switch apps.
- AC: Implemented as a foreground service (with notification) or periodic `WorkManager` job, per Android background-execution limits for the targeted API levels.
- AC: Collection interval matches the dashboard refresh setting (US-6.5).
- AC: Service survives doze/app-standby within OS constraints; documented limitations for API 29+.
- Priority: Must · Points: 8

### US-2.7 — Runtime permission handling for system metrics
**As a** user, **I want** to be asked for only the permissions each metric actually needs, **so that** I trust the app and it still works if I deny optional ones.
- AC: Permission requests are scoped per feature (no blanket "accept everything" prompt).
- AC: Denied permissions degrade the related metric gracefully (UI shows "unavailable"), app does not crash.
- Priority: Must · Points: 3

---

## E3 — Network Monitoring (§5.2)

### US-3.1 — Mobile network type detection
**As a** user, **I want** to see the current connection type (2G/3G/4G/5G NSA/5G SA), **so that** I know what radio technology I'm using.
- AC: Uses `TelephonyManager`/`TelephonyDisplayInfo` (API-level-appropriate) to distinguish 5G NSA vs SA where the chipset/OS exposes it.
- AC: Falls back to best-available granularity on devices/APIs that don't expose 5G NSA/SA distinction.
- Priority: Must · Points: 5

### US-3.2 — Mobile network performance metrics
**As a** user, **I want** uplink/downlink throughput, latency, jitter, packet loss, and signal level for the mobile connection, **so that** I can assess cellular quality.
- AC: Signal level from `SignalStrength`.
- AC: Throughput measured via active probe (e.g. timed transfer to backend) or passive traffic-byte-delta sampling — decision recorded in `ARCHITECTURE.md`.
- AC: Latency/jitter/packet loss measured via periodic ping-equivalent probe.
- AC: Persists to `network_metrics`.
- Priority: Must · Points: 8

### US-3.3 — Wi-Fi metrics collector
**As a** user, **I want** SSID, BSSID, RSSI, frequency band, estimated and real throughput, and IP address for my Wi-Fi connection, **so that** I can assess Wi-Fi quality.
- AC: Sourced via `WifiManager`/`WifiInfo`, respecting Android 10+ location-permission gating for SSID/BSSID access.
- AC: "Real" throughput measured via active probe; "estimated" from link speed reported by the OS.
- AC: Persists to `network_metrics`.
- Priority: Must · Points: 5

### US-3.4 — Network metrics persistence & timestamp linkage
**As a** developer, **I want** every network sample timestamped and linkable to concurrent system/GPS samples, **so that** later analysis can correlate them.
- AC: Common timestamp/session-id strategy from US-1.4 applied consistently.
- Priority: Must · Points: 2

---

## E4 — Geolocation (§5.3)

### US-4.1 — GNSS/GPS location collector
**As a** user, **I want** latitude, longitude, altitude, speed, heading, and timestamp recorded, **so that** my metrics are geo-tagged.
- AC: Uses `FusedLocationProviderClient` (or `LocationManager` fallback) with accuracy appropriate to a moving device.
- AC: Persists to `gps_metrics`.
- Priority: Must · Points: 5

### US-4.2 — Location permission flow
**As a** user, **I want** a clear, Android-version-correct prompt for foreground/background location, **so that** I understand why it's needed and can grant it properly.
- AC: Handles the Android 10+ background-location separate-permission flow.
- AC: App functions (without geo-tagging) if the user declines background location.
- Priority: Must · Points: 3

### US-4.3 — Metric-to-location association
**As a** developer, **I want** system/network samples joined to the nearest GPS sample, **so that** the dashboard and ML pipeline can analyze performance by location.
- AC: Join strategy (timestamp window or session id) documented and implemented consistently with US-1.4/US-3.4.
- Priority: Must · Points: 3

---

## E5 — Local Storage & Sync (§5.5)

### US-5.1 — Room persistence layer for all metric types
**As a** developer, **I want** all collectors writing through repository classes to Room, **so that** data access is consistent and testable.
- AC: One repository per table; collectors never write to DAOs directly.
- Priority: Must · Points: 5

### US-5.2 — Periodic sync to Flask backend
**As a** developer, **I want** locally stored metrics uploaded to the backend on a schedule, **so that** the server-side ML pipeline has data to work with.
- AC: `WorkManager` periodic job batches unsynced rows and POSTs them as JSON via Retrofit.
- AC: Successful upload marks rows as synced (or deletes per retention policy — decision recorded).
- Priority: Must · Points: 8

### US-5.3 — Offline resilience & retry
**As a** user, **I want** data to keep collecting and queue locally when there's no connectivity, **so that** I don't lose monitoring history.
- AC: Sync failures retried with backoff; no data loss across airplane-mode toggling.
- Priority: Must · Points: 5

---

## E6 — Real-Time Dashboard (§5.4)

> Delivered incrementally: chart types are added as the data sources behind them become available (see `SPRINT_PLAN.md`).

### US-6.1 — Time-series line charts
**As a** user, **I want** line charts of CPU/RAM/battery/temperature/network metrics over time, **so that** I can see trends.
- AC: Built with MPAndroidChart `LineChart`; X-axis is time, updates without flicker on each refresh tick.
- Priority: Must · Points: 5

### US-6.2 — Histograms
**As a** user, **I want** histogram views of metric distributions (e.g. CPU load buckets), **so that** I can see how often the device runs hot vs idle.
- AC: At least CPU and network-latency histograms implemented.
- Priority: Should · Points: 3

### US-6.3 — Gauges for instantaneous values
**As a** user, **I want** gauge widgets for battery %, RAM %, storage %, **so that** I get an at-a-glance status.
- AC: Gauge updates at the configured refresh interval; color thresholds (e.g. green/amber/red) reflect severity.
- Priority: Must · Points: 5

### US-6.4 — GPS map view
**As a** user, **I want** a map showing where my metrics were collected, **so that** I can spot location-specific performance issues.
- AC: Map renders the device's path with markers/heat coloring tied to a chosen metric (e.g. signal strength).
- Priority: Must · Points: 8

### US-6.5 — Configurable refresh rate
**As a** user, **I want** to choose a 1s/5s/10s or custom refresh interval, **so that** I can trade off detail vs battery/CPU overhead.
- AC: Setting persists across app restarts and is read by the collection service (US-2.6).
- Priority: Must · Points: 3

### US-6.6 — Anomaly/prediction overlay
**As a** user, **I want** ML-flagged anomalies and predictions highlighted on the dashboard, **so that** I notice issues without reading raw numbers.
- AC: Depends on E8/E9 prediction endpoints; markers/badges render when `ml_predictions` has a recent entry for the active device.
- Priority: Should · Points: 5

---

## E7 — Backend API & Security

### US-7.1 — Metric ingestion endpoint
**As a** mobile client, **I want** `POST /api/v1/metrics` to accept a batch of system/network/gps records, **so that** I can sync efficiently in one call.
- AC: Validates payload schema (per US-1.3 contract); returns per-record accept/reject status.
- AC: Writes accepted records to MongoDB.
- Priority: Must · Points: 5

### US-7.2 — Device registration & JWT authentication
**As a** mobile client, **I want** to register my device and receive a JWT, **so that** subsequent API calls are authenticated.
- AC: `POST /api/v1/auth/register` and `/api/v1/auth/token` implemented; tokens expire and are refreshable.
- AC: All other endpoints reject requests without a valid JWT.
- Priority: Must · Points: 5

### US-7.3 — HTTPS/TLS 1.3 setup
**As an** operator, **I want** the API only reachable over TLS 1.3, **so that** data in transit is protected per §7 (Sécurité).
- AC: Dev/staging served behind TLS (self-signed acceptable for stage; documented for production cert swap).
- Priority: Must · Points: 3

### US-7.4 — MongoDB schema & indices
**As a** developer, **I want** MongoDB collections mirroring the Room tables with appropriate indices, **so that** queries (by device, by time range) are efficient.
- AC: Collections: `device_info`, `system_metrics`, `network_metrics`, `gps_metrics`, `ml_predictions`; indexed on `device_id` + `timestamp`.
- Priority: Must · Points: 3

### US-7.5 — AES encryption of sensitive fields
**As an** operator, **I want** sensitive fields (e.g. precise location, device identifiers) encrypted at rest, **so that** a database compromise doesn't expose raw user data.
- AC: AES-256 applied to the documented sensitive fields; key management approach recorded in `ARCHITECTURE.md`.
- Priority: Must · Points: 5

### US-7.6 — Prediction retrieval endpoint
**As a** mobile client, **I want** `GET /api/v1/predictions/{device_id}` to fetch the latest ML results, **so that** the dashboard overlay (US-6.6) has data.
- AC: Returns latest anomaly/battery/network predictions for the device, paginated/limited by time window.
- Priority: Must · Points: 3

---

## E8 — ML: Anomaly Detection (§6)

### US-8.1 — ETL pipeline from MongoDB to training data
**As a** data scientist, **I want** a script that pulls raw metrics into a Pandas DataFrame with cleaning/feature engineering, **so that** model training has a repeatable input.
- AC: Script handles missing values, timestamp alignment across the three metric tables.
- Priority: Must · Points: 5

### US-8.2 — Isolation Forest anomaly model
**As a** data scientist, **I want** an Isolation Forest model trained to flag overheating, CPU saturation, and excessive battery drain, **so that** the platform can detect anomalies automatically.
- AC: Model trained on historical data; serialized (e.g. `joblib`) for serving.
- AC: Evaluated against a labeled or heuristically-labeled holdout set.
- Priority: Must · Points: 8

### US-8.3 — One-Class SVM comparison model
**As a** data scientist, **I want** a One-Class SVM trained on the same features, **so that** I can compare it against Isolation Forest and justify the production choice.
- AC: Comparison report (precision/recall/F1, training time) recorded.
- Priority: Should · Points: 5

### US-8.4 — Anomaly inference endpoint
**As a** backend, **I want** `POST /api/v1/predict/anomaly` to score incoming metrics against the chosen model, **so that** anomalies surface near real-time.
- AC: Returns anomaly flag + score + contributing metric.
- AC: Writes result to `ml_predictions`.
- Priority: Must · Points: 5

---

## E9 — ML: Battery & Network Quality Prediction (§6)

### US-9.1 — Battery discharge prediction (baseline)
**As a** data scientist, **I want** a Linear Regression baseline predicting time-to-discharge, **so that** I have a benchmark before trying more complex models.
- AC: Trained, evaluated (MAE/RMSE), serialized.
- Priority: Must · Points: 5

### US-9.2 — Battery discharge prediction (Random Forest / XGBoost)
**As a** data scientist, **I want** Random Forest and XGBoost models compared against the linear baseline, **so that** I select the best-performing one for production.
- AC: Comparison report with MAE/RMSE per model; winning model documented and serialized.
- Priority: Must · Points: 8

### US-9.3 — Network quality prediction (Random Forest)
**As a** data scientist, **I want** a Random Forest model predicting signal-loss probability and low-coverage zones, **so that** users get early warning of degraded connectivity.
- AC: Trained on geo-tagged network samples; evaluated; serialized.
- Priority: Must · Points: 8

### US-9.4 — Network throughput forecasting (LSTM)
**As a** data scientist, **I want** an LSTM model forecasting near-future throughput, **so that** the system can warn before a degradation actually happens.
- AC: Sequence windowing implemented; trained in TensorFlow; evaluated against the RF baseline.
- Priority: Should · Points: 8

### US-9.5 — Prediction endpoints for battery & network
**As a** backend, **I want** `POST /api/v1/predict/battery` and `POST /api/v1/predict/network-quality`, **so that** the mobile app can request and display these predictions.
- AC: Both endpoints return structured predictions and write to `ml_predictions`.
- Priority: Must · Points: 5

### US-9.6 — In-app recommendations UI
**As a** user, **I want** plain-language recommendations ("battery will last ~2h", "weak signal ahead"), **so that** I get value from the ML layer without reading raw numbers.
- AC: Recommendations rendered on the dashboard, refreshed alongside US-6.6.
- Priority: Should · Points: 5

---

## E10 — Non-Functional Hardening & Testing (§7, §8)

### US-10.1 — Performance budget compliance
**As a** tech lead, **I want** the app measured against the §7 thresholds (render <500ms, app CPU <10%, memory <300MB), **so that** non-functional requirements are demonstrably met, not assumed.
- AC: Profiled with Android Studio Profiler; results recorded; any breach fixed or explicitly documented as a known limitation.
- Priority: Must · Points: 8

### US-10.2 — Asynchronous I/O audit
**As a** developer, **I want** confirmation that no network or DB call blocks the main thread, **so that** the app stays responsive.
- AC: Code audit + `StrictMode` checks pass clean.
- Priority: Must · Points: 3

### US-10.3 — MVVM architecture compliance pass
**As a** tech lead, **I want** a review pass ensuring all features follow the MVVM layering set in Sprint 0, **so that** the codebase stays maintainable per §7 (Maintenabilité).
- AC: Any direct View↔Model coupling found is refactored.
- Priority: Must · Points: 5

### US-10.4 — Reliability: reconnect & crash recovery
**As a** user, **I want** the app to resume cleanly after a network interruption or crash, **so that** monitoring continuity is preserved (§7 Fiabilité ≥99% availability).
- AC: Simulated network-drop and process-kill tests show automatic resumption without data loss.
- Priority: Must · Points: 5

### US-10.5 — Unit test suite
**As a** developer, **I want** unit tests for collectors, services, and the API client, **so that** regressions are caught before integration.
- AC: Coverage target agreed (e.g. ≥70% on collector/service/network-client packages); tests run via Gradle.
- Priority: Must · Points: 8

### US-10.6 — Integration test suite
**As a** developer, **I want** integration tests covering Android↔Flask, Flask↔MongoDB, and Flask↔ML, **so that** the full pipeline is verified end-to-end.
- AC: At least one happy-path and one failure-path test per integration boundary.
- Priority: Must · Points: 8

---

## E11 — Field Validation, Docs & Delivery (§8, §9, §10, §11)

### US-11.1 — Field test execution (4G/5G/Wi-Fi)
**As a** tech lead, **I want** the app run and validated on real 4G, 5G, and Wi-Fi networks, **so that** real-world behavior is confirmed, not just emulator behavior.
- AC: Test log with environment, observed metrics, and any discrepancies vs. expected behavior.
- Priority: Must · Points: 5

### US-11.2 — Performance & load test report
**As a** tech lead, **I want** documented CPU/memory/battery/response-time measurements under sustained use, **so that** §11 validation criteria can be signed off.
- AC: Report compares measured values against §7 thresholds.
- Priority: Must · Points: 3

### US-11.3 — Architecture document
- AC: Finalized version of `ARCHITECTURE.md`, including diagrams, schemas, API contracts as actually implemented (not just planned).
- Priority: Must · Points: 3

### US-11.4 — User manual
- AC: Step-by-step guide for installing and using the app, written for a non-technical reader.
- Priority: Must · Points: 3

### US-11.5 — Technical manual
- AC: Setup/build instructions for the Android project and the Flask/ML backend, written for a developer picking up the project.
- Priority: Must · Points: 3

### US-11.6 — Deployment guide
- AC: Steps to deploy the Flask API, MongoDB, and ML model serving to a target environment.
- Priority: Must · Points: 3

### US-11.7 — Final report
- AC: Covers architecture, Android APIs used, data-collection methodology, ML model descriptions, experimental results, statistical analysis, optimization recommendations — matching §10 exactly.
- Priority: Must · Points: 8

### US-11.8 — Deliverable packaging
- AC: APK, Android Studio project, Flask API + scripts, trained ML models, MongoDB schema/scripts all packaged and handed off per §9.
- Priority: Must · Points: 3

---

## Out of scope / explicitly "Won't" (this stage)

- iOS or cross-platform support (spec restricts to Android Native, §2).
- Multi-tenant admin backoffice beyond the ML dashboard described in §3.
- Production-grade certificate management (self-signed/dev TLS is acceptable per stage scope; flagged in US-7.3).
