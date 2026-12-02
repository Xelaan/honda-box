package com.crewbeat.hondabox;
import android.content.Context;
final class OverviewAlerts {
 static boolean enabled(Context c,String key){return c.getSharedPreferences("overview-alerts",0).getBoolean(key,true);}
 static void set(Context c,String key,boolean value){c.getSharedPreferences("overview-alerts",0).edit().putBoolean(key,value).apply();}
}
