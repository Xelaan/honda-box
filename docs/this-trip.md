# This Trip

Provides the same twelve metrics as Trip A/B, with a default Overview distance card and a details window. Manual reset affects only This Trip.

The previous trip stays visible until fresh positive RPM confirms a start. If RPM is unavailable, OBD speed above 1 km/h can confirm movement. GPS alone cannot start a trip. The app archives the completed trip once, starts This Trip from zero and leaves Trip A and B intact.

The app looks for any of these signs that a new drive is starting.

- Engine runtime (01 1F) drops by more than three seconds on the same ECU. When supported and enabled, this PID gets the first available polling slot after connection or a polling pause of at least ten seconds.
- After a gap, a progressing runtime from the same ECU puts engine start more than five seconds after the last confirmed activity. This catches a late reconnect even when the new runtime already exceeds the previous value. The time comparison is only valid within the same head-unit boot.
- The head unit explicitly reports ACC OFF.
- Fresh zero-RPM readings from the same source span at least five seconds while stationary. A gap over five seconds breaks the sequence. Movement reported by OBD or fresh GPS speed rules out a stationary stop.

A screen wake, app restart, missing data, change of ECU, Bluetooth reconnect or stationary idle alone preserves the trip. If the engine stopped out of view and there is no reliable restart evidence, recording continues on the existing trip. The OBD trace records the reason for a detected stop or restart.

Beta 21 saves the last confirmed activity time and the stop time across head-unit sleep. This Trip still archives on the next start. Its end date follows the previous drive, even when the next start is on a different day. Existing archived dates stay unchanged.

Trip totals are saved on a stop or restart transition, on disconnect and periodically during recording. Confirmed restarts break distance and fuel interpolation. See [trip calculations](obd-integration.md) for how gaps within a drive are handled. Demo trip totals are illustrative.

## Trip summary

The optional overlay shows duration, distance and estimated cost once per **This Trip**. A confirmed engine stop needs two separate stationary zero-RPM observations from the same ECU and the trip calculator’s stop confirmation. An adapter reconnect, service restart or manual Trip A/B reset cannot re-enable a summary that was already shown for this drive.

If OBD disconnects, the last valid wheel speed must show the car was stopped and GPS must have gone silent at least five seconds before the disconnect. Honda Box waits 60 seconds for the connection to recover. Reconnecting or moving cancels this notification. This fallback only controls the overlay and leaves trip recording and history unchanged.
