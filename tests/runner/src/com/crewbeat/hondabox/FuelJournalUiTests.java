package com.crewbeat.hondabox;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.io.*;
import java.lang.reflect.Field;
import java.util.*;

/** Emulator only. Exercise the real Car Info dialogs without writing to the owner's journal. */
public final class FuelJournalUiTests extends Instrumentation {
    private CarInfoActivity activity;
    private VehicleDataClient client;
    private int checks;
    private FuelJournalStore demo;
    private boolean previews;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        previews = args != null && "true".equals(args.getString("previews"));
        start();
    }
    private void check(boolean b, String name) {
        if (!b) throw new AssertionError(name);
        checks++;
    }
    private DuduSettingsUi style() {
        try {
            Field f = CarInfoActivity.class.getDeclaredField("style");
            f.setAccessible(true);
            return (DuduSettingsUi) f.get(activity);
        } catch (Exception e) { throw new AssertionError(e); }
    }
    private View find(String tag) {
        List<Dialog> windows = style().dialogs;
        View root = windows.isEmpty() ? activity.getWindow().getDecorView()
                : windows.get(windows.size()-1).getWindow().getDecorView();
        View child = root.findViewWithTag(tag);
        if (child == null) throw new AssertionError("Missing " + tag);
        return child;
    }
    private void ui(Runnable action) {
        Throwable[] failure = {null};
        runOnMainSync(() -> {
            try { action.run(); } catch(Throwable e) { failure[0] = e; }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
        waitForIdleSync();
    }
    private void tap(String tag) { ui(() -> check(find(tag).performClick(),tag)); }
    private void type(String tag, String value) { ui(() -> ((EditText)find(tag)).setText(value)); }
    private void select(int index) {
        ui(() -> {
            ListView list = (ListView) find("fuel-journal-list");
            check(list.performItemClick(list.getChildAt(index),index,index), "choose record");
        });
    }
    private void preview(String name) throws Exception {
        if (!previews) return;
        Thread.sleep(400);
        Bitmap image = getUiAutomation().takeScreenshot();
        File dir = new File(getTargetContext().getExternalFilesDir(null), "journal-preview");
        dir.mkdirs();
        try (FileOutputStream stream = new FileOutputStream(new File(dir, name + ".png"))) {
            image.compress(Bitmap.CompressFormat.PNG,100,stream);
        } finally { image.recycle(); }
    }
    private void open(String lang, String mode) {
        Context c = getTargetContext();
        ui(() -> { I18n.language(c,lang); ThemeSettings.mode(c,mode); });
        activity = (CarInfoActivity)startActivitySync(new Intent(c,CarInfoActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("widgetAction","analysis"));
        waitForIdleSync();
        ui(() -> check(find("fuel-journal-card").isClickable(), "journal card"));
    }
    private void checkStorage(Context target) {
        String scratch = "journal-test-" + UUID.randomUUID();
        Context isolated = new ContextWrapper(target) {
            @Override public SharedPreferences getSharedPreferences(String name, int mode) {
                if (!FuelJournalStore.NAME.equals(name)) throw new AssertionError("Unexpected preferences");
                return super.getSharedPreferences(scratch, mode);
            }
        };
        try {
            FuelJournalStore store = new FuelJournalStore(isolated, false, null);
            check(store.read().receipts.isEmpty(),"new journal starts empty");
            store.put(new FuelJournal.Entry("second", 200, true, 30.5, 450., 65.31, "₽", "АЗС \"Север\""));
            store.put(new FuelJournal.Entry("first", 100, true, 24.3, null, null, "", ""));
            FuelJournalStore reopened = new FuelJournalStore(isolated, false, null);
            FuelJournal snapshot = reopened.read();
            FuelJournal.Entry latest = snapshot.receipts.get(0);
            check(latest.station.equals("АЗС \"Север\"") && latest.price == 65.31 && latest.currency.equals("₽")
                    && latest.litres == 30.5 && latest.km == 450., "receipt stores decimals and Unicode");
            check(snapshot.receipts.get(1).price == null && snapshot.intervals.get(0).distance == null,
                    "missing fields survive reload");
            reopened.put(new FuelJournal.Entry("first", 100, true, 24.3, 145., null, "", ""));
            check(store.read().receipts.size()==2 && store.read().intervals.get(0).consumption==10,
                    "edit keeps id and recalculates");
            reopened.remove("second");
            check(store.read().receipts.size()==1 && store.read().intervals.isEmpty(),"delete persists");
        } finally {
            target.deleteSharedPreferences(scratch);
        }
    }
    private void awaitView(String tag) {
        long until = SystemClock.elapsedRealtime()+8000;
        while(SystemClock.elapsedRealtime()<until){
            boolean[] seen={false};
            ui(() -> {
                try { seen[0]=find(tag).isShown(); } catch(AssertionError loading) {}
            });
            if(seen[0])return;
            SystemClock.sleep(75);
        }
        throw new AssertionError("No view "+tag);
    }

    private void historyScreens(String suffix) throws Exception {
        tap("open-obd-history");
        awaitView("session-0");
        preview("sessions"+suffix);
        tap("session-0");
        awaitView("event-0");
        preview("timeline"+suffix);
        tap("obd-history-back");
        tap("obd-history-tab-1");
        ui(()->check(find("obd-history-tab-1").isSelected(),"polling issues tab"));
        tap("settings-backdrop");

        tap("obd-page-3");
        tap("open-fault-history");
        awaitView("fault-scan-1");
        preview("faults"+suffix);
        tap("fault-history-tab-1");
        ui(()->check(((ListView)find("fault-history-list")).getCount()==2,"filter clear attempt and verification"));
        awaitView("fault-scan-1");
        tap("fault-scan-1");
        awaitView("history-code-0");
        preview("fault-detail"+suffix);
        tap("fault-history-back");
        tap("settings-backdrop");

        tap("obd-page-9");
        awaitView("month-trip-0");
        preview("months"+suffix);
        String[] old={null};
        ui(()->old[0]=((TextView)find("month-name")).getText().toString());
        tap("month-previous");
        ui(()->check(!old[0].contentEquals(((TextView)find("month-name")).getText()),"previous month"));
        tap("month-next");
        tap("monthly-tab-1");
        preview("expenses"+suffix);
        ui(()->check(find("monthly-tab-1").isSelected(),"monthly expenses tab"));
        tap("obd-page-7");
    }

    private void exercise() throws Exception {
        double tank = client.calculatedFuel();
        check(demo.read().receipts.size()==4, "seeded receipts");
        check(Math.abs(demo.read().intervals.get(0).consumption-8)<.001,"initial actual consumption");
        tap("fuel-journal-card");
        ui(() -> check(find("fuel-journal-tab-1").isSelected(),"card opens actual consumption"));
        tap("fuel-journal-add");
        type("fuel-receipt-litres","0");
        tap("fuel-receipt-save");
        check(demo.read().receipts.size()==4,"reject zero litres");
        type("fuel-receipt-litres","11.5");
        type("fuel-receipt-station","Station 5");
        type("fuel-receipt-km","185000");
        tap("fuel-receipt-type-1");
        tap("fuel-receipt-save");
        check(demo.read().receipts.size()==5 && demo.read().intervals.size()==3,"add full");
        select(0);
        type("fuel-receipt-litres","20");
        tap("fuel-receipt-type-0");
        tap("fuel-receipt-save");
        FuelJournal changed = demo.read();
        check(changed.receipts.size()==5 && changed.intervals.size()==2 && changed.receipts.get(0).litres==20,"edit in place");
        select(0);
        tap("fuel-receipt-delete");
        check(demo.read().receipts.size()==5,"delete awaits confirmation");
        tap("settings-help-close");
        check(demo.read().receipts.size()==5,"cancel preserves receipt");
        tap("fuel-receipt-delete");
        tap("fuel-receipt-confirm");
        check(demo.read().receipts.size()==4,"confirmed single deletion");
        select(1);
        type("fuel-receipt-litres","20,1");
        tap("fuel-receipt-save");
        check(Math.abs(demo.read().intervals.get(0).consumption-9)<.001,"partial edit recomputes full interval");
        check(Math.abs(client.calculatedFuel()-tank)<.15,"journal edits preserve calculated tank");
        tap("settings-backdrop");
        ui(() -> activity.choosePage(0));
        ui(() -> ((OverviewCards)find("obd-overview-cards")).openRefuel(false));
        tap("fuel-journal-open");
        ui(() -> check(((ListView)find("fuel-journal-list")).getCount()==4,"same receipts in calculated tank"));
        tap("settings-backdrop");
        type("tank-dialog-litres","1");
        tap("tank-dialog-action-1");
        tap("fuel-receipt-save");
        check(demo.read().receipts.size()==5 && client.calculatedFuel()>tank+.8,"live top-up counted once");
        tap("settings-backdrop");
        ui(() -> ((OverviewCards)find("obd-overview-cards")).openRefuel(true));
        type("full-tank-litres","25.8");
        preview("live-full");
        tap("fuel-receipt-save");
        check(demo.read().receipts.size()==6 && client.calculatedFuel()>64.8,"live full counted once");
        check(client.tankCalibration().active, "full refill starts calibration");
    }
    @Override public void onStart() {
        Context c = getTargetContext();
        Bundle out = new Bundle();
        String lang=I18n.language(c),mode=ThemeSettings.mode(c);
        int code=Activity.RESULT_CANCELED;
        try {
            check(Build.HARDWARE.contains("ranchu") || Build.HARDWARE.contains("goldfish"),"emulator only");
            checkStorage(c);
            Map<String,?> saved = c.getSharedPreferences(FuelJournalStore.NAME,0).getAll();
            client=VehicleDataAccess.get(c);
            client.setDemo(true);
            client.setCalculatedOdometer(185000);
            demo=new FuelJournalStore(c,true,185000.);
            open("ru",ThemeSettings.NIGHT);
            historyScreens("-ru");
            preview("analysis-ru");
            tap("fuel-journal-open");
            preview("list-ru");
            tap("fuel-journal-tab-1");
            preview("intervals-ru");
            select(0);
            preview("breakdown-ru");
            tap("fuel-interval-back");
            tap("fuel-journal-tab-0");
            select(0);
            preview("editor-ru");
            tap("fuel-receipt-date");
            preview("calendar-ru");
            ui(() -> {
                android.graphics.Rect shown = new android.graphics.Rect();
                check(find("settings-calendar").getGlobalVisibleRect(shown)
                        && shown.height() >= 160 * activity.getResources().getDisplayMetrics().density,
                        "calendar has usable height above buttons");
            });
            tap("settings-picker-select");
            tap("fuel-receipt-time");
            preview("time-ru");
            ui(() -> {
                TimePicker clock = (TimePicker)find("settings-clock");
                clock.setHour(14);
                clock.setMinute(21);
            });
            tap("settings-picker-select");
            ui(() -> check("14:21".contentEquals(((TextView)find("fuel-receipt-time")).getText()),"select time"));
            ui(() -> check(find("fuel-receipt-save").isShown(),"calendar and clock return to editor"));
            ui(() -> {style().close(); activity.finish();});
            open("en",ThemeSettings.DAY);
            historyScreens("");
            preview("analysis");
            tap("fuel-journal-open");
            preview("list");
            tap("fuel-journal-tab-1");
            preview("intervals");
            select(0);
            ui(() -> check(((ListView)find("fuel-journal-list")).getCount()==3, "interval includes partial and boundaries"));
            preview("breakdown");
            tap("fuel-interval-back");
            tap("fuel-journal-tab-0");
            select(0);
            preview("editor");
            tap("settings-backdrop");
            tap("settings-backdrop");
            exercise();
            check(c.getSharedPreferences(FuelJournalStore.NAME,0).getAll().equals(saved),"demo isolated");
            out.putString("result","PASS "+checks+" dashboard history and fuel journal UI checks");
            code=Activity.RESULT_OK;
        } catch (Throwable t) {
            out.putString("error",android.util.Log.getStackTraceString(t));
        } finally {
            ui(() -> {
                if (activity!=null) { style().close();activity.finish(); }
                I18n.language(c,lang);ThemeSettings.mode(c,mode);
            });
            finish(code,out);
        }
    }
}
