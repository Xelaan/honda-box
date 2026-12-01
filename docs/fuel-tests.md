# Fuel-reading experiments

Available in the complete **0.9 Beta 8** build. Open **Settings → About → Debug → Fuel tests**, or **Settings → Vehicle → OBD adapter → Fuel tests · Debug**. Connect the selected OBD adapter first; stop Torque while Honda Box owns it. Park before running tests.

Press an individual button or **Run all tests**. Each selected request runs once on the same serialized worker as ordinary polling. Normal polling pauses during the batch. These are a fixed allowlist of read requests, never a DID/address sweep. No diagnostic write, reset, actuator or adaptation service is sent. The Honda/TSX enhanced-polling preference is not required for these explicit tests.

| Button | Request | Transmit header | Candidate fields |
| --- | --- | --- | --- |
| Standard fuel | `01 2F` | Existing standard functional header | Standard percentage, including valid zero |
| Engine 11 / Engine 10 | `22 2613` | `18DA11F1` / `18DA10F1` | Level: byte 11 × 100/255; average: bytes 12–13 / 10 |
| Engine alternate 11 / 10 | `22 2623` | `18DA11F1` / `18DA10F1` | Level: byte 11 × 100/255 |
| Diesel 11 / Diesel 10 | `22 2516` | `18DA11F1` / `18DA10F1` | Level: byte 29 × 100/255 |
| Cluster fuel | `22 7029` | `18DA60F1` | Sender: bytes 10–11; gauge: 12–13; stopped: 14–15; each /100 litres |
| Cluster range | `22 702A` | `18DA60F1` | Raw only; no range formula asserted |
| Cluster consumption | `22 702B` | `18DA60F1` | Raw only; no consumption formula asserted |
| Passive CAN | `AT MA` | No diagnostic request during capture | At most 3 seconds or 16 KiB, then stop and wait for prompt |

Byte indexes above are zero-based **after ISO-TP reassembly and removal of `62 DID_hi DID_lo`**. Two-byte candidates use big-endian order. Custom mappings come from the locally researched Honda diagnostic definitions and require validation on the actual vehicle. A positive reply does not establish that every byte/field is supported. Zero-filled unused fields must not be mistaken for an empty tank. Out-of-range average percentages are omitted. Other candidate results remain visible as experimental evidence; none updates the normal fuel gauge, supported-sensor catalogue, range estimate, or trip calculations.

Expected physical responses reverse the tester/module addresses, for example `18DAF111` for engine 11 and `18DAF160` for the cluster. Wrong-ECU, wrong-DID, partial, out-of-order and overflowed diagnostic replies do not produce decoded values. Negative responses, `NO DATA`, adapter-command rejection and connection errors have separate outcomes.

## Passive recording

The optional filter accepts exactly three hex digits (`000`–`7FF`) or eight (`00000000`–`1FFFFFFF`). It is a receive filter only. Blank records all IDs on the currently connected CAN protocol; it cannot reach a separate B-CAN network or discover a fuel CAN ID automatically. No arbitrary transmit command or sender wiring experiment is exposed.

The adapter must acknowledge silent monitoring (`AT CSM1`) and disabled automatic flow control (`AT CFC0`). The capture stops with a character and consumes the prompt before normal requests resume. Byte/time limits and adapter `BUFFER FULL` are reported. A failed stop, lost connection or failed restoration forces reconnect instead of sending ordinary requests into a running monitor. A reconnect repeats warm reset if the first command only stopped an old monitor stream.

## Results, cancellation and export

Results retain request, ECU, raw reply, reassembled payload, candidate values, outcome, time and truncation state. Expand **Show / hide raw response** to inspect it. The on-screen raw text may be shortened; **Export results** includes the whole bounded capture in the existing diagnostic JSON under `obd.fuelTests`.

**Stop**, leaving the test screen, ACC sleep, disconnecting, changing adapter, enabling Demo, or a connection failure cancels unfinished tests. Queued tests never restart automatically. Results stay in memory until the adapter changes, Demo changes, or the app process ends. Test controls are disabled in Demo, without a backend, and until the OBD connection is live. Ordinary polling/service ownership resumes according to existing lifecycle settings.

## Evidence and limitations

- [Recorded 2013 TSX reply to `222613`](https://github.com/OBDb/Acura-TSX/blob/main/tests/test_cases/2013/commands/DA11.11.222613.yaml) establishes that request on that captured car; its published assertions cover EVAP/A/C fields, not these fuel candidates.
- [2010 TSX command support](https://github.com/OBDb/Acura-TSX/blob/main/tests/test_cases/2010/command_support.yaml) lists cluster `227029` as unsupported. This remains a deliberate experiment, not claimed Accord Euro support.
- [Honda Accord signal definitions](https://github.com/OBDb/Honda-Accord/blob/main/signalsets/v3/default.json) contain the `7029` gauge-volume candidate. Different markets/generations must not be conflated.
- [ELM327 documentation](https://www.elmelectronics.com/wp-content/uploads/2017/01/ELM327DS.pdf) describes addressing, flow control, monitoring and receive filters.

Only synthetic protocol/transport fixtures and a disposable Android emulator were used for this release. Physical adapter/Accord fuel support remains unverified. The Honda-derived research database remains local and is never packaged or published.
