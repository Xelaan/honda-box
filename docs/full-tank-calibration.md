# Full-to-full fuel calibration

Full tank requests the pump volume; the first full refill establishes a baseline. Actual fuel consumed is subsequent full-refill litres plus recorded intermediate top-ups. Raw integrated consumption is tracked separately from corrected values and the clamped remaining-tank estimate.

At the start of a recording interval the adapter may report speed and RPM before the first usable fuel rate or mass airflow value. Beta 21 allows up to 3.5 seconds for that first input. An established four-second fuel gap still makes the cycle ineligible, even when trip statistics can estimate the missing segment. The tank dialog shows detected gaps before the next fill. Once a cycle is incomplete, the next confirmed full refill starts a fresh baseline.

An observation requires explicit confirmation that all trips and refills were recorded, no detected running-data gaps, and at least 5 L actual and raw consumption. Individual ratios outside 0.5–2 are rejected. The latest three accepted observations are provisional until their maximum/minimum ratio is at most 1.1. Then the volume-weighted factor (total actual / total raw) is applied to future calculated consumption, tank depletion and trip accumulation. Historical trip totals and ECU readings are unchanged.

The active factor, provisional observations and current cycle survive app restarts. Demo state is separate. Manual remaining-fuel edits discard the current cycle; changing adapter, fuel type, tank capacity or rate source resets calibration. Offline travel cannot be detected reliably: the UI requires the user to confirm full recording coverage. Missing or unconfirmed cycles merely establish a new full baseline.

Validation: synthetic regression tests in private CalculationTests cover three-cycle convergence, full spread disagreement, provisional/applied persistence, raw versus corrected integration, intermediate refills, missing readings, unconfirmed coverage, manual resets, source changes, invalid input and continued integration beyond estimated zero.
