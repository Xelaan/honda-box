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
virtualized list; the overview remains a smaller selection. Speed sampling has
priority so a long sensor list does not starve recorded-trip inputs. Honda engine addresses are probed with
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
enabled preference persist, so returning resumes connection when awake. Manual
Disconnect disables reconnection until another explicit adapter selection.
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

Honda Box Trip A and B persist local connected-sample distance, time, movement,
idle, speed and fuel integrals. Gaps longer than 3.5 s are not filled in. Fuel
coverage is shown, and average consumption/range is withheld below 95% fuel
coverage. Reset buttons affect only local app counters. No OEM Trip A/B or
Maintenance Minder values are changed. GPS/phone sensor metrics are not invented
when no provider supplies them.

The complete local build is version **0.9 Beta 10** (`0.9-beta.10`, Android versionCode 62). `build_beta.py` requires and bundles the ignored provider and its attributed OBDb data. A plain `build.py` remains the public, provider-free build. Neither build packages the research database.

## Explicit fuel experiments

The full beta exposes [Fuel tests](fuel-tests.md) from Debug and the OBD adapter settings. Tests are individually requested or run as a fixed batch, serialized with normal polling, and cancelled when their screen/session ownership ends. Results and complete bounded raw responses are exported under `obd.fuelTests`. They remain separate from sensor discovery, dashboard fuel and calculations.
