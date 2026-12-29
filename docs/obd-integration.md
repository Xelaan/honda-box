# Optional OBD integration

Car Info uses `VehicleDataClient` (API version 1), a plain Java contract in
`modules/vehicle-data-api`. The presentation imports only this contract. The
single composition point is `VehicleDataAccess`: it resolves the optional
provider, or supplies an unavailable provider without breaking OEM Car Info.

The public checkout builds without an OBD implementation. The following local
directories are ignored and intended for a separate repository:

- `modules/obd-engine`: Android-free ELM session/parser, signal definitions and
  backend tests. Its third-party data has its own license and attribution.
- `modules/obd-android`: Bluetooth and Android lifecycle implementation.

Normal `python3 build.py` excludes both providers and their data even if present.
To explicitly build the local preview with the optional modules:

```sh
python3 build_beta.py
python3 tests/run_obd_tests.py --require-backend
```

A missing requested backend fails the build instead of silently substituting a
different data source. APKs and provider directories remain ignored. The wrapper,
contract, UI, translations and build hook remain public MIT project code.

## Contract and later service extraction

The contract exposes immutable readings and connection snapshots, paired-device
selection, connect/disconnect, screen visibility, awake state and selected page.
Readings carry a stable ID, units, source, experimental marker, monotonic timestamp
and freshness lifetime. There is no arbitrary-command interface in the UI. The Debug fuel-test screen exposes a fixed enum of read experiments and bounded passive capture; its raw results use dedicated immutable DTOs and never enter normal sensor readings.

To extract the provider into another APK/service, replace only the factory/client
inside `VehicleDataAccess` with a Binder implementation of this contract. Encode
these DTOs in IPC parcels, preserve API_VERSION, forward binder-death to a
disconnected snapshot, and stop polling on unbind/client death. The provider's
Bluetooth permissions/preferences then belong to that service package. This
preview uses the in-process provider; an external service is not implemented yet.

## Current preview

Open Settings → Vehicle → OBD adapter. Classic adapters are paired through
Android/FYT Bluetooth settings; BLE adapters can be found with the ten-second
discovery action. Device rows identify Classic or BLE. Android may require
Location permission and Location enabled for BLE discovery under the current
legacy target SDK. The app does not derive or store location from BLE scans.
The Honda/TSX enhanced-polling option has been removed from Settings. Adapter connections use standard OBD polling, and saved enhanced-polling opt-ins are ignored at startup. Explicit Debug fuel tests remain separate.

The BLE provider recognizes FFF0 (FFF2 write / FFF1 notify), FFE0 (FFE1 combined)
and Nordic UART serial GATT profiles. It validates characteristic properties,
waits for notification subscription, serializes writes, handles fragmented
notifications, and closes GATT on timeout/cancellation. Other BLE services are
reported as unrecognized rather than guessed. These are protocol implementations,
not claims that every adapter or FYT Bluetooth stack has been hardware-tested.

The provider discovers standard PID support through all eight support blocks
(00–E0), keeps responding ECUs separate, and decodes only matching complete
responses. The local backend includes the full OBDb SAE J1979 catalogue (205
Mode 01 requests). Supported PIDs without a known decoder are exposed as raw
payloads rather than guessed engineering values. All sensors is a searchable,
virtualized list. With All sensors open, overdue speed, RPM, fuel rate, MAF,
fuel type and lambda requests take priority. The remaining catalogue gets a
regular turn after at most three priority requests.

Five consecutive failures of the same scheduled request pause it for the
selected adapter across reconnects and app restarts. The normal window and
slow retry count together. A matching payload from any advertised ECU clears
the streak. Timeouts and connection losses are attributed to the request
awaiting its reply, which identifies a suspect but does not prove causality.
Missing replies require a responsive ECU before they count. Discovery, AT setup,
cancelled sessions, failed writes, manual tests and fault operations are excluded.

In All sensors, search for “Read error” or “Ошибка” and open a card to see
the request, reason, time and count. Resume polling re-enables every field
from that request. The diagnostic export includes current streaks and paused
requests in `obd.pollFailures` with the affected sensor IDs.

Honda engine addresses are probed with
documented read requests, not inferred from the vehicle badge. Unsupported
channels back off. Fault Codes explicitly reads standard OBD stored (03), pending (07) and permanent
(0A) codes. It preserves responding ECU identity, counts and read age; absent or
malformed responses are unknown/partial, never an all-clear result. This is not a
complete ABS/SRS/body-module scan. No clear-code, actuator, adaptation or other
vehicle-write functions are exposed. Diagnostic read requests do transmit requests on the bus.

Opening OEM data remains independent of the existing FYT/BSJ connection. Unknown
OEM trip fields are retained as raw values without assigning them to consumption
or range. OBD values do not overwrite FYT/BSJ state.

