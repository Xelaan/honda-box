# Fuel-reading experiments

Park before testing and connect the selected OBD adapter. Close any other app using the adapter.

## Accord CU2 tests

In the full beta, open **Settings → Vehicle → OBD adapter → Accord CU2 tests**. Each button reads one block. **Run all tests** reads just the seven blocks below.

| Request | Transmit ID | Experimental readings |
| --- | --- | --- |
| `22 2203` | `18DA1DF1` | Oil pressure |
| `22 2221` | `18DA1DF1` | Gear |
| `22 2611` | `18DA11F1` | Air/fuel ratio and lambda |
| `22 2666` | `18DA11F1` | Engine oil level and temperature |
| `22 2660` | `18DA1DF1` | Odometer |
| `22 2663` | `18DA1DF1` | Misfire counts for cylinders 1–4 |
| `22 2662` | `18DA11F1` | VTC duty |

Use **Show / hide request and response** to inspect each exchange. **Export results** saves up to 70 attempts under `obd.accordCU2Tests` in the diagnostic JSON, including CAN IDs, requests, replies, outcomes and decoded candidates. Export before selecting another adapter, switching to Demo or closing Honda Box. These readings do not update the calculated odometer or other trip data.

## Periodic logging

On the full beta, tap **Car Info → Overview → Possible fuel level** to open Fuel check. Enable **Log every 5 minutes** for the selected adapter. This option starts off and persists across restarts. The service can collect readings with the screen closed. It waits for a live 29-bit protocol 7 session with primary ECU `18DAF111`, a short settling period, and fresh speed and positive RPM readings. A stopped car with its engine running qualifies.

Before each step the app looks for a fuel-rate or MAF reading no older than 400 ms and speed and RPM no older than 800 ms. It gives the required trip inputs priority and defers the optional check if it cannot refresh them. Each cycle reads DA11 `22 2613` once with a 2.1-second response timeout, resumes trip polling, then listens silently in protocol 6 for up to 1.1 seconds or 16 KiB. Adapter setup and recovery take additional time. Fuel polling gets priority after each step. Manual fuel checks still allow a three-second capture. It skips `22 2623`. Five consecutive incomplete samples or transport failures pause automatic checks. Turn the switch off and on to retry.

| Source | Data recorded |
| --- | --- |
| DA11 `22 2613` | Byte K, index 10 in the 54 data bytes after `62 26 13` |
| `0x1A6` | Median of byte 4 and median of byte 5, counted from 1 |
| `0x378` | Median of bytes 5–6 as a big-endian word, counted from 1 |

**Possible fuel level** uses DA11 K and byte 5 of at least three checksum-verified `0x1A6` frames. Byte 4 checks that the pair is plausible. The two measurements must be within 20 seconds of one another. The app smooths the paired counts across recent checks to reduce movement of the float. A single 25.8 L refill in a 65 L Accord CU2 provided two reference points, about 60% and full. Values below that reference are marked **Extrapolated**. Below the observed sender band the app shows **&lt; 60%** when both inputs agree. This is experimental and does not change the calculated tank, range, trips or reminders.

Automatic logging can keep the **Last reading** through one missed or delayed check, with its original age. It expires after 11 minutes. A manual reading with logging off expires after six minutes. A disconnect, adapter change, tank correction or refill clears the filter. Failed checks keep their own outcomes in the log.

The `0x378` word can rise while the car consumes fuel. Fuel check shows the word divided by 32 as **Possible range** in km when multiple frames support the format. It matched the dashboard on the tested Accord CU2. Check it against your own cluster. The word is optional and has no effect on the percentage. New log rows identify the method as `sender-v2` and include `rangeCandidateKm` when available.

With logging enabled, enter refills and corrections on the **calculated tank** as usual. Tap **Save log** in Fuel check to export the most recent 1,024 entries for this adapter under `obd.fuelSampling.samples`. The local journal survives restarts. It includes timestamps, available calculated litres and percentage, capacity, raw candidate values, frame counts, outcomes, possible percentage and tank changes. A completed manual fuel check also records a comparison. Periodic entries store summaries. Use the manual check below for complete bounded transcripts.

