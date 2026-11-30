# Vehicle data API

MIT-licensed, Android-free boundary for Honda Box. `VehicleDataClient` contains
only commands and immutable DTOs, with a version constant for later IPC.
No proprietary/GPL code, diagnostic databases or Bluetooth implementation is
included here. Provider code is optional and lives outside the public tree.

See `docs/obd-integration.md` in the main repository for the provider contract,
build flag and planned Binder extraction boundary.
