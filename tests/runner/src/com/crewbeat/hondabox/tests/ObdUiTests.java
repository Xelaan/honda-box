package com.crewbeat.hondabox.tests;
import android.app.*;import android.content.*;import android.os.*;import android.graphics.*;import android.view.*;import android.widget.*;import com.crewbeat.hondabox.*;import com.crewbeat.vehicle.api.*;import java.io.*;

/** Disposable emulator only. Exercises the production wrapper/UI with explicitly simulated readings. */
public final class ObdUiTests extends Instrumentation {
 int count;Activity activity;
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 void check(boolean ok,String message){count++;if(!ok)throw new AssertionError(message);}
 View tagged(String name){return activity.findViewById(android.R.id.content).findViewWithTag(name);}
 String text(String name){return ((TextView)tagged(name)).getText().toString();}
 void click(String name){runOnMainSync(()->tagged(name).performClick());waitForIdleSync();}
 void screen(String name)throws Exception {Thread.sleep(350);Bitmap image=getUiAutomation().takeScreenshot();File dir=new File(getTargetContext().getExternalFilesDir(null),"obd-preview");dir.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}image.recycle();}
 @Override public void onStart(){
  Bundle result=new Bundle();Context c=getTargetContext();String oldLanguage=I18n.language(c),oldTheme=ThemeSettings.mode(c);VehicleDataClient client=VehicleDataAccess.get(c);
  try{
   check(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"),"emulator required");
   for(String language:new String[]{"en","ru"})for(String theme:new String[]{ThemeSettings.DAY,ThemeSettings.NIGHT}){
    runOnMainSync(()->{I18n.language(c,language);ThemeSettings.mode(c,theme);client.setDemo(true);});
    activity=startActivitySync(new Intent(c,CarInfoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();Thread.sleep(600);
    check(client.snapshot().demo,"simulation selected");check(client.snapshot().phase==VehicleDataClient.Phase.LIVE,"resumed screen owns live session");check(tagged("obd-demo").isSelected(),"demo control visibly active");check(text("obd-value-coolant").contains("88"),"coolant rendered");check(text("obd-value-atf").contains("72"),"transmission rendered");
    runOnMainSync(()->{for(String id:new String[]{"coolant","rpm","voltage","fuel","speed","runtime","atf","odometer"}){Rect r=new Rect();View v=tagged("obd-value-"+id);check(v!=null&&v.getGlobalVisibleRect(r)&&r.width()>0&&r.height()>0,"visible metric "+id);}});
    runOnMainSync(()->{for(int section=0;section<6;section++){Rect r=new Rect();View v=tagged("obd-page-"+section);check(v.getGlobalVisibleRect(r)&&r.height()==v.getHeight(),"fully visible section "+section);}});
    screen(language+"-"+theme+"-overview");click("obd-page-1");check(text("obd-value-vtec").equals(language.equals("ru")?"Выкл.":"Off"),"zero VTEC means off");check(text("obd-value-misfire1").equals("0"),"zero misfire displayed");screen(language+"-"+theme+"-engine");click("obd-page-3");click("obd-fault-read");check(tagged("obd-fault-stored-P0301")!=null,"stored demo code rendered");check(tagged("obd-fault-pending-P0171")!=null,"pending demo code rendered");check(!client.faults().reading&&client.faults().groups.size()==3,"three code categories");screen(language+"-"+theme+"-faults");click("obd-page-4");check(tagged("obd-sensor-list")!=null,"all sensors list");screen(language+"-"+theme+"-sensors");click("obd-page-5");check(tagged("obd-calculated-list")!=null,"separate calculated list");check(client.calculated().size()==59,"calculated metric catalogue");screen(language+"-"+theme+"-calculated");
    click("obd-page-2");check(tagged("civic-distance-value")!=null,"OEM data preserved");click("obd-page-0");click("obd-disconnect");check(!client.snapshot().demo&&!client.snapshot().enabled,"manual disconnect");check(client.snapshot().readings.isEmpty(),"demo never masquerades as old real readings");check(client.faults().groups.isEmpty(),"demo fault codes discarded");
    runOnMainSync(()->activity.finish());waitForIdleSync();check(client.snapshot().phase==VehicleDataClient.Phase.OFF,"no connection after closing");
   }
   // Real setup on an emulator with no external adapter: no synthetic ECU or FYT service involved.
   runOnMainSync(()->{I18n.language(c,"en");ThemeSettings.mode(c,ThemeSettings.DAY);});activity=startActivitySync(new Intent(c,CarInfoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
   check(text("obd-value-rpm").equals("—"),"missing values not zero");screen("disconnected");
   runOnMainSync(()->{ProbeState.INSTANCE.newSession();ProbeState.INSTANCE.event(1000,new int[]{15729093},null,null);tagged("obd-page-2").performClick();});waitForIdleSync();
   check(CarInfoActivity.civicDistance(ProbeState.INSTANCE.snapshot())==null,"Civic missing distance unknown");
   runOnMainSync(()->ProbeState.INSTANCE.event(98,new int[]{123456},null,null));Thread.sleep(600);
   check(text("civic-distance-value").replaceAll("[^0-9]","").equals("123456"),"Civic distance text preserved");
   runOnMainSync(()->ProbeState.INSTANCE.event(98,new int[]{123457},null,null));Thread.sleep(600);
   check(text("civic-distance-value").replaceAll("[^0-9]","").equals("123457"),"Civic distance refreshed");
   runOnMainSync(()->ProbeState.INSTANCE.newSession());
   result.putString("result","PASS: "+count+" OBD UI/wrapper checks");finish(0,result);
  }catch(Throwable error){result.putString("error",android.util.Log.getStackTraceString(error));finish(1,result);}
  finally{runOnMainSync(()->{client.setDemo(false);client.setScreenActive(false);I18n.language(c,oldLanguage);ThemeSettings.mode(c,oldTheme);if(activity!=null)activity.finish();});}
 }
}
