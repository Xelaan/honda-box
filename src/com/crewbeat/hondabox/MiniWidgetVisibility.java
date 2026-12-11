package com.crewbeat.hondabox;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.KeyguardManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.Toast;

/** Foreground detection runs on the widget reader thread only when filtering is active.
 * Keep just the current foreground component in memory, never an app history. */
final class MiniWidgetVisibility {
    private static final long INITIAL_WINDOW=30*60_000L;
    private final Context context;
    private long since,homeExpiry;
    private String foreground,activity,home;
    MiniWidgetVisibility(Context c){context=c;}

    static boolean hasAccess(Context c){
        try{
            AppOpsManager ops=c.getSystemService(AppOpsManager.class);
            return ops!=null&&ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),c.getPackageName())==AppOpsManager.MODE_ALLOWED;
        }catch(RuntimeException unavailable){return false;}
    }
    static void openUsageSettings(Activity a){
        try{
            a.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,Uri.parse("package:"+a.getPackageName())));
        }catch(ActivityNotFoundException|SecurityException missing){
            try{a.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}
            catch(ActivityNotFoundException|SecurityException e){Toast.makeText(a,I18n.t(R.string.mini_usage_unavailable),Toast.LENGTH_LONG).show();}
        }
    }
    static Intent homeIntent(){return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);}
    static String defaultHome(Context c){
        try{
            ResolveInfo ri=c.getPackageManager().resolveActivity(homeIntent(),android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if(ri==null||ri.activityInfo==null||"android".equals(ri.activityInfo.packageName))return null;
            return ri.activityInfo.packageName;
        }catch(RuntimeException unavailable){return null;}
    }
    private void clear(){since=0;foreground=null;activity=null;}
    private boolean unavailable(){clear();return false;}
    boolean allows(MiniWidget w){
        if(w.scope==MiniWidget.ALL)return true;
        try{
            if(!hasAccess(context)||!context.getSystemService(PowerManager.class).isInteractive()
                    ||context.getSystemService(KeyguardManager.class).isKeyguardLocked())return unavailable();
            long now=System.currentTimeMillis();
            if(now<since||now-since>INITIAL_WINDOW)clear();
            // Replay a short overlap to pick up events delivered late by the system.
            UsageEvents events=context.getSystemService(UsageStatsManager.class)
                    .queryEvents(since==0?now-INITIAL_WINDOW:since-2000,now);
            if(events==null)return unavailable();
            since=now;
            UsageEvents.Event event=new UsageEvents.Event();
            while(events.getNextEvent(event)){
                int type=event.getEventType();
                // MOVE_TO_FOREGROUND/BACKGROUND have the same values on Android 7–9.
                if(type==UsageEvents.Event.ACTIVITY_RESUMED){
                    foreground=event.getPackageName();activity=event.getClassName();
                }else if(type==UsageEvents.Event.ACTIVITY_PAUSED||type==UsageEvents.Event.ACTIVITY_STOPPED){
                    if(foreground!=null&&foreground.equals(event.getPackageName())
                            &&(activity==null||activity.equals(event.getClassName())))foreground=activity=null;
                }else if(type==UsageEvents.Event.DEVICE_SHUTDOWN||type==UsageEvents.Event.DEVICE_STARTUP
                        ||type==UsageEvents.Event.SCREEN_NON_INTERACTIVE)foreground=activity=null;
            }
            if(foreground==null)return false;
            if(w.scope==MiniWidget.SELECTED)return w.apps.contains(foreground);
            if(w.scope!=MiniWidget.HOME)return false;
            long elapsed=SystemClock.elapsedRealtime();
            if(elapsed>=homeExpiry){home=defaultHome(context);homeExpiry=elapsed+15_000;}
            return foreground.equals(home);
        }catch(RuntimeException unavailable){return unavailable();}
    }
}
