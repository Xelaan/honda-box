# GPS speed and fallback

Settings → Vehicle → GPS has separate opt-in switches for speed and calculation fallback. Precise location permission is requested only when enabling GPS. Android location services must also be on. Both preferences are included in full backups; Android permission is not.

Foreground mode subscribes while Car Info/OBD is active and the head unit is awake; optional background mode also uses the running service. Sleep, service shutdown (without an active screen), disabling GPS, or demo mode ends subscriptions. It does not store coordinates, routes or make network requests. GPS speed is an optional dashboard field, available without an OBD connection.

Calculation fallback operates during a live OBD connection, when all valid OBD speed sources are missing or stale. Zero OBD speed remains authoritative. GPS fixes require speed and horizontal accuracy ≤25 m, age ≤2.5 seconds, speed ≤90 m/s and reported speed uncertainty ≤1.5 m/s when supplied. Below 0.8 m/s is treated as stopped. No distance is bridged across sample gaps exceeding 3.5 seconds or changes in speed source.

Trip distances use the selected speed source. Calculated mileage prefers PID 0131. GPS distance added while a previously established counter is unavailable is credited against future counter increments, avoiding duplicate mileage; the credit is saved with the odometer. GPS cannot supply fuel rate or reliably detect engine restarts on its own. Physical head-unit reception remains to be validated.

Android API references: https://developer.android.com/reference/android/location/Location and https://developer.android.com/reference/android/location/LocationManager

## GPS fields and background service

Calculated includes GPS speed, latitude, longitude (five decimals), and altitude in metres above the WGS84 ellipsoid supplied by Android (not guaranteed sea-level height). Missing speed/altitude remains unavailable even if coordinates are valid. Live coordinates expire after 2.5 seconds. Optional track recording writes coordinates and point telemetry into trip history and full backups.

Background GPS is separately opt-in and owned by ProbeService. Android 10+ requires background location permission; the settings screen links to permission controls. Head-unit sleep and explicit service stop end location subscriptions. Foreground GPS remains available without background permission.

## Offline station packs and fuel reminders

Russia is bundled as assets/stations/ru.sqlite. Other ISO countries can be downloaded manually from the Private.coffee Overpass service; only the selected country code is sent, never the car location. Country imports are transactional, bounded, and cancellable. Removing a country does not erase trips or fuel data. These replaceable public station packs are separate from personal-data backup; GPS/reminder settings and suppression state are backed up. Source attribution is in the country window and assets/stations/NOTICE.txt.

Station prompts require a recent approach above 5 km/h, a stop of 3 to 30 minutes near a mapped station (within 90 m), and either movement resuming, an observed engine-off/restart, or returning from a location gap. Beta 21 counts stationary intervals up to 1 km/h. Brief movements in a pump queue pause the count. Continuous positive engine RPM throughout a stop suppresses a departure prompt. GPS-only detection and a return after head-unit sleep remain supported. A two-hour cooldown follows dismissal. They can appear while driving, as requested; missing/unreliable location cannot establish a station stop. No physical-car test has yet verified the heuristic.

Optional low-range overlays trigger at 100 and 50 km, including while driving, using calculated tank range. Each is marked shown only after its overlay is added successfully, and remains visible for up to 20 seconds. The 50 km alert supersedes an unshown 100 km alert. A recorded refill that raises calculated range above 100 km re-arms both. A separate optional Overview card appears while range is ≤100 km. Manual dashboard selections remain independent.

## Optional trip tracks

Record trip tracks is off by default in Settings → Vehicle → Tracks. Accepted GPS fixes are recorded at most once every ten seconds, with gaps longer than thirty seconds marked as new segments. Each point includes timestamp, coordinates, altitude, reported GPS accuracy, speed and its source, instantaneous consumption with its unit, fuel rate, RPM, coolant, ECU torque, and separately estimated torque. Missing values remain null.

SQLite schema 2 adds route points to the existing trip-history database, upgrading schema 1 without deleting statistics. Archiving any trip atomically assigns that trip's active points to the same UUID as its saved statistics; other active trips retain their points. Trip history deletion removes associated routes; deleting routes alone retains statistics. Version 2 history backups include active and archived routes and validate every archive association before restore; version 1 remains readable.

The Tracks screen loads routes on a background thread. Archived routes load once per view. Active routes reuse a bounded preview, append new points and rebuild when the preview fills. The Tracks screen mirrors Fuel Analysis with This Trip/A/B tabs, statistics, linked history, an offline route sketch and point timeline. It does not download map tiles. Routes break at missing GPS segments; the display samples up to roughly 4,000 points, while stored data and backups retain all points. GPS movement can rule out a stationary stop. GPS alone never starts a new [This Trip](this-trip.md).

Fuel/refuelling notification conditions are evaluated once per minute on a background worker. A notification can therefore follow its condition by up to roughly one minute. Live GPS sampling and speed calculations retain their faster cadence; track storage is limited to one point every ten seconds.

Notification detection samples GPS coordinates, speed and engine state every ten seconds into a transient buffer capped at 181 samples and 30 minutes. A once-per-minute worker consumes those samples; old entries and stale stop candidates expire even without a new valid GPS fix. This buffer is not backed up and does not limit saved trip-route history.

Calculated Compass (GPS) shows true-north direction of travel and degrees. It can be pinned to Overview or Engine. Requires a fresh valid GPS fix, bearing and GPS speed of at least 5 km/h; reported bearing uncertainty above 30° is rejected. It shows unavailable while stopped or stale and does not use a magnetic sensor or additional GPS requests.

Track points pause after 60 continuous seconds without fresh evidence of a running engine or movement above 1 km/h. Keeping the app/GPS active while parked records only this grace period. The inactivity timer survives OBD reconnects; positive RPM or movement resets it immediately. On resumption a new route segment starts, so the stopped interval is not joined. GPS sampling and fuel-reminder detection remain active when enabled.

The track activity check evaluates fresh, accuracy-checked GPS speed independently even when OBD reports zero. Movement reported by either source prevents pausing; GPS drift and stale/inaccurate samples do not count as movement.
