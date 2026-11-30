package com.crewbeat.hondabox.tests;
import android.app.*;import android.content.*;import android.os.*;import android.graphics.drawable.*;import com.crewbeat.hondabox.*;
/** Cross-package launcher opens settings without starting vehicle services. */
public final class SettingsLauncherTests extends Instrumentation {
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    @Override public void onStart(){Bundle out=new Bundle();int code=0;Activity opened=null;
        try{if(!Build.HARDWARE.contains("ranchu")&&!Build.HARDWARE.contains("goldfish"))throw new AssertionError("Emulator only");Context c=getTargetContext();
            boolean running=ProbeState.INSTANCE.overlaySnapshot().running,wanted=BackgroundSettings.wanted(c),paused=BackgroundSettings.paused(c);
            Intent intent=c.getPackageManager().getLaunchIntentForPackage("com.crewbeat.hondabox.settings");if(intent==null)throw new AssertionError("Settings launcher not installed");
            Drawable icon=c.getPackageManager().getApplicationIcon("com.crewbeat.hondabox.settings");if(Build.VERSION.SDK_INT>=26&&!(icon instanceof AdaptiveIconDrawable))throw new AssertionError("Adaptive custom icon missing");
            ActivityMonitor home=addMonitor(MainActivity.class.getName(),null,false),settings=addMonitor(SettingsActivity.class.getName(),null,false);
            c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));opened=waitForMonitorWithTimeout(settings,8000);if(!(opened instanceof SettingsActivity))throw new AssertionError("Launcher did not open Settings");waitForIdleSync();
            if(home.getHits()!=0)throw new AssertionError("Launcher opened the main screen");if(opened.findViewById(android.R.id.content).findViewWithTag("settings-category-display")==null)throw new AssertionError("Settings UI not visible");
            if(ProbeState.INSTANCE.overlaySnapshot().running!=running||BackgroundSettings.wanted(c)!=wanted||BackgroundSettings.paused(c)!=paused)throw new AssertionError("Launcher changed service state");
            removeMonitor(home);removeMonitor(settings);out.putString("result","PASS: dedicated launcher, adaptive icon, direct Settings navigation and unchanged service state");
        }catch(Throwable e){code=1;out.putString("failure",android.util.Log.getStackTraceString(e));}
        finally{if(opened!=null){Activity activity=opened;runOnMainSync(activity::finish);}}finish(code,out);
    }
}
