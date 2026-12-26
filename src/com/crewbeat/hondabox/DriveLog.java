package com.crewbeat.hondabox;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import org.json.*;
import java.util.*;

/** The raw adapter trace stays in RAM. These stores contain summaries without device IDs or GPS. */
final class DriveLog implements HistorySink {
    private static DriveLog instance;
    static synchronized DriveLog get(Context c) {
        if (instance == null) instance = new DriveLog(c.getApplicationContext());
        return instance;
    }

    static final String SESSIONS = "obd-sessions-v1", SCANS = "fault-scans-v1";
    private final SharedPreferences sessions, scans;
    private JSONObject open;
    private String key;
    private long lastSave, lastSample, lastRunning;
    private boolean ready;
    private String lastWait;
    static final String[] INPUTS = {"rpm","speed","coolant","voltage","load","intake","throttle","maf","fuel_rate","runtime"};

    DriveLog(Context c) {
        sessions = c.getSharedPreferences(SESSIONS,0);
        scans = c.getSharedPreferences(SCANS,0);
    }

    static JSONObject object(Object... pairs) {
        JSONObject o = new JSONObject();
        try {
            for (int i=0;i<pairs.length;i+=2) o.put((String)pairs[i],pairs[i+1]);
        } catch (JSONException bad) { throw new IllegalArgumentException(bad); }
        return o;
    }

    private static void set(JSONObject o,String key,Object value) {
        try { o.put(key,value); } catch (JSONException bad) { throw new IllegalArgumentException(bad); }
    }

    // A fast verification scan can finish in the same millisecond as the pre-clear scan.
    private static long lastKey;
    private static synchronized String newKey() {
        lastKey=Math.max(lastKey+1,System.currentTimeMillis());
        return lastKey+"-"+UUID.randomUUID();
    }

    private static SharedPreferences.Editor append(SharedPreferences prefs,String id,JSONObject row,int limit) {
        SharedPreferences.Editor writer = prefs.edit();
        if (!prefs.contains(id)) {
            ArrayList<String> keys = new ArrayList<>(prefs.getAll().keySet());
            if (keys.size()>=limit) {
                Collections.sort(keys);
                for (int i=0;i<=keys.size()-limit;i++) writer.remove(keys.get(i));
            }
        }
        return writer.putString(id,row.toString());
    }

    private static List<JSONObject> rows(SharedPreferences prefs,String skip) {
        Map<String,?> all = prefs.getAll();
        ArrayList<String> keys = new ArrayList<>(all.keySet());
        keys.sort(Collections.reverseOrder());
        List<JSONObject> result = new ArrayList<>();
        for (String k:keys) {
            if (k.equals(skip)) continue;
            try {
                JSONObject o = new JSONObject((String)all.get(k));
                if (o.optLong("at")>0) result.add(o);
            } catch (JSONException | ClassCastException bad) { /* Skip a damaged row. */ }
        }
        return result;
    }

    List<JSONObject> scans() { return rows(scans,null); }
    synchronized List<JSONObject> sessions() {
        List<JSONObject> result = rows(sessions,key);
        if (open!=null) {
            try {
                JSONObject live = new JSONObject(open.toString());
                live.put("active",true);
                result.add(0,live);
            } catch (JSONException ignored) {}
        }
        return result;
    }

    @Override public synchronized void begin(String transport,boolean wake) {
        end("stop");
        key = newKey();
        open = object("at",System.currentTimeMillis(),"link",transport,"events",new JSONArray(),
                "issues",new JSONObject(),"wake",wake);
        lastSample=lastRunning=-1;
        ready=false;
        lastWait="";
        event(wake?"wake":"start","");
    }

    @Override public synchronized void end(String reason) {
        if (open==null) return;
        set(open,"end",reason);
        event(reason,"");
        open=null;
        key=null;
    }

    private void checkpoint() {
        lastSave=SystemClock.elapsedRealtime();
        set(open,"last",System.currentTimeMillis());
        append(sessions,key,open,30).apply();
    }

