package com.crewbeat.hondabox.tests;
import android.app.*;import android.content.*;import android.os.*;import com.crewbeat.hondabox.*;
/** Leaves the real app open for hands-on review on a disposable widescreen emulator. */
public final class SettingsPreview extends Instrumentation {
 private Bundle args;
 @Override public void onCreate(Bundle b){super.onCreate(b);args=b==null?new Bundle():b;start();}
 @Override public void onStart(){
  if(!Build.HARDWARE.contains("ranchu")&&!Build.HARDWARE.contains("goldfish")){finish(1,new Bundle());return;}
  Context c=getTargetContext();runOnMainSync(()->{BackgroundSettings.stop(c);I18n.language(c,args.getString("language","en"));ThemeSettings.mode(c,args.getString("theme",ThemeSettings.DAY));});
  if(args.containsKey("obdState")){try{com.crewbeat.vehicle.api.VehicleDataClient real=VehicleDataAccess.get(c);String phase=args.getString("obdState"),name=args.getString("obdName","OBDLink LX");java.lang.reflect.Field field=VehicleDataAccess.class.getDeclaredField("client");field.setAccessible(true);field.set(null,java.lang.reflect.Proxy.newProxyInstance(real.getClass().getClassLoader(),new Class[]{com.crewbeat.vehicle.api.VehicleDataClient.class},(proxy,method,values)->{if(method.getName().equals("selectedDeviceId"))return "classic:00:11:22:33:44:55";if(method.getName().equals("snapshot"))return new com.crewbeat.vehicle.api.VehicleDataClient.Snapshot(com.crewbeat.vehicle.api.VehicleDataClient.Phase.valueOf(phase),com.crewbeat.vehicle.api.VehicleDataClient.Problem.NONE,name,"",java.util.Collections.emptyMap(),true,false,false);return method.invoke(real,values);}));}catch(Exception ex){throw new RuntimeException(ex);}}
  Activity a=startActivitySync(new Intent(c,SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
  if(args.containsKey("category"))runOnMainSync(()->{if(args.containsKey("detail"))SettingsTestNavigation.open(a,args.getString("category"),args.getString("detail"));else a.findViewById(android.R.id.content).findViewWithTag("settings-category-"+args.getString("category")).performClick();});
  Bundle result=new Bundle();result.putString("preview","Honda Box settings are open for interactive review");sendStatus(0,result);
 }
}
