package com.crewbeat.hondabox.tests;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import android.graphics.*;import com.crewbeat.hondabox.*;import com.crewbeat.vehicle.api.*;import java.io.*;

/** Uses the real settings navigation/window components. Never connects to a device. */
public final class ObdSettingsTests extends Instrumentation {
 int checks;Activity activity;View content;void check(boolean ok,String m){checks++;if(!ok)throw new AssertionError(m);}
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 void screenshot(String name)throws Exception{File dir=new File(getTargetContext().getExternalFilesDir(null),"obd-preview");dir.mkdirs();Bitmap bitmap=getUiAutomation().takeScreenshot();try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){bitmap.compress(Bitmap.CompressFormat.PNG,100,out);}bitmap.recycle();}
 @Override public void onStart(){int code=0;Bundle result=new Bundle();Context c=getTargetContext();String language=I18n.language(c),theme=ThemeSettings.mode(c);VehicleDataClient client=VehicleDataAccess.get(c);boolean enhanced=client.snapshot().enhanced;VehicleDataClient.VehicleProfile originalProfile=client.profile();try{
  check(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"),"emulator only");runOnMainSync(()->{client.disconnect();client.stopDiscovery();});
  for(String lang:new String[]{"en","ru"})for(String mode:new String[]{ThemeSettings.DAY,ThemeSettings.NIGHT}){
   runOnMainSync(()->{I18n.language(c,lang);ThemeSettings.mode(c,mode);});activity=startActivitySync(new Intent(c,SettingsActivity.class).putExtra("settingsCategory",3).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();
   runOnMainSync(()->{View tile=activity.findViewById(android.R.id.content).findViewWithTag("settings-open-obd");check(tile!=null,"Vehicle OBD card");tile.performClick();});waitForIdleSync();Thread.sleep(300);
   final Activity a=activity;runOnMainSync(()->{try{java.lang.reflect.Field f=SettingsActivity.class.getDeclaredField("detail");f.setAccessible(true);Dialog dialog=(Dialog)f.get(a);check(dialog!=null&&dialog.isShowing(),"shared detail dialog");content=dialog.findViewById(android.R.id.content);
    check(content.findViewWithTag("obd-honda-enabled")==null,"retired Honda polling toggle stays hidden");
    check(content.findViewWithTag("obd-scan") instanceof Button,"BLE search button");
    check(content.findViewWithTag("obd-system-bluetooth") instanceof Button,"system pairing button");
    check(content.findViewWithTag("obd-device-list")!=null,"shared device list");
    check(content.findViewWithTag("obd-cu2-tests") instanceof Button,"CU2 tests shortcut");
    Button fuel=content.findViewWithTag("obd-direct-fuel-test");
    check(fuel!=null&&fuel.getText().toString().equals(I18n.t(R.string.obd_fuel_check_title)),"localized fuel check shortcut");
    check(client.snapshot().enhanced==enhanced,"opening settings leaves polling mode unchanged");
    check(!client.snapshot().enabled,"settings do not enable connection by themselves");check(!client.discovering(),"opening settings does not scan");}catch(ReflectiveOperationException e){throw new RuntimeException(e);}});
   screenshot("settings-"+lang+"-"+mode);
   runOnMainSync(()->{try{java.lang.reflect.Field f=SettingsActivity.class.getDeclaredField("detail");f.setAccessible(true);((Dialog)f.get(activity)).dismiss();activity.findViewById(android.R.id.content).findViewWithTag("settings-open-obd-calculation").performClick();Dialog profileDialog=(Dialog)f.get(activity);View body=profileDialog.findViewById(android.R.id.content);body.findViewWithTag("obd-profile-fuel-petrol").performClick();((EditText)body.findViewWithTag("obd-profile-engine")).setText("2.4");((EditText)body.findViewWithTag("obd-profile-mass")).setText("1500");((EditText)body.findViewWithTag("obd-profile-tank")).setText("65");((EditText)body.findViewWithTag("obd-profile-price")).setText("2");((EditText)body.findViewWithTag("obd-profile-currency")).setText("RUB");body.findViewWithTag("obd-profile-save").performClick();check(client.profile().fuel.equals("petrol")&&client.profile().engineLitres==2.4&&client.profile().massKg==1500&&client.profile().tankLitres==65&&client.profile().pricePerLitre==2,"calculation inputs saved through wrapper");client.configureProfile(originalProfile);}catch(ReflectiveOperationException e){throw new RuntimeException(e);}});waitForIdleSync();
   runOnMainSync(()->activity.finish());waitForIdleSync();check(!client.discovering(),"closing settings cancels discovery");
  }
  result.putString("result","PASS: "+checks+" OBD settings checks");
 }catch(Throwable error){code=1;result.putString("error",android.util.Log.getStackTraceString(error));}finally{runOnMainSync(()->{client.stopDiscovery();client.disconnect();client.configureProfile(originalProfile);I18n.language(c,language);ThemeSettings.mode(c,theme);if(activity!=null)activity.finish();});}finish(code,result);}
}
