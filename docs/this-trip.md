# This Trip

Provides the same twelve metrics as Trip A/B, with a default Overview distance card and a details window. Manual reset affects only This Trip.

PID 01 1F (engine runtime) is included in background calculation polling. A drop greater than three seconds from the same source marks a new session; totals reset once fresh RPM or speed confirms the engine/vehicle is running. A stopped engine preserves the completed trip. Unknown/stale runtime or a changed ECU source does not reset totals. Reconnects and app restarts preserve totals and the runtime baseline; no distance or fuel is filled across recording gaps.

Detection is conservative: if runtime is unavailable, saturated, or the next observation exceeds the old session runtime, a restart cannot be confirmed and totals remain. Persistence uses the existing periodic trip save (up to ten seconds) and disconnect save. Demo trip totals are illustrative.