Polling runs while Car Info/connection settings are visible, or while the
existing Honda Box foreground service is active. Background polling prioritizes
calculation inputs. With neither owner active the socket closes. Leaving
connection settings always cancels discovery. Settings → Vehicle uses the same
DUDU controls, dialog, choice rows, help and typography as the other settings.
ACC sleep and main service shutdown also suspend it. The selected adapter and
enabled preference persist, so returning resumes connection when awake.
If Bluetooth starts later than the head unit, the service signals the waiting
OBD worker when Android reports Bluetooth is on. While the radio or permission
is unavailable, the worker also rechecks readiness every 10 seconds. These
checks do not scan or send commands. The diagnostic trace records the wait
reason and resumption. ACC OFF cancels the wait. Manual Disconnect disables
reconnection until another explicit adapter selection.
Retry, incomplete replies and session changes cannot present old data as live.
Demo is explicitly labelled and never opens Bluetooth; demo samples are discarded
when demo ends. No trip logging or cloud transfer is added.

## Validation

Backend checks include fragmented BLE input and public recorded TSX response fixtures with a scripted ELM
adapter. `ObdUiTests` exercises the wrapper and actual Car Info in English/Russian,
day/night, including zero values and exiting demo, on a disposable emulator.
`ObdSettingsTests` checks the shared Vehicle card/window, enhanced-data option and
no implicit BLE scan. `ObdMissingTests` verifies the public build without a backend.
`ObdPreview` leaves a labelled demo open for review. These do not establish
physical ELM/FYT/vehicle compatibility. Do not publish test APKs.

The downloaded Torque and TorqueScan APKs were inspected locally as references;
neither their code nor assets are included in this repository or provider.

## Trip and consumption research

The local research database contains instrument-cluster DID 702A (range/fuel
economy fields) and 702B (instantaneous consumption and display unit), plus
trip-reset/selection settings. Actual factory Trip A/B counter values are not
yet mapped. These are not enabled as live decoded readings: chassis support,
packet offsets and unit semantics need validation against an actual CU2 capture.
The Honda-derived database is in the ignored backend research directory and is
not packaged into either APK. No OEM counters are reset or replaced by estimates.

## Calculated data

The separate Calculated section contains 59 calculated, recorded or estimated
metrics. These are original documented formulae, not a claim of identical Torque
algorithms. Optional profile inputs live under Settings → Vehicle → Calculation
profile: fuel type, engine displacement, occupied vehicle mass, tank capacity,
fuel price and currency label. Unknown inputs stay unavailable.

Fuel rate uses the ECU reading where supported. The petrol-only MAF fallback
uses 14.7:1 stoichiometric ratio, density 0.745 kg/L and measured lambda when
available (otherwise lambda 1); it is explicitly an estimate. Diesel requires
ECU fuel rate. Consumption, UK/US MPG, fuel cost and tailpipe CO2 estimates build
on those inputs. CO2 assumptions are 2.31 kg/L petrol and 2.68 kg/L diesel.

Boost/vacuum uses MAP minus barometric pressure. Volumetric efficiency assumes a
four-stroke engine and uses configured displacement plus RPM/MAF/MAP/intake air.
Acceleration power is mass × acceleration × speed, without air/rolling/drive
loss correction; its RPM-referred torque estimate is labelled separately from
torque/power calculated from actual ECU percentage/reference torque parameters.
Performance times interpolate OBD speed samples; they are not precision timing.

This Trip, Trip A and Trip B match speed and fuel on their own sensor timestamps.
Only overlapping intervals count. Coverage is the share of trip time with both
measurements. An explicit interruption or more than 3.5 seconds between samples
marks a gap. With **more than 70% measured coverage**, the app integrates a linear
estimate between the readings on either side of each gap. At exactly 70% coverage
or below it uses recorded totals only and withholds that trip’s consumption and
range. It never extrapolates beyond the last reading. The average uses the distance
matched to the fuel, so an unmatched tail cannot make consumption look lower.

The calculated tank applies missing fuel once, using This Trip’s coverage.
The dashboard uses the first qualifying positive average from A, B, then This Trip.
Fuel analysis shows the range for its selected trip. Estimates affect trip fuel,
cost and CO₂, while the odometer and full-to-full calibration use no interpolated
samples. The active trip and tank save provisional corrections separately.
Archived trips freeze the eligible totals and keep the measured coverage.
An automatic reconnect requires a matching ECU runtime clock. Engine stops,
manual pauses, resets and source changes break the interpolation interval.
Without a confirming clock, only moving gaps up to one minute may bridge lost
speed readings in a live session. GPS tracks and instantaneous readings stay raw.
Reset buttons affect only local app counters. No OEM Trip A/B or Maintenance
Minder values are changed.

