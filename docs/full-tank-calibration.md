# Full-to-full fuel calibration

Full tank requests the pump volume; the first full refill establishes a baseline. Actual fuel consumed is subsequent full-refill litres plus recorded intermediate top-ups. Raw integrated consumption is tracked separately from corrected values and the clamped remaining-tank estimate.

At the start of a recording interval the adapter may report speed and RPM before the first usable fuel rate or mass airflow value. Beta 21 allows up to 3.5 seconds for that first input. An established four-second fuel gap still makes the cycle ineligible, even when trip statistics can estimate the missing segment. The tank dialog shows detected gaps before the next fill. Once a cycle is incomplete, the next confirmed full refill starts a fresh baseline.

An observation requires explicit confirmation that all trips and refills were recorded, no detected running-data gaps, and at least 5 L actual and raw consumption. Individual ratios outside 0.5–2 are rejected. The latest three accepted observations are provisional until their maximum/minimum ratio is at most 1.1. Then the volume-weighted factor (total actual / total raw) is applied to future calculated consumption, tank depletion and trip accumulation. Historical trip totals and ECU readings are unchanged.

The active factor, provisional observations and current cycle survive app restarts. Demo state is separate. Manual remaining-fuel edits discard the current cycle; changing adapter, fuel type, tank capacity or rate source resets calibration. Offline travel cannot be detected reliably: the UI requires the user to confirm full recording coverage. Missing or unconfirmed cycles merely establish a new full baseline.

Validation: synthetic regression tests in private CalculationTests cover three-cycle convergence, full spread disagreement, provisional/applied persistence, raw versus corrected integration, intermediate refills, missing readings, unconfirmed coverage, manual resets, source changes, invalid input and continued integration beyond estimated zero.

## Fuel journal

Open **Car Info → Fuel analysis → Fuel journal**. The summary card opens the latest full-to-full results when available. The pump icon opens the refill list from Fuel analysis or Calculated tank.

- Log a current refill through **Calculated tank**. Saving a top-up or a full tank updates the estimate and adds one receipt. Setting the remaining level by hand creates no receipt.
- Use **Add refill** in the journal to enter an older receipt. Check the date, time and odometer, which default to the current values. You can also record the station, price per litre and currency.
- Tap a receipt to edit it or use the trash icon and confirm removal. Journal changes recalculate the affected intervals. They leave the live tank, calibration and trips unchanged.
- Open **Full to full** and tap an interval to see its receipts. The first full tank establishes the starting level. Add all intermediate top-ups and the closing full refill, divide by the odometer distance and multiply by 100. For example, a 15 L top-up and a 25.8 L closing fill over 510 km give 8.0 L/100 km.

For a meaningful result, fill to the same level and record every purchase. Both full tanks need odometer readings and the distance must be positive. If a known odometer reading goes backwards, the journal shows a dash until the readings are corrected. Cost per 100 km requires prices in the same currency for all purchases counted.

The journal is included in the app backup. Demo receipts are separate. For earlier refills, enter the receipts manually since the calibration history has no individual purchase details.
