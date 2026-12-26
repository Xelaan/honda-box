package com.crewbeat.hondabox;

import android.app.Instrumentation;
import android.content.*;
import android.os.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import org.json.*;
import java.lang.reflect.*;
import java.util.*;

/** Never opens a link. The optional provider uses an in-memory scripted transport only. */
public final class DriveLogTests extends Instrumentation {
    private int checks;
    private void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}

    private void sessions(Context context)throws Exception {
        DriveLog log=new DriveLog(context);
        for(int i=0;i<32;i++){
            log.begin("BLE",false);
            log.end("sleep");
        }
        check(log.sessions().size()==30,"bounded sessions");
        log.begin("Classic",true);
        log.event("wait","BLUETOOTH_OFF");
        log.event("wait","BLUETOOTH_OFF");
        log.event("ready","");
        log.event("attempt","");
        log.event("adapter","");
        log.event("ecu","");
        log.event("live","");
        log.poll(30,true);log.poll(100,false);log.poll(70,true);
        log.problem(new PollFailure("0105",5,PollError.TIMEOUT,100));
        log.event("lost","CONNECTION");
        log.event("ready","");
        log.event("attempt","");
        log.event("live","");
        long now=SystemClock.elapsedRealtime();
        log.fuel(now-4700,now-4800,true,1,1,true,true);
        log.fuel(now-2600,now-4800,true,2,2,true,true);
        log.fuel(now,now-100,true,2,0,true,false);
        JSONObject current=log.sessions().get(0);
        check(current.optBoolean("active") && current.optBoolean("wake"),"live wake");
        check(current.getJSONArray("events").length()==11,"dedupe readiness and waiting");
        check(current.getInt("connections")==2&&current.getInt("losses")==1,"reconnected");
        check(current.getInt("polls")==3&&current.getInt("missed")==1&&current.getInt("totalMs")==100
                &&current.getInt("maxMs")==70,"response stats exclude misses");
        check(current.getJSONObject("issues").getJSONObject("0105").getInt("attempts")==5,"paused evidence");
        check(current.getLong("gapMs")==4700&&current.getDouble("measured")==3
                &&current.getDouble("seconds")==5&&current.getString("calibration").equals("gap"),"fuel metrics");
        for(int i=0;i<50;i++)log.event("attempt","");
        log.end("sleep");
        List<JSONObject> saved=new DriveLog(context).sessions();
        check(saved.size()==30&&saved.get(0).getString("end").equals("sleep"),"survives reopen");
        check(saved.get(0).getJSONArray("events").length()==40,"bounded timeline");
        check(saved.get(0).getJSONArray("events").getJSONObject(0).getString("type").equals("wake"),"keeps startup");
        log.begin("BLE",false);
        check(!new DriveLog(context).sessions().get(0).optBoolean("active"),"restart never shows previous as live");
        log.end("stop");
    }

    private Field field(Object target,String name)throws Exception {
        Field f=target.getClass().getDeclaredField(name);
        f.setAccessible(true);return f;
    }

    @SuppressWarnings("unchecked")
    private void scanFlow(Context context)throws Exception {
        DriveLog log=new DriveLog(context);
        Class<?> provider=Class.forName("com.crewbeat.obd.android.AndroidObdClient");
        VehicleDataClient client=(VehicleDataClient)provider.getConstructor(Context.class).newInstance(context);
        client.setHistorySink(log);
        // Only fake state is set. No Bluetooth worker is started.
        field(client,"enabled").set(client,true);
        field(client,"visible").set(client,true);
        field(client,"phase").set(client,Phase.LIVE);
        Map<String,Reading> live=(Map<String,Reading>)field(client,"liveValues").get(client);
        long now=SystemClock.elapsedRealtime();
        live.put("coolant",new Reading("coolant",81,"°C","sim",now,30000,false));
        live.put("speed",new Reading("speed",61,"km/h","sim",now-60000,100,false));
        live.put("gps_lat",new Reading("gps_lat",1,"","sim",now,30000,false));
        client.setCalculatedOdometer(186222);
        Class<?> session=Class.forName("com.crewbeat.obd.ElmSession");
        Class<?> link=Class.forName(session.getName()+"$Link"),sink=Class.forName(session.getName()+"$Sink");
        List<String> commands=new ArrayList<>();
        boolean[] offline={false},lost={false};
        Object fake=Proxy.newProxyInstance(link.getClassLoader(),new Class[]{link},(proxy,m,a)->{
            String cmd=(String)a[0];
            commands.add(cmd);
            if(cmd.startsWith("AT"))return "OK";
            if(cmd.equals("03")&&lost[0])throw new java.io.IOException("test link dropped");
            if(cmd.equals("03"))return offline[0]?"NO DATA":commands.contains("04")?"7E8 02 43 00":"7E8 04 43 01 03 02";
            if(cmd.equals("07"))return "7E8 02 47 00";
            if(cmd.equals("0A"))return "7E8 02 4A 00";
            if(cmd.equals("04")){
                JSONObject pre=new DriveLog(context).scans().get(0);
                check(pre.getString("kind").equals("before"),"history on disk before clear");
                check(pre.getDouble("km")==186222,"calculated odometer");
                check(pre.getJSONArray("codes").getJSONObject(0).getString("code").equals("P0302"),"captured fault");
                check(pre.getJSONObject("samples").length()==1&&pre.getJSONObject("samples").has("coolant"),"fresh allowlisted inputs only");
                return "7E8 01 44";
            }
            throw new AssertionError(cmd);
        });
        Object listener=Proxy.newProxyInstance(sink.getClassLoader(),new Class[]{sink},(p,m,a)->null);
        Object elm=session.getConstructor(link,sink,List.class).newInstance(fake,listener,Collections.emptyList());
        Method scan=provider.getDeclaredMethod("scanFaults",int.class,session);
        scan.setAccessible(true);
        int token=field(client,"generation").getInt(client);
        check(client.clearFaults(false),"queue simulated clear");
        scan.invoke(client,token,elm);
        check(Collections.frequency(commands,"04")==1&&Collections.frequency(commands,"03")==2,"one clear between two scans");
        check(client.faultClearStatus().equals("ACK")&&client.faults().groups.get(0).codes.isEmpty(),"acknowledged and rescanned");
        check(log.scans().size()==2&&log.scans().get(0).getString("kind").equals("after"),"verification separate");
        commands.clear();offline[0]=true;
        client.clearFaults(false);
        scan.invoke(client,token,elm);
        check(!commands.contains("04")&&client.faultClearStatus().equals("NO_SCAN"),"no clear when unreadable");
        commands.clear();offline[0]=false;
        lost[0]=true;
        client.clearFaults(false);
        try{scan.invoke(client,token,elm);throw new AssertionError("dropped link");}
        catch(InvocationTargetException failure){check(failure.getCause() instanceof java.io.IOException,"report link loss");}
        check(!commands.contains("04")&&client.faultClearStatus().equals("NO_SCAN")&&
                "incomplete".equals(log.scans().get(0).optString("kind")),"no clear after link loss");
        // In production the reconnect loop finalizes the in-progress report.
        field(client,"faults").set(client,new FaultReport(false,0,Collections.emptyList()));
        lost[0]=false;
        client.setHistorySink(new HistorySink(){});
        client.clearFaults(false);
        scan.invoke(client,token,elm);
        check(!commands.contains("04")&&client.faultClearStatus().equals("NO_SAVE"),"no clear when write fails");
        client.setHistorySink(log);
        scan.invoke(client,token,elm);
        check(log.scans().get(0).getString("kind").equals("scan"),"regular scan recorded");
        field(client,"automaticScan").set(client,true);
        scan.invoke(client,token,elm);
        check(log.scans().get(0).getString("kind").equals("auto"),"automatic scan recorded");
        field(client,"enabled").set(client,false);
    }

    @Override public void onStart(){
        Bundle result=new Bundle();
        Context target=getTargetContext();
        Set<String> temporary=new HashSet<>();
        String prefix="test-drive-log-"+UUID.randomUUID()+"-";
        Context scratch=new ContextWrapper(target) {
            @Override public Context getApplicationContext(){return this;}
            @Override public SharedPreferences getSharedPreferences(String name,int mode) {
                temporary.add(prefix+name);
                return super.getSharedPreferences(prefix+name,mode);
            }
        };
        int code=1;
        try{
            check(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"),"emulator only");
            sessions(scratch);
            scanFlow(scratch);
            result.putString("result","PASS "+checks+" connection and simulated fault checks");
            code=0;
        }catch(Throwable error){result.putString("error",android.util.Log.getStackTraceString(error));}
        finally {
            for(String name:temporary)target.deleteSharedPreferences(name);
            finish(code,result);
        }
    }
}
