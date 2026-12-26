package com.crewbeat.hondabox.tests;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.View;
import com.crewbeat.hondabox.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.lang.reflect.Field;

/** Public build without either ignored provider directory must remain usable. */
public final class ObdMissingTests extends Instrumentation {
    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }

    private void ui(Runnable check) {
        Throwable[] error = {null};
        runOnMainSync(() -> {
            try { check.run(); } catch (Throwable t) { error[0] = t; }
        });
        if (error[0] != null) throw new AssertionError(error[0]);
        waitForIdleSync();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        int code = 0;
        try {
            if (!Build.HARDWARE.contains("ranchu") && !Build.HARDWARE.contains("goldfish"))
                throw new AssertionError("emulator required");
            Context c = getTargetContext();
            if (VehicleDataAccess.get(c).snapshot().problem != VehicleDataClient.Problem.BACKEND_MISSING)
                throw new AssertionError("provider unexpectedly bundled");
            Activity screen = startActivitySync(new Intent(c,CarInfoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            ActivityMonitor monitor = addMonitor(SettingsActivity.class.getName(),null,false);
            try {
                waitForIdleSync();
                ui(() -> {
                    View root = screen.findViewById(android.R.id.content);
                    root.findViewWithTag("obd-page-2").performClick();
                    if (root.findViewWithTag("civic-distance-value")==null) throw new AssertionError("OEM data unavailable");
                    root.findViewWithTag("obd-page-7").performClick();
                    View journal = root.findViewWithTag("fuel-journal-card");
                    if (journal==null || !journal.isClickable() || !journal.isEnabled())
                        throw new AssertionError("fuel journal unavailable");
                    // The gear now opens Settings. The actual connection controls are inside that dialog.
                    root.findViewWithTag("obd-setup").performClick();
                });
                Activity settings = waitForMonitorWithTimeout(monitor,5000);
                if (settings==null) throw new AssertionError("gear did not open settings");
                try {
                    waitForIdleSync();
                    Field field = SettingsActivity.class.getDeclaredField("detail");
                    field.setAccessible(true);
                    Dialog dialog = (Dialog)field.get(settings);
                    ui(() -> {
                        if (dialog==null || !dialog.isShowing()) throw new AssertionError("adapter settings missing");
                        View body = dialog.findViewById(android.R.id.content);
                        if (body.findViewWithTag("obd-scan").isEnabled() ||
                                body.findViewWithTag("obd-settings-disconnect").isEnabled())
                            throw new AssertionError("missing backend controls enabled");
                    });
                } finally { ui(settings::finish); }
            } finally {
                removeMonitor(monitor);
                ui(screen::finish);
            }
            result.putString("result","PASS: optional backend absent, disabled adapter controls, fuel journal and OEM data");
        } catch (Throwable error) {
            code = 1;
            result.putString("error",android.util.Log.getStackTraceString(error));
        }
        finish(code,result);
    }
}
