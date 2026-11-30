package com.crewbeat.hondabox.tests;
import android.app.*;import android.content.*;import android.os.*;import com.crewbeat.hondabox.*;
/** Keeps the production Car Info screen open with an explicit DEMO banner. Emulator only. */
public final class ObdPreview extends Instrumentation {
 private Bundle args;
 @Override public void onCreate(Bundle b){super.onCreate(b);args=b==null?new Bundle():b;start();}
 @Override public void onStart(){if(!Build.HARDWARE.contains("ranchu")&&!Build.HARDWARE.contains("goldfish")){finish(1,new Bundle());return;}Context c=getTargetContext();runOnMainSync(()->{I18n.language(c,"en");ThemeSettings.mode(c,ThemeSettings.DAY);VehicleDataAccess.get(c).setDemo(true);});Activity screen=startActivitySync(new Intent(c,CarInfoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();if(args.containsKey("page")){int page=Integer.parseInt(args.getString("page","0"));runOnMainSync(()->{android.view.View view=screen.findViewById(android.R.id.content).findViewWithTag("obd-page-"+page);if(view!=null)view.performClick();});}Bundle r=new Bundle();r.putString("preview","Car Info is open with simulated OBD readings");sendStatus(0,r);}
}
