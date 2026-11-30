package com.crewbeat.hondabox.tests;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import com.crewbeat.hondabox.*;import com.crewbeat.vehicle.api.*;
/** Public build without either ignored provider directory must remain usable. */
public final class ObdMissingTests extends Instrumentation {
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){Bundle result=new Bundle();Activity a=null;int code=0;try{
  if(!Build.HARDWARE.contains("ranchu")&&!Build.HARDWARE.contains("goldfish"))throw new AssertionError("emulator required");Context c=getTargetContext();
  if(VehicleDataAccess.get(c).snapshot().problem!=VehicleDataClient.Problem.BACKEND_MISSING)throw new AssertionError("provider unexpectedly bundled");
  a=startActivitySync(new Intent(c,CarInfoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();final Activity screen=a;
  runOnMainSync(()->{View root=screen.findViewById(android.R.id.content);if(root.findViewWithTag("obd-setup").isEnabled()||root.findViewWithTag("obd-demo").isEnabled())throw new AssertionError("missing backend controls enabled");root.findViewWithTag("obd-page-2").performClick();if(root.findViewWithTag("civic-distance-value")==null){View fresh=screen.findViewById(android.R.id.content);if(fresh.findViewWithTag("civic-distance-value")==null)throw new AssertionError("OEM data unavailable");}});
  result.putString("result","PASS: optional backend absent; wrapper, disabled controls and OEM screen work");
 }catch(Throwable error){code=1;result.putString("error",android.util.Log.getStackTraceString(error));}finally{if(a!=null){final Activity screen=a;runOnMainSync(screen::finish);}}finish(code,result);}
}