    private void increment(String counter) { set(open,counter,open.optLong(counter)+1); }

    @Override public synchronized void event(String kind,String detail) {
        if (open==null) return;
        switch(kind) {
            case "wait":
                if (lastWait.equals(detail)) return;
                lastWait=detail;
                ready=false;
                break;
            case "ready":
                if (ready) return;
                ready=true;
                lastWait="";
                break;
            case "attempt": increment("attempts"); break;
            case "live": increment("connections"); break;
            case "lost": increment("losses"); break;
        }
        long at=System.currentTimeMillis();
        if (!open.has(kind+"At")) set(open,kind+"At",at);
        JSONArray events=open.optJSONArray("events");
        // Keep the first startup sequence and the most recent transitions even in a retry loop.
        if (events.length()>=40) events.remove(8);
        events.put(object("at",at,"type",kind,"detail",detail));
        checkpoint();
    }

    @Override public synchronized void poll(long durationMs,boolean answered) {
        if (open==null) return;
        increment("polls");
        if (answered) {
            set(open,"totalMs",open.optLong("totalMs")+durationMs);
            set(open,"maxMs",Math.max(open.optLong("maxMs"),durationMs));
        } else increment("missed");
    }

    @Override public synchronized void problem(PollFailure failure) {
        if (open==null) return;
        JSONObject issues=open.optJSONObject("issues");
        set(issues,failure.request,object("at",failure.atMs,"attempts",failure.attempts,"error",failure.error.name()));
        if (failure.paused()) event("paused",failure.request);
    }

    @Override public synchronized void fuel(long now,long sampleAt,boolean running,double seconds,double measured,
                                              boolean baseline,boolean complete) {
        if (open==null) return;
        set(open,"seconds",open.optDouble("seconds",0)+Math.max(0,seconds));
        set(open,"measured",open.optDouble("measured",0)+Math.max(0,measured));
        set(open,"calibration",!baseline?"none":complete?"eligible":"gap");
        if (running) lastRunning=now;
        if (sampleAt>=0 && sampleAt!=lastSample) {
            if (lastSample>=0 && lastRunning>=lastSample && sampleAt>lastSample)
                set(open,"gapMs",Math.max(open.optLong("gapMs"),sampleAt-lastSample));
            lastSample=sampleAt;
            set(open,"fuelAt",System.currentTimeMillis()-Math.max(0,now-sampleAt));
        }
        if (sampleAt<0 && !running) lastSample=-1;
        if (running && lastSample>=0)
            set(open,"gapMs",Math.max(open.optLong("gapMs"),now-lastSample));
        if (now-lastSave>=15000) checkpoint();
    }

    @Override public boolean scan(String kind,List<FaultGroup> groups,Double km,Map<String,Reading> readings) {
        try {
            JSONObject record=scanRow(kind,System.currentTimeMillis(),groups,km,readings);
            // Commit before returning to the worker that may send a clear command.
            SharedPreferences.Editor e=append(scans,newKey(),record,200);
            if ("before".equals(kind)) return e.commit();
            e.apply();
            return true;
        } catch (RuntimeException error) { return false; }
    }

    static JSONObject scanRow(String kind,long at,List<FaultGroup> groups,Double km,Map<String,Reading> readings) {
        JSONArray codes=new JSONArray();
        JSONObject outcomes=new JSONObject(), samples=new JSONObject();
        for (FaultGroup group:groups) {
            set(outcomes,group.kind,group.outcome.name());
            for (FaultCode code:group.codes)
                codes.put(object("code",code.code,"ecu",code.ecu,"kind",group.kind,
                        "en",code.descriptionEn,"ru",code.descriptionRu));
        }
        for (String id:INPUTS) {
            Reading r=readings.get(id);
            if (r!=null&&Double.isFinite(r.value)) set(samples,id,object("v",r.value,"unit",r.unit));
        }
        return object("at",at,"kind",kind,"km",km,"codes",codes,"outcomes",outcomes,"samples",samples);
    }
}
