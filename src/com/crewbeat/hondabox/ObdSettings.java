package com.crewbeat.hondabox;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** Shared settings controls. All adapter operations go through the replaceable client. */
final class ObdSettings {
 static final int REQUEST=741;
 private final Activity activity;private final DuduSettingsUi ui;private final VehicleDataClient client;
 private final Handler handler=new Handler(Looper.getMainLooper());private boolean closed;private String lastDevices="";
 private TextView status,diagnostic;private LinearLayout devices;private Button scan,disconnect;
 private final Runnable tick=new Runnable(){public void run(){if(closed)return;render();handler.postDelayed(this,700);}};
 ObdSettings(Activity activity){this.activity=activity;ui=new DuduSettingsUi(activity);client=VehicleDataAccess.get(activity);}
 private String t(int id){return I18n.t(id);}
 private boolean modern(){return Build.VERSION.SDK_INT>=31;}
 private String[] requiredPermissions(){List<String> permissions=new ArrayList<>();if(modern()){permissions.add(Manifest.permission.BLUETOOTH_CONNECT);permissions.add(Manifest.permission.BLUETOOTH_SCAN);}if(!modern()||activity.getApplicationInfo().targetSdkVersion<31)permissions.add(Manifest.permission.ACCESS_FINE_LOCATION);return permissions.toArray(new String[0]);}
 private boolean scanPermission(){return modern()?activity.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED&&activity.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED&&(activity.getApplicationInfo().targetSdkVersion>=31||activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED):activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
 View controls(){
  LinearLayout box=ui.column();box.setTag("obd-settings-controls");ui.add(box,ui.heading(t(R.string.obd_connection_types),t(R.string.obd_connection_help)));
  status=ui.text("",17,ui.muted);status.setTag("obd-settings-status");ui.add(box,status);
  diagnostic=ui.text("",13,ui.muted);diagnostic.setTag("obd-diagnostic-detail");diagnostic.setTextIsSelectable(true);ui.add(box,diagnostic);
  LinearLayout actions=ui.row();scan=ui.button(t(R.string.obd_scan_ble),false,()->{if(!scanPermission()){activity.requestPermissions(requiredPermissions(),REQUEST);return;}if(client.discovering())client.stopDiscovery();else client.startDiscovery();render();});scan.setTag("obd-scan");disconnect=ui.button(t(R.string.obd_disconnect),true,()->{client.disconnect();render();});disconnect.setTag("obd-settings-disconnect");actions.addView(scan,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-2,1);right.leftMargin=ui.dp(12);actions.addView(disconnect,right);ui.add(box,actions);
  devices=ui.column();devices.setTag("obd-device-list");ui.add(box,devices);
  Button system=ui.button(t(R.string.obd_bluetooth_settings),false,()->{try{activity.startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));}catch(RuntimeException e){Toast.makeText(activity,t(R.string.obd_no_bluetooth),Toast.LENGTH_LONG).show();}});system.setTag("obd-system-bluetooth");
  Button info=ui.button(t(R.string.obd_open_car_info),false,()->activity.startActivity(new Intent(activity,CarInfoActivity.class)));info.setTag("obd-open-car-info");LinearLayout links=ui.row();links.addView(system,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams infoParams=new LinearLayout.LayoutParams(0,-2,1);infoParams.leftMargin=ui.dp(12);links.addView(info,infoParams);ui.add(box,links);
  Button cu2=ui.button(I18n.t(R.string.obd_fuel_cu2_title),false,()->activity.startActivity(new Intent(activity,ObdFuelTestsActivity.class).putExtra("accordCu2",true)));
  cu2.setTag("obd-cu2-tests");ui.add(box,cu2);
  Button directFuel=ui.button(I18n.language(activity).equals("ru")?"Тесты топлива · 01 2F / 22 2623":"Fuel tests · 01 2F / 22 2623",false,()->activity.startActivity(new Intent(activity,ObdFuelTestsActivity.class).putExtra("directFuelOnly",true)));directFuel.setTag("obd-direct-fuel-test");ui.add(box,directFuel);
  Button export=ui.button(t(R.string.obd_export_log),false,()->{if(activity instanceof SettingsActivity)((SettingsActivity)activity).exportObdLog();});export.setTag("obd-export-log");ui.add(box,export);
  android.content.res.ColorStateList colors=new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{ui.muted,ui.text});scan.setTextColor(colors);disconnect.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{ui.muted,ui.accentText}));
  client.setAwake(BackgroundRecovery.awake(activity));client.setScreenActive(true);handler.post(tick);return box;
 }
 private String resource(String key){int id=activity.getResources().getIdentifier("obd_"+key,"string",activity.getPackageName());return id==0?key:t(id);}
 private void render(){
  if(closed||status==null)return;VehicleDataClient.Snapshot s=client.snapshot();boolean available=s.problem!=VehicleDataClient.Problem.BACKEND_MISSING;
  status.setText(s.demo?t(R.string.obd_demo_banner):resource("state_"+s.phase.name().toLowerCase(Locale.US))+(s.deviceName.isEmpty()?"":" · "+s.deviceName)+(s.problem==VehicleDataClient.Problem.NONE?"":"\n"+resource("error_"+s.problem.name().toLowerCase(Locale.US))));
  String error=client.diagnostics().lastError;diagnostic.setText(error);diagnostic.setVisibility(s.problem!=VehicleDataClient.Problem.NONE&&!error.isEmpty()?View.VISIBLE:View.GONE);
  scan.setEnabled(available);boolean canDisconnect=s.enabled||s.demo;if(disconnect.isEnabled()!=canDisconnect){disconnect.setEnabled(canDisconnect);disconnect.setBackground(ui.ripple(canDisconnect?ui.accent:ui.control,28));}scan.setText(t(!scanPermission()?R.string.obd_grant_bluetooth:client.discovering()?R.string.obd_stop_scan:R.string.obd_scan_ble));
  List<VehicleDataClient.Device> all=available?client.pairedDevices():Collections.emptyList();String selected=client.selectedDeviceId(),signature=selected+"|"+available+"|"+client.discovering();for(VehicleDataClient.Device d:all)signature+="|"+d.id+":"+d.name;
  if(signature.equals(lastDevices))return;lastDevices=signature;devices.removeAllViews();
  if(all.isEmpty()){ui.add(devices,ui.text(t(R.string.obd_no_devices),17,ui.muted));return;}
  for(VehicleDataClient.Device d:all){View choice=ui.choiceRow("obd-device-"+d.id,d.name+" · "+d.transport,d.id.equals(selected),null,()->{client.connect(d.id,false);render();});ui.add(devices,choice);}
 }
 void permissionResult(){lastDevices="";render();}
 void close(){closed=true;handler.removeCallbacks(tick);client.stopDiscovery();client.setScreenActive(false);}
}
