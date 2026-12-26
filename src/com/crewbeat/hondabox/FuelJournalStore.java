package com.crewbeat.hondabox;

import android.content.Context;
import android.content.SharedPreferences;
import com.crewbeat.hondabox.FuelJournal.Entry;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.*;

/** One car-wide preference file, included in the existing settings backup across adapter changes. */
final class FuelJournalStore {
    static final String NAME = "fuel-journal-v1";
    private static final Map<String, Entry> demoRows = new LinkedHashMap<>();
    private static boolean seeded;
    private final SharedPreferences prefs;

    FuelJournalStore(Context context, boolean demo, Double odometer) {
        prefs = demo ? null : context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
        if (demo && !seeded) {
            seeded = true;
            double km = odometer != null && odometer >= 1200 ? Math.floor(odometer) : 185000;
            long now = System.currentTimeMillis(), day = 86400000L;
            put(new Entry("demo-1", now-28*day, true, 40.3, km-1120, 61.8, "₽", "АЗС 12"));
            put(new Entry("demo-2", now-17*day, true, 43.2, km-640, 62.0, "₽", "АЗС 12"));
            put(new Entry("demo-3", now-9*day, false, 15.0, km-370, 62.4, "₽", ""));
            put(new Entry("demo-4", now-2*day, true, 25.8, km-130, 62.4, "₽", "АЗС 24"));
        }
    }

    FuelJournal read() {
        if (prefs == null) return new FuelJournal(demoRows.values());
        ArrayList<Entry> rows = new ArrayList<>();
        for (Map.Entry<String, ?> item : prefs.getAll().entrySet()) {
            rows.add(decode(item.getKey(), item.getValue()));
        }
        return new FuelJournal(rows);
    }

    static Entry decode(String id, Object value) {
        try {
            JSONObject j = new JSONObject((String)value);
            return new Entry(id, j.getLong("at"), j.getBoolean("full"), j.getDouble("litres"),
                    j.isNull("km") ? null : j.getDouble("km"), j.isNull("price") ? null : j.getDouble("price"),
                    j.getString("currency"), j.getString("station"));
        } catch (JSONException | ClassCastException ex) {
            throw new IllegalArgumentException("Invalid fuel record", ex);
        }
    }

    void put(Entry e) {
        if (prefs == null) {
            demoRows.put(e.id, e);
            return;
        }
        try {
            JSONObject j = new JSONObject().put("at", e.at).put("full", e.full).put("litres", e.litres)
                    .put("km", e.km).put("price", e.price).put("currency", e.currency).put("station", e.station);
            prefs.edit().putString(e.id, j.toString()).apply();
        } catch (JSONException ex) {
            throw new IllegalArgumentException("Invalid fuel record", ex);
        }
    }

    void remove(String id) {
        if (prefs == null) demoRows.remove(id);
        else prefs.edit().remove(id).apply();
    }
}