## Fuel check

Open **Settings → Vehicle → OBD adapter → Fuel check**. **Settings → About → Debug → Fuel tests** opens the same screen.

1. Park with the adapter connected and tap **Run fuel check**. Honda Box reads DA11 `22 2613` and `22 2623` once each using the long-reply profile. A silent 11-bit CAN recording follows for up to 3 seconds or 16 KiB. Normal polling pauses during these steps.
2. Tap **Save log** and choose a file. A missing reply or a failed recording is useful evidence too. A reply alone cannot establish a fuel quantity.
3. After refueling, let the gauge settle and repeat. Keep both files and note how many litres you added.

The JSON contains the current run in `obd.fuelTests.latestCheck` and the preceding completed run in `obd.fuelTests.previousCheck`. A cancelled run does not displace the last completed comparison. Changing adapters, switching Demo or ending the process clears this in-memory history. Individual tests remain separate in `obd.fuelTests.results`, which keeps the latest result per command and target.

## More tests

Tap **More tests** for individual commands, timing profiles and the full **Run all tests** batch. Only that full batch includes the cluster, diesel and standard fuel tests. Explicit requests share the polling worker. No diagnostic writes, resets, actuator operations or automatic retries are sent. The enhanced-polling preference is optional.

| Button | Request | Transmit header | Candidate fields |
| --- | --- | --- | --- |
| Standard fuel | `01 2F` | Existing standard functional header | Standard percentage, including valid zero |
| Engine 11 / Engine 10 | `22 2613` | `18DA11F1` / `18DA10F1` | DA11 uses raw K at index 10. DA10 retains the older level candidate at index 11 × 100/255 and average at indexes 12–13 / 10. |
| Engine alternate 11 / 10 | `22 2623` | `18DA11F1` / `18DA10F1` | Raw data only. Fuel mapping unverified. |
| Diesel 11 / Diesel 10 | `22 2516` | `18DA11F1` / `18DA10F1` | Level: byte 29 × 100/255 |
| Cluster fuel | `22 7029` | `18DA60F1` | Sender: bytes 10–11; gauge: 12–13; stopped: 14–15; each /100 litres |
| Cluster range | `22 702A` | `18DA60F1` | Raw only; no range formula asserted |
| Cluster consumption | `22 702B` | `18DA60F1` | Raw only; no consumption formula asserted |
| 11-bit CAN | `AT SP 6` then `AT MA` | Silent capture | All IDs, up to 3 seconds or 16 KiB |
| Connected CAN | `AT MA` | No diagnostic request during capture | At most 3 seconds or 16 KiB, then stop and wait for prompt |

Byte indexes above are zero-based **after ISO-TP reassembly and removal of `62 DID_hi DID_lo`**. Two-byte candidates use big-endian order. Custom mappings come from the locally researched Honda diagnostic definitions and require validation on the actual vehicle. A positive reply does not establish that every byte/field is supported. Zero-filled unused fields must not be mistaken for an empty tank. Out-of-range average percentages are omitted. Other candidate results remain visible as experimental evidence; none updates the normal fuel gauge, supported-sensor catalogue, range estimate, or trip calculations.

Expected physical responses reverse the tester/module addresses, for example `18DAF111` for engine 11 and `18DAF160` for the cluster. Wrong-ECU, wrong-DID, partial, out-of-order and overflowed diagnostic replies do not produce decoded values. Negative responses, `NO DATA`, adapter-command rejection and connection errors have separate outcomes.

## Passive recording

