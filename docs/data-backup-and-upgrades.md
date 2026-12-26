# Saved data, backups and upgrades

First-release baseline: app data version 1, backup format version 1, trip SQLite schema version 2 (with a non-destructive version 1 upgrade). External legacy formats are not imported. Trip-history format 2 adds route points linked to trip UUIDs; format 1 backups remain supported without inventing routes.

## Storage

`trip-history.db` stores all completed This Trip and reset A/B records, including end time, distance, elapsed/moving/idle time, fuel, coverage and maximum speed. SQLite writes each archive immediately. The analysis screen shows three recent records; its history window shows the full selected archive. Current trip totals and other settings continue to use the existing preferences storage and save cadence.

A This Trip record is archived on confirmed engine restart or manual reset. A/B records are archived on manual reset. Empty records are skipped. Demo archives remain separate and in memory. Clearing one archive does not reset its active trip.

## Backup and restore

Settings → System → Backup and restore. Android's document picker supports local storage, USB and installed document providers.

The JSON envelope identifies `honda-box-backup`, format version, data version, app version and creation time. It includes typed preferences (settings including climate panels/compact strip/auto-hide/buttons, service records, dashboard choices, calculation parameters, fuel calibration, current trip totals, adapter configuration) plus the complete SQLite trip archive. Internal migration bookkeeping, diagnostic logs, Android permissions and in-memory demo archives are excluded. Bluetooth pairing itself remains owned by Android.

Restore validates the complete document, setting types, trip fields and versions before applying changes. SQLite replaces the archive in a transaction. If applying settings or importing history fails, Honda Box attempts to restore the previous preferences. A sudden power loss can still interrupt the operation between stores. Export a backup before replacing data.

Beta 21 streams trip records and route points through a temporary file in private app storage. Export validates that file with the restore reader before copying it to the selected destination. Both directions support up to 512 MiB, 100,000 trips and 1,000,000 route rows. Settings have a separate memory budget. Allow enough space for the temporary file and restored database. Earlier betas can reject files larger than 32 MiB. Use Beta 21 or later for those files.

Restore replaces saved data. Reopen Honda Box after confirmation to load restored preferences and calculations. Unsupported versions and malformed data are rejected before confirmation.

## Future release checklist

1. Change only the version corresponding to a changed schema: `DataUpgrades.VERSION`, `AppDataBackup.FORMAT_VERSION`, or `TripHistoryStore.SCHEMA_VERSION`.
2. Add and test explicit sequential preference migrations in `DataUpgrades.migrate`; this runs before normal app initialization. Increment the stored version only after a step succeeds. No clearing or downgrade fallback.
3. Add SQL migration steps in `TripHistoryStore.onUpgrade`; SQLiteOpenHelper runs upgrades transactionally. Never drop/recreate populated tables as a fallback.
4. Add explicit backup conversion steps before `AppDataBackup.validate` checks the current schema. Do not simply accept a new/old version number without transforming and validating its contents.
5. Test from every supported prior version, malformed/newer backups, value-type preservation, reopen, and failure rollback. Keep fixtures per released format.
