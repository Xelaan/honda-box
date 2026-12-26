package com.crewbeat.hondabox;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.os.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Disposable emulator only. Exercise ACC broadcasts, the real service and the Android Bluetooth stack. */
public final class ObdWakeTests extends Instrumentation {
    private Context context;
    private BluetoothAdapter radio;
    private VehicleDataClient client;
    private int checks;
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    private void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message+" ("+client.snapshot().phase+", "+client.snapshot().problem+
                ", attempts="+attempts()+")");
        checks++;
    }
    private void await(BooleanSupplier condition,String message){await(condition,message,8000);}
    private void await(BooleanSupplier condition,String message,long timeout){
        long end=SystemClock.uptimeMillis()+timeout;
        while(!condition.getAsBoolean()&&SystemClock.uptimeMillis()<end)SystemClock.sleep(50);
        check(condition.getAsBoolean(),message);
    }
    private int attempts(){return client.diagnostics().connectionAttempts;}
    private void bluetooth(boolean on)throws IOException{
        if(radio.getState()==(on?BluetoothAdapter.STATE_ON:BluetoothAdapter.STATE_OFF))return;
        // Allow the emulator Bluetooth service to finish the previous transition before reversing it.
        SystemClock.sleep(600);
        try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(
                getUiAutomation().executeShellCommand("cmd bluetooth_manager "+(on?"enable":"disable")))){
            while(in.read()!=-1){}
        }
        await(()->radio.getState()==(on?BluetoothAdapter.STATE_ON:BluetoothAdapter.STATE_OFF),"Bluetooth state "+on,20000);
    }
    private void acc(boolean on){
        context.sendBroadcast(new Intent(on?BackgroundRecovery.ACC_ON:BackgroundRecovery.ACC_OFF)
                .setPackage(context.getPackageName()).addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY));
        await(()->BackgroundRecovery.awake(context)==on,"ACC event delivered");
    }
    private void waiting(){
        await(()->client.snapshot().phase==Phase.UNAVAILABLE&&client.snapshot().problem==Problem.BLUETOOTH_OFF,
                "OBD waiting for Bluetooth");
    }
    private void returnFromParking(String transport)throws IOException{
        acc(false);
        await(()->client.snapshot().phase==Phase.PAUSED,"ACC off pauses OBD");
        int before=attempts();
        bluetooth(false);
        String id=transport+":02:00:00:00:00:42";
        if(!client.selectedDeviceId().equals(id))client.connect(id,false);
        acc(true);
        waiting();
        await(MiniWidgetOverlay::isShowing,"widget visible before Bluetooth");
        check(!ProbeApplication.foreground()&&attempts()==before,"no UI or attempts with radio off");
        bluetooth(true);
        await(()->attempts()>before,transport+" starts in background after delayed Bluetooth");
        check(!ProbeApplication.foreground(),"no activity opened");
        acc(false);
        await(()->client.snapshot().phase==Phase.PAUSED,"ACC off cancels the attempt");
        org.json.JSONObject row=DriveLog.get(context).sessions().get(0);
        check(row.optBoolean("wake")&&row.has("waitAt")&&row.has("readyAt")&&row.has("attemptAt")&&
                row.optString("end").equals("sleep")&&transport.equalsIgnoreCase(row.optString("link")),
                transport+" wake and Bluetooth transitions recorded");
    }
    private void missedBroadcast()throws IOException{
        // Keep the provider active without a service receiver to deliver STATE_ON.
        BackgroundSettings.stop(context);
        await(()->!ProbeState.INSTANCE.overlaySnapshot().running,"service receiver removed");
        bluetooth(false);
        int before=attempts();
        client.setAwake(true);
        client.setServiceActive(true);
        try{
            client.connect("ble:02:00:00:00:00:42",false);
            waiting();
            bluetooth(true);
            await(()->attempts()>before,"missed broadcast recovers on timed check",13000);
        }finally{client.setServiceActive(false);}
        check(client.snapshot().phase==Phase.PAUSED,"last owner leaving cancels the worker");
    }
    @SuppressWarnings("unchecked")
    private void restore(SharedPreferences prefs,Map<String,?> values){
        SharedPreferences.Editor edit=prefs.edit().clear();
        for(Map.Entry<String,?> entry:values.entrySet()){
            String key=entry.getKey();Object value=entry.getValue();
            if(value instanceof Boolean)edit.putBoolean(key,(Boolean)value);
            else if(value instanceof String)edit.putString(key,(String)value);
            else if(value instanceof Integer)edit.putInt(key,(Integer)value);
            else if(value instanceof Long)edit.putLong(key,(Long)value);
            else if(value instanceof Float)edit.putFloat(key,(Float)value);
            else if(value instanceof Set)edit.putStringSet(key,(Set<String>)value);
        }
        edit.commit();
    }
    @Override public void onStart(){
        Bundle result=new Bundle();
        if(!Build.HARDWARE.contains("ranchu")&&!Build.HARDWARE.contains("goldfish")){
            result.putString("failure","Disposable emulator required");finish(1,result);return;
        }
        context=getTargetContext();
        radio=context.getSystemService(BluetoothManager.class).getAdapter();
        if(radio==null||!android.provider.Settings.canDrawOverlays(context)||
                (Build.VERSION.SDK_INT>=31&&context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=0)){
            result.putString("failure","Bluetooth and overlay permissions required");finish(1,result);return;
        }
        Map<SharedPreferences,Map<String,?>> saved=new LinkedHashMap<>();
        for(String key:new String[]{"background","obd",MiniWidget.STORE,DriveLog.SESSIONS}){
            SharedPreferences prefs=context.getSharedPreferences(key,0);
            saved.put(prefs,new HashMap<>(prefs.getAll()));
        }
        client=VehicleDataAccess.get(context);
        boolean wasOn=radio.isEnabled();
        int code=Activity.RESULT_OK;
        try{
            BackgroundSettings.stop(context);
            BackgroundSettings.autoStart(context,false);
            client.connect("classic:02:00:00:00:00:42",false);
            MiniWidget.prefs(context).edit().clear().putBoolean("enabled",true).putString("fields","coolant").apply();
            bluetooth(false);
            runOnMainSync(()->BackgroundSettings.open(context));
            await(()->ProbeState.INSTANCE.overlaySnapshot().running,"service started");
            waitForIdleSync();
            waiting();
            returnFromParking("classic");
            returnFromParking("ble");
            int before=attempts();
            bluetooth(false);bluetooth(true);
            SystemClock.sleep(500);
            check(client.snapshot().phase==Phase.PAUSED&&attempts()==before,"Bluetooth cannot wake sleeping OBD");
            bluetooth(false);
            acc(true);
            waiting();
            client.disconnect();
            bluetooth(true);
            SystemClock.sleep(500);
            check(client.snapshot().phase==Phase.OFF&&attempts()==before,"manual disconnect wins over radio readiness");
            missedBroadcast();
            result.putString("result","PASS "+checks+" OBD wake checks");
        }catch(Throwable e){code=1;result.putString("failure",android.util.Log.getStackTraceString(e));}
        finally{
            client.disconnect();
            BackgroundSettings.stop(context);
            waitForIdleSync();
            try{bluetooth(wasOn);}catch(Throwable e){code=1;result.putString("cleanup",e.toString());}
            saved.forEach(this::restore);
            BackgroundRecovery.schedule(context);
        }
        finish(code,result);
    }
}