The quick check temporarily selects protocol 6 for silent recording and restores the detected polling protocol afterwards. The preceding DA11 requests use protocol 7. No diagnostic requests are sent during the recording. See the [ELM327 protocol and monitoring commands](https://www.elmelectronics.com/wp-content/uploads/2016/07/ELM327DSH.pdf).

The optional filter on **Connected CAN** accepts exactly three hex digits (`000`–`7FF`) or eight (`00000000`–`1FFFFFFF`). It is a receive filter only. Blank records all IDs on the currently connected CAN protocol; it cannot reach a separate B-CAN network or discover a fuel CAN ID automatically. No arbitrary transmit command or sender wiring experiment is exposed.

The adapter must acknowledge silent monitoring (`AT CSM1`) and disabled automatic flow control (`AT CFC0`). The capture stops with a character and consumes the prompt before normal requests resume. Byte/time limits and adapter `BUFFER FULL` are reported. A failed stop, lost connection or failed restoration forces reconnect instead of sending ordinary requests into a running monitor. A reconnect repeats warm reset if the first command only stopped an old monitor stream.

## Results, cancellation and export

Results retain request, ECU, raw reply, reassembled payload, candidate values, outcome, time and truncation state. Expand **Show / hide raw response** to inspect it. The on-screen raw text may be shortened; **Export results** includes the whole bounded capture in the existing diagnostic JSON under `obd.fuelTests`.

For manual checks, **Stop**, leaving the test screen, ACC sleep, disconnecting, changing adapter, enabling Demo, or a connection failure cancels unfinished tests. Queued tests never restart automatically. Results stay in memory until the adapter changes, Demo changes, or the app process ends. Test controls are disabled in Demo, without a backend, and until the OBD connection is live. Ordinary polling/service ownership resumes according to existing lifecycle settings.

## Evidence and limitations

- [Recorded 2013 TSX reply to `222613`](https://github.com/OBDb/Acura-TSX/blob/main/tests/test_cases/2013/commands/DA11.11.222613.yaml) establishes that request on that captured car; its published assertions cover EVAP/A/C fields, not these fuel candidates.
- [2010 TSX command support](https://github.com/OBDb/Acura-TSX/blob/main/tests/test_cases/2010/command_support.yaml) lists cluster `227029` as unsupported. This remains a deliberate experiment, not claimed Accord Euro support.
- [Honda Accord signal definitions](https://github.com/OBDb/Honda-Accord/blob/main/signalsets/v3/default.json) contain the `7029` gauge-volume candidate. Different markets/generations must not be conflated.
- [ELM327 documentation](https://www.elmelectronics.com/wp-content/uploads/2017/01/ELM327DS.pdf) describes addressing, flow control, monitoring and receive filters.

Only synthetic protocol/transport fixtures and a disposable Android emulator were used for this release. Physical adapter/Accord fuel support remains unverified. The Honda-derived research database remains local and is never packaged or published.

## Adapter comparison modes

The adapter picker hides missing names and labels consisting only of hex/address characters; the selected adapter stays accessible. Named Classic and BLE devices remain visible.

The mode selector applies to both Classic Bluetooth and BLE. Opening the page sends no test. The default in Beta 10 is **ELM defaults · long replies**; normal driving polls keep their existing settings.

| Mode | Diagnostic response window | App prompt timeout | Enhanced request framing |
| --- | --- | --- | --- |
| Baseline | Adaptive, max 600 ms | 4 s | Raw CAN; requests 8 ms spacing |
| Slow · raw CAN | Fixed 1020 ms | 10 s | Raw CAN; requests 40 ms spacing |
| Slow · ELM automatic formatting | Fixed 1020 ms | 10 s | ELM creates PCI/padding; requests 40 ms spacing |
| ELM defaults · long replies | Fixed 1020 ms | 10 s | ELM creates PCI/padding and supplies default flow control; long messages enabled |

The slow modes use `ATAT0`, `ATSTFF`, and enhanced flow-control data `300028`. Automatic formatting additionally uses `ATCAF1` and sends `222613` instead of its manually padded CAN frame. `ATH1` preserves ECU identity and ISO-TP framing in received replies. These settings follow the [ELM327 command reference](https://www.elmelectronics.com/wp-content/uploads/2017/01/ELM327DS.pdf). Actual adapter support must be tested; an OK response to a setting is not proof of correct firmware behavior.

A completed test restores normal addressing, automatic formatting/flow control, adaptive timing, and the polling window. A missing completion prompt forces reconnection; queued tests are cancelled rather than replayed into an unknown adapter state. Stop and leaving the screen cancel the session without waiting for the 10-second timeout. Passive monitoring remains bounded to 3 seconds / 16 KiB and does not use the selected timing mode.

### Comparing the two adapters

1. Select one adapter, connect, and choose ELM defaults · long replies. Start with Classic for the current first-frame-only investigation.
2. Try Engine 11 `22 2613` and `22 2623`, or Run all. Export the results.
3. For comparison, choose the earlier Slow · ELM automatic formatting or Slow · raw CAN mode, repeat, and export again. Use Baseline if a direct Beta 8 comparison is needed.
4. Repeat with the other adapter. Export before switching: results are cleared when changing devices and each repeated individual request replaces its previous result.

Results include the selected mode, elapsed duration, full bounded raw reply and failure details. Both transports preserve partial timeout data (up to the existing 32 KiB response limit), without decoding it as a completed result. BLE fuel reads additionally log the first 64 notification boundaries with byte counts and hex payloads, including the Android 10 callback path. The in-memory trace retains at most 1000 entries, 2048 characters each; it is exported only on request.

Synthetic regressions cover missing middle ISO-TP frames even when the final frame arrives. Missing frames never become zero-filled fuel readings. Monitor acknowledgements such as `OK` are reported as no CAN data, not a successful traffic capture. CAN headers and data must be present to report captured traffic.

The owner reports motivating these changes showed a Classic adapter that never completed enhanced requests and a BLE adapter returning incomplete positive replies. Those reports do not prove where data was lost or that any candidate field is a usable fuel gauge. No physical adapter was connected during development; these modes are diagnostic comparisons, not a confirmed vehicle fix.

## Default flow control and long replies (Beta 10)

Select **ELM defaults · long replies** (selected on opening the screen). Start with the Classic OBDII adapter, then press Engine 11 `22 2613` and Engine 11 `22 2623`. Export the results. Repeat with BLE if useful. Export before changing adapters or repeating a request.

This mode uses `ATSP7`, `ATCAF1`, `ATCFC1`, `ATFCSM0`, `ATCP18`, the fixed candidate's diagnostic header and receive ID, then `ATAL`, `ATAT0`, and `ATSTFF`. It sends the unpadded diagnostic request (`222613` or `222623`). It does not configure `ATFCSH`, `ATFCSD`, `ATFCSM1`, or manual `ATCAF0` framing. Headers remain enabled for strict ECU attribution and ISO-TP assembly. Unlike Slow/AUTO, this profile does not request 40 ms frame spacing: flow-control contents come from the adapter.

The [ELM327 flow-control documentation](https://www.elmelectronics.com/wp-content/uploads/2016/07/ELM327DSH.pdf#page=46) defines mode 0 as fully automatic. The [long-message reference](https://www.elmelectronics.com/wp-content/uploads/2017/04/ELM327L_DSB.pdf#page=13) documents `ATAL` and default `ATNL`. This combined comparison is experimental: a change in outcome would not by itself identify which setting mattered.

After a completed or rejected setup, the app restores `ATNL` if long-message mode was attempted, then normal polling addressing, flow control and timing. Failed restoration causes reconnection. After a timeout without a prompt, it sends no further commands on that session, preserves partial data, and reconnects. Passive capture is unchanged.

The motivating Classic logs showed first-frame-only positive replies for both engine DIDs with AUTO, and no bytes with either raw profile. That makes the distinct default flow-control / long-message setup a targeted next comparison. Synthetic tests require both settings to produce a complete response, verify that no custom flow-control commands leak into this mode, and cover rejected settings, missing prompts and failed restoration. Complete ECU replies still need independent validation against tank readings.