The complete local build is version **0.9 Beta 22.5** (`0.9-beta.22.5`, Android versionCode 79). `build_beta.py` requires and bundles the ignored provider and its attributed OBDb data. A plain `build.py` remains the public, provider-free build. Neither build packages the research database.

## CAN snapshots in Car Info

On an Accord CU2, open **Car Info → CAN** and tap **Refresh** to read one passive 11-bit CAN snapshot. The adapter pauses ordinary OBD polling, listens for up to 1.1 seconds or 16 KiB of traffic, then restores the polling context. The switch and stop handshake add time to the capture window. The timer button shows these timings for the last completed capture. An optional 30 or 60 second interval lasts only while this screen is active. The separate fuel logger keeps its own schedule.

Cluster, Driving, Body and Fuel show up to 60 distinct readings. Most cards show the last valid value, the CAN ID and a confidence label. The hazard card checks for simultaneous turn signals at any point in the capture. Instant fuel use estimates a rate from the counter change during one capture. It uses L/h at low speed and L/100 km when the speed stays at or above 5 km/h. Short samples, counter resets or missing speed readings can leave it blank. Tap for the previous reading, sample count, raw bytes and the range of values if they changed. A dash means the capture lacks a usable reading for that field. The app keeps the last eight snapshots in memory. Save the diagnostic JSON before changing adapters or exiting the app.

The **Front fog lights** card in Body uses bit 0 of byte 3 in `0x374` (one-based byte numbering). The export key is `front_fog`. This mapping is **Likely** because a rear fog light test also changed this bit. The cluster alert in byte 5 is a separate field. The display recognizes `0x00` for closed doors and `0x57` for an open door. The individual door cards use `0x405`. Cluster brightness shows raw levels from 1 to 150.

In **Compare**, choose a test while parked, tap **Capture and label**, change one condition, then repeat with the same label. The screen compares the last two consecutive snapshots, regardless of label. Taking a labeled snapshot stops the CAN timer. Each count is the number of changed bytes in the selected CAN IDs. A change only qualifies when a bit stays stable across repeated frames in each capture. Multiple cards may cover the same ID. A change alone cannot identify the function of that bit.

The optional `comparisonTest` records the chosen label. For comparable pairs, `comparedToMs` identifies the preceding snapshot and `stableChanges` records the hex ID, one-based byte position, raw values and `changedMask`. Use the mask to isolate the stable bits from any other differences between the raw bytes.

The export includes raw captures under `obd.canSnapshots`, decoded `fields` and, when measured, `timingMs`. The flag `obd.usbHostDeclared` reports the Android system feature. It cannot establish whether a particular USB adapter works. Demo snapshots stay out of the log. CAN values are for comparison and do not update the app's odometer, trip history or fuel calculations.

## History in Car Info

* Tap the OBD status at the bottom of the sidebar. The history keeps the last 30 connection sessions. Each timeline keeps its first eight entries and the most recent transitions, up to 40 events. It shows Bluetooth availability, connection attempts, the adapter and ECU handshakes, losses and recovery. Response times come from normal polling. The app sends no extra commands for these measurements. Fuel coverage uses the time with measured fuel data during the session. The problem sensors tab can resume a paused request on the selected adapter.
* Open the history icon in Fault codes to see up to 200 scans. Before clearing, the worker reads the faults again and commits the codes, calculated odometer if available and fresh readings from the app. These readings are sampled at scan time and are separate from ECU freeze frames. The worker cancels clearing if it cannot read stored codes or save the snapshot. A follow-up scan records the result separately. A missing or partial reply is labelled as such.
* Fuel analysis opens the [fuel journal](full-tank-calibration.md). The full-to-full calculation includes every top-up after the first full tank through the closing full tank. It requires an increasing odometer. Editing or deleting a receipt updates historical totals and leaves live tank calibration unchanged.
* Monthly stats groups individual drives by local end date and includes the current drive once. Trip A and B overlap these drives and are excluded. Driving time counts movement. Fuel used comes from trip estimates. Expenses include dated fuel purchases with prices and currencies, with a separate subtotal per currency.

The fuel journal, session summaries and fault scans are included in the app backup. The latter two retain neither raw adapter logs nor location data. The new histories begin with this release. Earlier recorded drives can already contribute to monthly statistics.

## Fuel experiments

The full beta exposes [Fuel tests](fuel-tests.md) from Debug and the OBD adapter settings. Manual tests are individually requested or run as a fixed batch, serialized with normal polling, and cancelled when their screen/session ownership ends. Results and complete bounded raw responses are exported under `obd.fuelTests`.

The optional [periodic comparison](fuel-tests.md#periodic-logging) runs on the existing OBD worker. It records three candidate sources alongside the calculated tank and exports a per-adapter journal under `obd.fuelSampling.samples`. Overview displays the latest usable result as **Possible fuel level**. Neither path changes the calculated tank, range or trip data.
