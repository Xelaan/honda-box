package com.crewbeat.hondabox.tests;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.crewbeat.hondabox.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Actual settings action and service lifecycle, restricted to a disposable emulator. */
public final class ServiceRestartTests extends Instrumentation {
    private SettingsActivity activity;private int checks;
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    private void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;}
    private void await(BooleanSupplier condition,String label){long end=SystemClock.uptimeMillis()+8000;while(!condition.getAsBoolean()&&SystemClock.uptimeMillis()<end)SystemClock.sleep(40);check(condition.getAsBoolean(),label);}
    private void restore(SharedPreferences p,Map<String,?> values){SharedPreferences.Editor e=p.edit().clear();for(Map.Entry<String,?> entry:values.entrySet()){Object v=entry.getValue();String k=entry.getKey();if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);else if(v instanceof String)e.putString(k,(String)v);else if(v instanceof Long)e.putLong(k,(Long)v);else if(v instanceof Integer)e.putInt(k,(Integer)v);}e.commit();}
    @Override public void onStart(){Bundle out=new Bundle();int code=0;Context c=getTargetContext();ProbeState state=ProbeState.INSTANCE;
        if(!Build.HARDWARE.contains("ranchu")&&!Build.HARDWARE.contains("goldfish")){out.putString("failure","Emulator only");finish(1,out);return;}
        SharedPreferences bg=c.getSharedPreferences("background",0),overlay=c.getSharedPreferences("overlay",0);Map<String,?> oldBg=new HashMap<>(bg.getAll()),oldOverlay=new HashMap<>(overlay.getAll());boolean wasRunning=state.overlaySnapshot().running;
        try{
            runOnMainSync(()->BackgroundSettings.stop(c));await(()->!state.overlaySnapshot().running,"service stops before the test");
            SharedPreferences.Editor quiet=overlay.edit();for(String key:new String[]{"volume","source","tracks","climate","climateStrip","carMenu","unknown","audioScreens"})quiet.putBoolean(key,false);quiet.commit();
            activity=(SettingsActivity)startActivitySync(new Intent(c,SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
            View root=activity.findViewById(android.R.id.content);View restart=root.findViewWithTag("settings-restart-service"),status=root.findViewWithTag("settings-service-status");
            check(restart instanceof ImageButton&&restart.isClickable(),"small restart icon is actionable");
            check(restart.getContentDescription().toString().equals(I18n.t(R.string.settings_restart_service)),"restart action has a localized accessible name");
            check(restart.getParent()==status.getParent()&&restart.getLeft()==status.getRight(),"restart follows status text directly");
            check(!state.overlaySnapshot().running,"showing settings does not start the service");
            boolean auto=BackgroundSettings.autoStart(c),recovery=BackgroundRecovery.enabled(c);
            runOnMainSync(restart::performClick);await(()->state.overlaySnapshot().running,"restart icon starts a stopped service");
            check(BackgroundSettings.wanted(c)&&!BackgroundSettings.paused(c),"explicit restart resumes service operation");
            long session=state.overlaySnapshot().sessionId;
            runOnMainSync(restart::performClick);await(()->state.overlaySnapshot().running&&state.overlaySnapshot().sessionId>session,"restart recreates a running service session");
            check(BackgroundSettings.autoStart(c)==auto&&BackgroundRecovery.enabled(c)==recovery,"restart preserves boot and recovery settings");
            check(!activity.isFinishing()&&ProbeApplication.foreground(),"settings remains open after restart");
            out.putString("result","PASS: "+checks+" real restart-icon and service-lifecycle checks");
        }catch(Throwable e){code=1;out.putString("failure",android.util.Log.getStackTraceString(e));}
        finally{if(activity!=null)runOnMainSync(()->activity.finish());runOnMainSync(()->BackgroundSettings.stop(c));long end=SystemClock.uptimeMillis()+4000;while(state.overlaySnapshot().running&&SystemClock.uptimeMillis()<end)SystemClock.sleep(40);restore(overlay,oldOverlay);restore(bg,oldBg);if(wasRunning)runOnMainSync(()->BackgroundSettings.open(c));else BackgroundRecovery.schedule(c);}
        finish(code,out);
    }
}
