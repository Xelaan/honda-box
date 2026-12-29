package com.crewbeat.hondabox;

import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.widget.*;import android.graphics.*;
import com.crewbeat.vehicle.api.VehicleDataClient;import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.util.*;import java.io.*;import java.lang.reflect.*;

/** Fake provider and offline real-provider state checks. Never opens a vehicle connection. */
public final class ObdFuelTests extends Instrumentation {
    int checks;Activity activity;Fake fake;void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    View tag(String tag){return activity.findViewById(android.R.id.content).findViewWithTag(tag);}
    String summaryText(){return ((TextView)tag("fuel-sample-summary")).getText().toString();}
    void refresh(){try{Method m=ObdFuelTestsActivity.class.getDeclaredMethod("render");m.setAccessible(true);m.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}}
    static void set(Object o,String field,Object value)throws Exception{Field f=o.getClass().getDeclaredField(field);f.setAccessible(true);f.set(o,value);}
    void screenshot(String name)throws Exception{File dir=new File(getTargetContext().getExternalFilesDir(null),"fuel-preview");dir.mkdirs();Bitmap image=getUiAutomation().takeScreenshot();try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}image.recycle();}
    // Intercept the document picker in-process so the real Save log button writes a private test file.
    void verifySave(Context c)throws Exception{
        File file=File.createTempFile("fuel-check-", ".json",c.getCacheDir());
        IntentFilter filter=new IntentFilter(Intent.ACTION_CREATE_DOCUMENT);
        filter.addCategory(Intent.CATEGORY_OPENABLE);filter.addDataType("application/json");
        ActivityMonitor monitor=addMonitor(filter,new ActivityResult(Activity.RESULT_OK,
                new Intent().setData(android.net.Uri.fromFile(file))),true);
        try{
            runOnMainSync(()->tag("fuel-export").performClick());
            org.json.JSONObject report=null;
            for(int attempt=0;attempt<100&&report==null;attempt++){
                Thread.sleep(50);
                try(FileInputStream in=new FileInputStream(file)){
                    byte[] bytes=new byte[(int)file.length()];new DataInputStream(in).readFully(bytes);
                    report=new org.json.JSONObject(new String(bytes,java.nio.charset.StandardCharsets.UTF_8));
                }catch(org.json.JSONException pending){}
            }
            check(monitor.getHits()==1&&report!=null,"Save log writes one document");
            org.json.JSONObject sample=report.getJSONObject("obd").getJSONObject("fuelSampling").getJSONArray("samples").getJSONObject(0);
            check(sample.getInt("da11_2613_K")==60&&sample.getInt("can1A6_byte5")==62&&sample.getInt("can378_bytes5_6_be")==17664
                    &&sample.getDouble("calculatedL")==51.5,"stored sample and tank in Save log");
            org.json.JSONObject log=report.getJSONObject("obd").getJSONObject("fuelTests");
            org.json.JSONArray latest=log.getJSONArray("latestCheck");
            check(latest.length()==3&&latest.getJSONObject(0).getString("txCanId").equals("18DA11F1")
                    &&latest.getJSONObject(0).getString("raw").equals(fake.latest.get(0).raw)
                    &&latest.getJSONObject(1).getString("outcome").equals("NO_DATA")
                    &&latest.getJSONObject(2).getInt("monitorProtocol")==6,"single export includes each check step");
            check(log.getJSONArray("previousCheck").getJSONObject(0).getLong("atMs")<latest.getJSONObject(0).getLong("atMs"),"previous run kept separately");
        }finally{removeMonitor(monitor);file.delete();}
    }
    void checkOverview(Context c)throws Exception{
        SharedPreferences p=c.getSharedPreferences("overview",0);
        String fields=p.getString("fields",null);
        boolean migrated=p.getBoolean("cu2-level-v1",false);
        try{
            p.edit().putString("fields","rpm|calc:tank_remaining|speed").remove("cu2-level-v1").commit();
            check(new ArrayList<>(DashboardFields.read(c,"overview")).equals(Arrays.asList("rpm","calc:tank_remaining","calc:fuel_possible","speed")),"upgrade preserves custom order");
            check(!DashboardFields.defaults("engine").contains("calc:fuel_possible"),"engine defaults unchanged");
            fake.automatic=fake.stored=true;
            activity=startActivitySync(new Intent(c,CarInfoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync();
            runOnMainSync(()->{
                TextView value=(TextView)tag("overview-value-calc:fuel_possible");
                check(value!=null&&value.getText().toString().equals("≈ 80%"),"Overview estimate");
                check(tag("overview-card-calc:fuel_possible").isClickable(),"fuel details link");
                TextView caption=(TextView)((ViewGroup)value.getParent()).getChildAt(1);
                check(caption.getText().toString().contains(I18n.t(R.string.obd_fuel_minutes))
                        &&caption.getLayout()!=null&&caption.getLayout().getEllipsisCount(caption.getLineCount()-1)==0,"sample age fits");
            });
            Thread.sleep(500);
            screenshot("possible-level");
            runOnMainSync(activity::finish);waitForIdleSync();
            p.edit().putString("fields","speed").commit();
            check(DashboardFields.read(c,"overview").size()==1,"owner can remove the new card");
        }finally{
            p.edit().putString("fields",fields).putBoolean("cu2-level-v1",migrated).commit();
        }
    }
    @Override public void onCreate(Bundle b){super.onCreate(b);start();}
    @Override public void onStart(){int code=0;Bundle out=new Bundle();Context c=getTargetContext();String language=I18n.language(c),theme=ThemeSettings.mode(c);VehicleDataClient original=VehicleDataAccess.get(c);Field singleton=null;
        try{
            check(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"),"emulator only");original.disconnect();singleton=VehicleDataAccess.class.getDeclaredField("client");singleton.setAccessible(true);fake=new Fake();singleton.set(null,fake);
            for(String lang:new String[]{"en","ru"})for(String mode:new String[]{ThemeSettings.DAY,ThemeSettings.NIGHT}){
                runOnMainSync(()->{I18n.language(c,lang);ThemeSettings.mode(c,mode);});int before=fake.calls;
                fake.latest=fake.previous=Collections.emptyList();
                fake.automatic=fake.stored=fake.busy=false;
                activity=startActivitySync(new Intent(c,ObdFuelTestsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();Thread.sleep(200);
                if(lang.equals("en")&&mode.equals(ThemeSettings.DAY))screenshot("first-check");
                runOnMainSync(()->{
                    check(fake.calls==before,"opening screen sends no tests");check(fake.visible&&fake.testVisible,"visible Debug screen owns test permission");
                    check(tag("fuel-test-CLUSTER")==null&&tag("fuel-test-DIESEL_10")==null&&tag("fuel-profile")==null,"unused choices hidden");
                    check(!tag("fuel-export").isEnabled(),"no stale export on first run");
                    tag("fuel-auto").performClick();
                    check(fake.automatic&&fake.calls==before,"automatic logging controlled separately from manual tests");
                    fake.busy=true;refresh();
                    check(!tag("fuel-auto").isEnabled()&&!tag("fuel-run-all").isEnabled(),"no interleaving during scheduled sample");
                    fake.busy=false;fake.stored=true;refresh();
                    check(tag("fuel-export").isEnabled()&&((TextView)tag("fuel-sample-raw")).getText().toString().contains("17664"),"export without a manual run");
                    TextView summary=(TextView)tag("fuel-sample-summary");
                    check(summary.getText().toString().contains("80%"),"possible percent");
                    check(((TextView)tag("fuel-sample-raw")).getText().toString().contains(I18n.t(R.string.obd_fuel_possible_range)+"   552"),"separate range candidate");
                    fake.busy=true;refresh();
                    check(summaryText().contains("80%")&&summaryText().contains(I18n.t(R.string.obd_fuel_sampling)),"retain estimate while checking");
                    fake.busy=false;fake.state="held";refresh();
                    check(summaryText().contains(I18n.t(R.string.obd_quality_held)),"old sample labelled");
                    fake.state="projected";refresh();
                    check(summaryText().contains(I18n.t(R.string.obd_quality_projected)),"extrapolation labelled");
                    fake.state="estimate";refresh();
                    tag("fuel-auto").performClick();
                    check(!fake.automatic&&tag("fuel-export").isEnabled(),"turning logging off keeps history");
                    tag("fuel-auto").performClick();
                    tag("fuel-run-all").performClick();
                    check(fake.calls==before+1&&fake.last.equals(Arrays.asList(FuelTest.ENGINE_11,FuelTest.ENGINE_ALT_11,FuelTest.PASSIVE_CAN_11))
                            &&fake.selectedProfile==FuelProfile.ELM_DEFAULT&&fake.filter.isEmpty(),"one tap runs only the two DA11 reads and silent monitor");
                    check(!tag("fuel-more").isEnabled()&&!tag("fuel-export").isEnabled()&&tag("fuel-stop").isShown(),"batch cannot be changed or saved mid-run");
                    fake.complete();refresh();
                    check(tag("fuel-export").isEnabled()&&tag("fuel-run-all").isShown(),"save and repeat available after completion");
                    tag("fuel-run-all").performClick();fake.complete();refresh();
                    check(tag("fuel-step-ENGINE_ALT_11")!=null&&tag("fuel-step-PASSIVE_CAN_11")!=null,"each result visible");
                });
                waitForIdleSync();Thread.sleep(100);screenshot("check-"+lang+"-"+mode);
                if(lang.equals("ru")&&mode.equals(ThemeSettings.NIGHT))verifySave(c);
                runOnMainSync(()->{
                    tag("fuel-more").performClick();
                    check(fake.calls==before+2&&((Button)tag("fuel-test-CLUSTER")).getText().toString().contains("DA60"),"opening more tests is passive and shows DA60 explicitly");
                    for(FuelTest test:FuelTest.values())if(!test.cu2())check(tag("fuel-test-"+test.name()) instanceof Button,"all candidate buttons present: "+test);
                    check(tag("fuel-run-all").isEnabled(),"live session enables tests");
                    tag("fuel-test-ENGINE_11").performClick();check(fake.last.equals(Collections.singletonList(FuelTest.ENGINE_11)),"individual button queues only its selected request");
                    check(fake.selectedProfile==FuelProfile.ELM_DEFAULT,"default flow control with long replies is selected");check(!tag("fuel-profile").isEnabled(),"queued profile cannot be changed");
                    check(!tag("fuel-run-all").isEnabled()&&tag("fuel-stop").isEnabled(),"running batch cannot be doubled");tag("fuel-stop").performClick();check(!fake.running,"stop cancels batch");check(((Spinner)tag("fuel-profile")).getCount()==4,"all comparison profiles available");
                    EditText filter=(EditText)tag("fuel-filter");filter.setText("FFFFFFFF");int calls=fake.calls;tag("fuel-run-all").performClick();check(fake.calls==calls&&filter.getError()!=null,"invalid CAN filter never reaches provider");
                    tag("fuel-more").performClick();tag("fuel-run-all").performClick();
                    check(fake.last.equals(FuelTest.QUICK_CHECK)&&fake.filter.isEmpty(),"hidden invalid CAN filter cannot block or change the quick check");
                    tag("fuel-stop").performClick();tag("fuel-more").performClick();
                    filter=(EditText)tag("fuel-filter");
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
            checkOverview(c);
            // Exercise the real queue and ownership guards without starting its worker.
            VehicleDataClient provider=(VehicleDataClient)Class.forName("com.crewbeat.obd.android.AndroidObdClient").getConstructor(Context.class).newInstance(c);
            check(!provider.runFuelTests(Arrays.asList(FuelTest.values()),""),"real provider rejects hidden/offline requests");
            set(provider,"enabled",true);set(provider,"visible",true);set(provider,"fuelTestVisible",true);set(provider,"phase",Phase.LIVE);
            check(!provider.runFuelTests(Collections.singletonList(FuelTest.PASSIVE_CAN),"123\rATZ"),"provider independently rejects injected filter");
            check(provider.runFuelTests(Arrays.asList(FuelTest.values()),"",FuelProfile.ELM_DEFAULT),"real queue accepts explicit allowlisted batch");check(!provider.runFuelTests(Collections.singletonList(FuelTest.STANDARD),""),"real queue rejects duplicate batch");
            check(provider.fuelReport().remaining==FuelTest.values().length&&provider.snapshot().readings.isEmpty(),"queued tests do not create readings");
            set(provider,"enabled",false);provider.cancelFuelTests();check(!provider.fuelReport().running&&provider.fuelReport().results.stream().allMatch(r->r.outcome==FuelOutcome.CANCELLED),"cancel marks queued tests and never resumes them");
            set(provider,"enabled",true);set(provider,"phase",Phase.LIVE);
            set(provider,"latestCheck",new ArrayList<>(fake.latest));
            check(provider.runFuelTests(FuelTest.QUICK_CHECK,"",FuelProfile.ELM_DEFAULT),"real provider accepts single check");
            check(provider.fuelReport().previousCheck.equals(fake.latest)&&provider.fuelReport().latestCheck.isEmpty(),"provider rotates last full check");
            set(provider,"enabled",false);provider.cancelFuelTests();
            check(provider.fuelReport().latestCheck.size()==3&&provider.fuelReport().latestCheck.get(2).outcome==FuelOutcome.CANCELLED,"partial run marked");
            set(provider,"enabled",true);set(provider,"phase",Phase.LIVE);
            check(provider.runFuelTests(FuelTest.QUICK_CHECK,"",FuelProfile.ELM_DEFAULT)&&provider.fuelReport().previousCheck.equals(fake.latest),"cancel never evicts complete baseline");
            set(provider,"enabled",false);provider.cancelFuelTests();
            set(provider,"enabled",true);set(provider,"phase",Phase.LIVE);set(provider,"demo",true);check(!provider.runFuelTests(Collections.singletonList(FuelTest.STANDARD),""),"real provider refuses demo");set(provider,"demo",false);set(provider,"awake",false);check(!provider.runFuelTests(Collections.singletonList(FuelTest.STANDARD),""),"sleep refuses experiments");
            set(provider,"enabled",false);provider.connect("classic:00:00:00:00:00:00",false);check(provider.fuelReport().results.isEmpty()&&provider.fuelReport().previousCheck.isEmpty()&&provider.fuelReport().latestCheck.isEmpty(),"switching adapter clears old test results");provider.disconnect();check(provider.diagnostics().connectionAttempts==0,"state tests never opened Bluetooth");
            out.putString("result","PASS: "+checks+" fuel UI, lifecycle, export and provider queue checks");
        }catch(Throwable e){code=1;out.putString("failure",android.util.Log.getStackTraceString(e));}
        finally{if(activity!=null)runOnMainSync(activity::finish);try{if(singleton!=null)singleton.set(null,original);}catch(Exception ignored){}runOnMainSync(()->{I18n.language(c,language);ThemeSettings.mode(c,theme);});}finish(code,out);
    }
    static final class Fake implements VehicleDataClient {
        boolean automatic,stored,busy;
        String state="estimate";
        public FuelSampling fuelSampling(){
            return new FuelSampling(automatic,busy,false,stored,false,automatic&&stored?
                    new FuelObservation(SystemClock.elapsedRealtime(),60,90,62,17664,80.15,state):null);
        }
        public boolean setFuelSampling(boolean on){automatic=on;return true;}
        public String fuelSamplingLog(){
            return stored?"[{\"da11_2613_K\":60,\"can1A6_byte4\":90,\"can1A6_byte5\":62,\"can378_bytes5_6_be\":17664,\"calculatedL\":51.5}]":"[]";
        }
        public Double calculatedFuel(){return 51.5;}
        public double calculatedTankCapacity(){return 65;}
        FuelProfile selectedProfile;Phase phase=Phase.LIVE;boolean demo,supported=true,visible,testVisible,running;int calls;String filter="";List<FuelTest>last=Collections.emptyList();List<FuelResult>results=new ArrayList<>();
        List<FuelResult> latest=Collections.emptyList(),previous=Collections.emptyList();
        void complete(){
            previous=latest;
            running=false;
            long now=SystemClock.elapsedRealtime()-(previous.isEmpty()?10000:0);
            latest=Arrays.asList(
                new FuelResult(FuelTest.ENGINE_11,FuelOutcome.RESPONSE,"222613","18DAF111","18DAF1110462261329\r","29","synthetic",now,false,Collections.emptyList()),
                new FuelResult(FuelTest.ENGINE_ALT_11,FuelOutcome.NO_DATA,"222623","18DAF111","NO DATA","","synthetic",now+1,false,Collections.emptyList()),
                new FuelResult(FuelTest.PASSIVE_CAN_11,FuelOutcome.CAPTURED,"ATMA","CAN 6 / all IDs","123 11 22\r","","synthetic",now+2,false,Collections.emptyList()));
            results=latest;
        }
        public List<FuelResult> cu2Log(){return results;}
        void seed(){results=Collections.singletonList(new FuelResult(FuelTest.ENGINE_11,FuelOutcome.RESPONSE,"222613","18DAF111","18DAF1111039622613FFE000\r18DAF111210000C00086007E\r18DAF1112217FE03675403A2","FF E0 00 ...","Synthetic UI fixture; no vehicle connected.",SystemClock.elapsedRealtime(),false,Arrays.asList(new FuelValue("level",50.2,"%"),new FuelValue("average",50,"%"))));}
        public boolean fuelTestsAvailable(){return supported;}public FuelReport fuelReport(){return new FuelReport(running,running?last.get(0):null,running?last.size()-1:0,"TEST FIXTURE · no car",results,latest,previous);}
        public void setFuelTestScreenActive(boolean active){testVisible=active;if(!active)cancelFuelTests();}public boolean runFuelTests(List<FuelTest>tests,String filter){calls++;last=new ArrayList<>(tests);this.filter=filter;running=true;return true;}public boolean runFuelTests(List<FuelTest> tests,String filter,FuelProfile profile){selectedProfile=profile;return runFuelTests(tests,filter);}public void cancelFuelTests(){running=false;}
        public Snapshot snapshot(){return new Snapshot(phase,Problem.NONE,"TEST FIXTURE · no car","CAN 29 · 500 kbit/s",Collections.emptyMap(),true,false,demo);}public List<Device>pairedDevices(){return Collections.emptyList();}public String selectedDeviceId(){return "test-fixture";}
        public VehicleProfile profile(){return new VehicleProfile("auto",0,0,0,0,"");}public void configureProfile(VehicleProfile p){}public List<Calculated>calculated(){return Arrays.asList(new Calculated("fuel_possible",80.15,"%","experimental","fuel_check"),new Calculated("tank_remaining",51.5,"L","estimated","tank_start"));}public void resetLocalTrip(String t){}public FaultReport faults(){return new FaultReport(false,0,Collections.emptyList());}public void readFaults(){}public void startDiscovery(){}public void stopDiscovery(){}public boolean discovering(){return false;}public void setEnhanced(boolean b){}public void connect(String id,boolean b){}public void disconnect(){}public void setScreenActive(boolean b){visible=b;}public void setServiceActive(boolean b){}public void setAwake(boolean b){}public void setEnginePage(boolean b){}public void setReadMode(int m){}public void setDemo(boolean b){demo=b;}
    }
}
