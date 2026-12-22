package com.crewbeat.hondabox;

import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import android.graphics.*;
import com.crewbeat.vehicle.api.VehicleDataClient;import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.util.*;import java.io.*;import java.lang.reflect.*;

/** Fake provider and offline real-provider state checks. Never opens a vehicle connection. */
public final class ObdFuelTests extends Instrumentation {
    int checks;Activity activity;Fake fake;void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    View tag(String tag){return activity.findViewById(android.R.id.content).findViewWithTag(tag);}
    void refresh(){try{Method m=ObdFuelTestsActivity.class.getDeclaredMethod("render");m.setAccessible(true);m.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}}
    static void set(Object o,String field,Object value)throws Exception{Field f=o.getClass().getDeclaredField(field);f.setAccessible(true);f.set(o,value);}
    void screenshot(String name)throws Exception{File dir=new File(getTargetContext().getExternalFilesDir(null),"fuel-preview");dir.mkdirs();Bitmap image=getUiAutomation().takeScreenshot();try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}image.recycle();}
    @Override public void onCreate(Bundle b){super.onCreate(b);start();}
    @Override public void onStart(){int code=0;Bundle out=new Bundle();Context c=getTargetContext();String language=I18n.language(c),theme=ThemeSettings.mode(c);VehicleDataClient original=VehicleDataAccess.get(c);Field singleton=null;
        try{
            check(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"),"emulator only");original.disconnect();singleton=VehicleDataAccess.class.getDeclaredField("client");singleton.setAccessible(true);fake=new Fake();singleton.set(null,fake);
            for(String lang:new String[]{"en","ru"})for(String mode:new String[]{ThemeSettings.DAY,ThemeSettings.NIGHT}){
                runOnMainSync(()->{I18n.language(c,lang);ThemeSettings.mode(c,mode);});int before=fake.calls;
                activity=startActivitySync(new Intent(c,ObdFuelTestsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();Thread.sleep(200);
                runOnMainSync(()->{
                    check(fake.calls==before,"opening screen sends no tests");check(fake.visible&&fake.testVisible,"visible Debug screen owns test permission");
                    for(FuelTest test:FuelTest.values())if(!test.cu2())check(tag("fuel-test-"+test.name()) instanceof Button,"all candidate buttons present: "+test);
                    check(tag("fuel-run-all").isEnabled(),"live session enables tests");
                    tag("fuel-test-ENGINE_11").performClick();check(fake.last.equals(Collections.singletonList(FuelTest.ENGINE_11)),"individual button queues only its selected request");
                    check(fake.selectedProfile==FuelProfile.ELM_DEFAULT,"default flow control with long replies is selected");check(!tag("fuel-profile").isEnabled(),"queued profile cannot be changed");
                    check(!tag("fuel-run-all").isEnabled()&&tag("fuel-stop").isEnabled(),"running batch cannot be doubled");tag("fuel-stop").performClick();check(!fake.running,"stop cancels batch");check(((Spinner)tag("fuel-profile")).getCount()==4,"all comparison profiles available");
                    EditText filter=(EditText)tag("fuel-filter");filter.setText("FFFFFFFF");int calls=fake.calls;tag("fuel-run-all").performClick();check(fake.calls==calls&&filter.getError()!=null,"invalid CAN filter never reaches provider");
                    filter.setText("18daf111");tag("fuel-run-all").performClick();check(fake.last.size()==FuelTest.values().length-7&&fake.last.stream().noneMatch(FuelTest::cu2)&&new HashSet<>(fake.last).size()==fake.last.size(),"Run all uses unique fixed candidates");check(fake.filter.equals("18DAF111"),"receive filter normalized");tag("fuel-stop").performClick();
                    fake.demo=true;refresh();check(!tag("fuel-run-all").isEnabled(),"demo cannot run hardware tests");fake.demo=false;fake.phase=Phase.RETRYING;refresh();check(!tag("fuel-run-all").isEnabled(),"reconnecting session cannot queue tests");fake.phase=Phase.LIVE;
                    fake.supported=false;refresh();check(!tag("fuel-run-all").isEnabled(),"missing provider disables experiments");fake.supported=true;
                    fake.seed();refresh();check(tag("fuel-result-ENGINE_11")!=null&&tag("fuel-export").isEnabled(),"completed results can be exported");tag("fuel-show-raw-ENGINE_11").performClick();check(tag("fuel-raw-ENGINE_11").getVisibility()==View.VISIBLE,"raw response expandable");
                    check(((TextView)tag("fuel-raw-ENGINE_11")).getText().toString().contains("18DAF111"),"raw ECU identity is retained");
                    try{org.json.JSONObject json=ObdDiagnostics.export(c);org.json.JSONObject r=json.getJSONObject("fuelTests").getJSONArray("results").getJSONObject(0);check(r.getString("raw").contains("18DAF111")&&r.getBoolean("experimental"),"export contains raw response and experimental flag");check(r.getJSONArray("candidateValues").length()==2,"export preserves separate candidate values");}catch(Exception e){throw new RuntimeException(e);}
                });waitForIdleSync();screenshot(lang+"-"+mode);
                runOnMainSync(()->{tag("fuel-test-CLUSTER").performClick();activity.finish();});waitForIdleSync();check(!fake.running&&!fake.testVisible,"leaving Debug cancels pending tests");
            }
            activity=startActivitySync(new Intent(c,ObdFuelTestsActivity.class).putExtra("accordCu2",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync();
            runOnMainSync(()->{
                for(FuelTest test:FuelTest.values())check((tag("fuel-test-"+test.name())!=null)==test.cu2(),"CU2 group "+test);
                tag("fuel-run-all").performClick();
                check(fake.last.size()==7&&fake.last.stream().allMatch(FuelTest::cu2),"CU2 reads only");
                tag("fuel-stop").performClick();
                tag("fuel-test-CU2_GEAR").performClick();
                check(fake.last.equals(Collections.singletonList(FuelTest.CU2_GEAR)),"individual gear");
                tag("fuel-stop").performClick();
                fake.results=Collections.singletonList(new FuelResult(FuelTest.CU2_GEAR,FuelOutcome.RESPONSE,"222221","18DAF11D",
                    "18DAF11D101B622221000000","00","test\nAccord CU2: TX 222221\nRX 18DAF11D101B622221000000",SystemClock.elapsedRealtime(),false,Collections.singletonList(new FuelValue("gear",5,""))));
                refresh();
                check(((TextView)tag("fuel-value-gear")).getText().toString().contains("5"),"gear visible");
                tag("fuel-show-raw-CU2_GEAR").performClick();
                check(((TextView)tag("fuel-raw-CU2_GEAR")).getText().toString().contains("TX 222221"),"transcript visible");
                try{
                    org.json.JSONObject item=ObdDiagnostics.export(c).getJSONArray("accordCU2Tests").getJSONObject(0);
                    check(item.getString("txCanId").equals("18DA1DF1")&&item.getString("rxCanId").equals("18DAF11D")
                        &&item.getString("raw").equals(fake.results.get(0).raw)&&item.getString("detail").contains("TX 222221")
                        &&item.getJSONArray("candidateValues").getJSONObject(0).getDouble("value")==5,"CU2 log");
                }catch(Exception e){throw new RuntimeException(e);}
            });
            waitForIdleSync();screenshot("cu2");runOnMainSync(activity::finish);waitForIdleSync();
            // Exercise the real queue and ownership guards without starting its worker.
            VehicleDataClient provider=(VehicleDataClient)Class.forName("com.crewbeat.obd.android.AndroidObdClient").getConstructor(Context.class).newInstance(c);
            check(!provider.runFuelTests(Arrays.asList(FuelTest.values()),""),"real provider rejects hidden/offline requests");
            set(provider,"enabled",true);set(provider,"visible",true);set(provider,"fuelTestVisible",true);set(provider,"phase",Phase.LIVE);
            check(!provider.runFuelTests(Collections.singletonList(FuelTest.PASSIVE_CAN),"123\rATZ"),"provider independently rejects injected filter");
            check(provider.runFuelTests(Arrays.asList(FuelTest.values()),"",FuelProfile.ELM_DEFAULT),"real queue accepts explicit allowlisted batch");check(!provider.runFuelTests(Collections.singletonList(FuelTest.STANDARD),""),"real queue rejects duplicate batch");
            check(provider.fuelReport().remaining==FuelTest.values().length&&provider.snapshot().readings.isEmpty(),"queued tests do not create readings");
            set(provider,"enabled",false);provider.cancelFuelTests();check(!provider.fuelReport().running&&provider.fuelReport().results.stream().allMatch(r->r.outcome==FuelOutcome.CANCELLED),"cancel marks queued tests and never resumes them");
            set(provider,"enabled",true);set(provider,"phase",Phase.LIVE);set(provider,"demo",true);check(!provider.runFuelTests(Collections.singletonList(FuelTest.STANDARD),""),"real provider refuses demo");set(provider,"demo",false);set(provider,"awake",false);check(!provider.runFuelTests(Collections.singletonList(FuelTest.STANDARD),""),"sleep refuses experiments");
            set(provider,"enabled",false);provider.connect("classic:00:00:00:00:00:00",false);check(provider.fuelReport().results.isEmpty(),"switching adapter clears old test results");provider.disconnect();check(provider.diagnostics().connectionAttempts==0,"state tests never opened Bluetooth");
            out.putString("result","PASS: "+checks+" fuel UI, lifecycle, export and provider queue checks");
        }catch(Throwable e){code=1;out.putString("failure",android.util.Log.getStackTraceString(e));}
        finally{if(activity!=null)runOnMainSync(activity::finish);try{if(singleton!=null)singleton.set(null,original);}catch(Exception ignored){}runOnMainSync(()->{I18n.language(c,language);ThemeSettings.mode(c,theme);});}finish(code,out);
    }
    static final class Fake implements VehicleDataClient {
        FuelProfile selectedProfile;Phase phase=Phase.LIVE;boolean demo,supported=true,visible,testVisible,running;int calls;String filter="";List<FuelTest>last=Collections.emptyList();List<FuelResult>results=new ArrayList<>();
        public List<FuelResult> cu2Log(){return results;}
        void seed(){results=Collections.singletonList(new FuelResult(FuelTest.ENGINE_11,FuelOutcome.RESPONSE,"222613","18DAF111","18DAF1111039622613FFE000\r18DAF111210000C00086007E\r18DAF1112217FE03675403A2","FF E0 00 ...","Synthetic UI fixture; no vehicle connected.",SystemClock.elapsedRealtime(),false,Arrays.asList(new FuelValue("level",50.2,"%"),new FuelValue("average",50,"%"))));}
        public boolean fuelTestsAvailable(){return supported;}public FuelReport fuelReport(){return new FuelReport(running,running?last.get(0):null,running?last.size()-1:0,"TEST FIXTURE · no car",results);}
        public void setFuelTestScreenActive(boolean active){testVisible=active;if(!active)cancelFuelTests();}public boolean runFuelTests(List<FuelTest>tests,String filter){calls++;last=new ArrayList<>(tests);this.filter=filter;running=true;return true;}public boolean runFuelTests(List<FuelTest> tests,String filter,FuelProfile profile){selectedProfile=profile;return runFuelTests(tests,filter);}public void cancelFuelTests(){running=false;}
        public Snapshot snapshot(){return new Snapshot(phase,Problem.NONE,"TEST FIXTURE · no car","CAN 29 · 500 kbit/s",Collections.emptyMap(),true,false,demo);}public List<Device>pairedDevices(){return Collections.emptyList();}public String selectedDeviceId(){return "test-fixture";}
        public VehicleProfile profile(){return new VehicleProfile("auto",0,0,0,0,"");}public void configureProfile(VehicleProfile p){}public List<Calculated>calculated(){return Collections.emptyList();}public void resetLocalTrip(String t){}public FaultReport faults(){return new FaultReport(false,0,Collections.emptyList());}public void readFaults(){}public void startDiscovery(){}public void stopDiscovery(){}public boolean discovering(){return false;}public void setEnhanced(boolean b){}public void connect(String id,boolean b){}public void disconnect(){}public void setScreenActive(boolean b){visible=b;}public void setServiceActive(boolean b){}public void setAwake(boolean b){}public void setEnginePage(boolean b){}public void setReadMode(int m){}public void setDemo(boolean b){demo=b;}
    }
}
