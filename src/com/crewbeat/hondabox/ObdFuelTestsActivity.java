package com.crewbeat.hondabox;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.util.*;

/** Deliberate, bounded experiments. Opening or refreshing this page never sends a test. */
public final class ObdFuelTestsActivity extends Activity {
    private VehicleDataClient client;private DuduSettingsUi ui;private JsonExport export;
    private TextView status;private EditText filter;private LinearLayout results;private ScrollView resultScroll;
    private Spinner profileChoice;private FuelProfile profile=FuelProfile.ELM_DEFAULT;
    private Button all,stop,save;private final List<Button> testButtons=new ArrayList<>();
    private final Handler handler=new Handler(Looper.getMainLooper());private boolean resumed;private int language;
    private boolean cu2,more;
    private Button mode;
    private CheckBox sampling;
    private TextView sampleInfo,rawInfo;
    private boolean syncing;
    private String savedFilter="";
    private boolean quick(){return !cu2&&!more;}
    private String rendered=null;private final Set<FuelTest> expanded=EnumSet.noneOf(FuelTest.class);
    private final Runnable tick=new Runnable(){public void run(){if(!resumed)return;render();handler.postDelayed(this,500);}};
    private String t(String key){int id=getResources().getIdentifier("obd_fuel_"+key,"string",getPackageName());return id==0?key:I18n.t(id);}
    private String title(FuelTest test){
        if(test.cu2())return t("test_"+test.name().toLowerCase(Locale.US))+" · "+test.command+" → DA"+test.target;
        return t("test_"+test.name().toLowerCase(Locale.US));
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);client=VehicleDataAccess.get(this);export=new JsonExport(this);
        more=b!=null&&b.getBoolean("more");
        if(b!=null)try{profile=FuelProfile.valueOf(b.getString("profile","ELM_DEFAULT"));}catch(IllegalArgumentException ignored){}
        if(b!=null)savedFilter=b.getString("filter","");
        build();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putBoolean("more",more);
        b.putString("filter",filterText());b.putString("profile",profile.name());
    }
    private String filterText(){return filter==null?savedFilter:filter.getText().toString();}
    private void build(){
        cu2=getIntent().getBooleanExtra("accordCu2",false);
        List<FuelTest> group=new ArrayList<>();
        for(FuelTest test:FuelTest.values())if(test.cu2()==cu2)group.add(test);
        savedFilter=filterText();filter=null;profileChoice=null;
        if(ui!=null)ui.close();
        ui=new DuduSettingsUi(this);language=I18n.revision();testButtons.clear();rendered=null;
        getWindow().setStatusBarColor(ui.bg);getWindow().setNavigationBarColor(ui.bg);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(ui.night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        LinearLayout root=ui.column();root.setTag("fuel-tests-root");root.setBackgroundColor(ui.bg);root.setPadding(ui.dp(24),ui.dp(16),ui.dp(24),ui.dp(12));
        LinearLayout header=ui.row();header.addView(ui.backAction("fuel-back",this::finish));TextView heading=ui.text(t(cu2?"cu2_title":quick()?"check_title":"title"),28,ui.text);header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        Button settings=ui.button(I18n.t(R.string.obd_adapter),false,()->startActivity(new Intent(this,SettingsActivity.class).putExtra("settingsCategory",3).putExtra("settingsDetail","obd")));settings.setTag("fuel-adapter");header.addView(settings);ui.add(root,header);
        status=ui.text("",16,ui.muted);status.setTag("fuel-status");ui.add(root,status);
        LinearLayout actions=ui.row();
        all=ui.button(t(quick()?"run_check":"all"),true,()->run(quick()?FuelTest.QUICK_CHECK:group));all.setTag("fuel-run-all");
        stop=ui.button(t("stop"),false,()->{client.cancelFuelTests();render();});stop.setTag("fuel-stop");
        save=ui.button(t(quick()?"save_log":"export"),false,()->export.start());save.setTag("fuel-export");
        for(Button button:new Button[]{all,stop,save}){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.rightMargin=ui.dp(8);actions.addView(button,p);}ui.add(root,actions);
        LinearLayout options=ui.column();options.setPadding(ui.dp(14),ui.dp(14),ui.dp(14),ui.dp(14));options.setBackground(ui.shape(ui.card,14));
        mode=null;sampling=null;sampleInfo=null;rawInfo=null;
        if(!cu2){
            mode=ui.button(t(quick()?"more":"check_title"),false,()->{more=!more;build();render();});
            mode.setTag("fuel-more");
            if(more)ui.add(options,mode);
        }
        if(quick()){
            sampling=ui.toggle("fuel-auto",t("auto_record"),client.fuelSampling().enabled,null,on->{
                if(syncing)return;
                if(!client.setFuelSampling(on))Toast.makeText(this,t("connect_first"),Toast.LENGTH_SHORT).show();
                render();
            });
            ui.add(options,sampling);
            ui.add(options,ui.text(t("auto_help"),17,ui.muted));
            ui.add(options,ui.text(t("compare"),21,ui.text));
            ui.add(options,ui.text(t("check_help"),17,ui.muted));
            ui.add(options,mode);
        }else{
            ui.add(options,ui.text(t(cu2?"cu2_help":"help"),15,ui.muted));
            if(!cu2)ui.add(options,ui.text(t("profile_help"),14,ui.muted));
            addIndividualTests(options,group);
        }
        results=ui.column();results.setPadding(ui.dp(18),ui.dp(14),ui.dp(18),ui.dp(14));results.setTag("fuel-results");results.setBackground(ui.shape(ui.card,14));
        boolean wide=getResources().getConfiguration().screenWidthDp>=720;
        if(wide){LinearLayout panels=ui.row();panels.setGravity(Gravity.TOP);ScrollView choices=new ScrollView(this);choices.setTag("fuel-options-scroll");choices.addView(options);panels.addView(choices,new LinearLayout.LayoutParams(0,-1,1));resultScroll=new ScrollView(this);resultScroll.setTag("fuel-result-scroll");resultScroll.addView(results);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-1,1.3f);rp.leftMargin=ui.dp(16);panels.addView(resultScroll,rp);root.addView(panels,new LinearLayout.LayoutParams(-1,0,1));}
        else {LinearLayout stacked=ui.column();ui.add(stacked,options);ui.add(stacked,results);resultScroll=new ScrollView(this);resultScroll.addView(stacked);root.addView(resultScroll,new LinearLayout.LayoutParams(-1,0,1));}
        setContentView(root);
    }
    private void addIndividualTests(LinearLayout options,List<FuelTest> group){
        profileChoice=new Spinner(this);profileChoice.setTag("fuel-profile");
        ArrayAdapter<String> modes=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,new String[]{t("profile_baseline"),t("profile_slow"),t("profile_auto"),t("profile_elm_default")}){
            @Override public View getView(int pos,View view,android.view.ViewGroup parent){TextView v=(TextView)super.getView(pos,view,parent);v.setTextColor(ui.text);v.setTextSize(16);return v;}
        };modes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);profileChoice.setAdapter(modes);profileChoice.setSelection(profile.ordinal());
        profileChoice.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){profile=FuelProfile.values()[pos];}public void onNothingSelected(AdapterView<?> p){}});
        ui.add(options,profileChoice);
        for(FuelTest test:group){
            if(test==FuelTest.PASSIVE_CAN){
                ui.add(options,ui.text(t("filter_help"),14,ui.muted));
                filter=ui.input(savedFilter,t("filter_hint"));filter.setTag("fuel-filter");
                filter.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8)});
                ui.add(options,filter);
            }
            Button button=ui.button(title(test),false,()->run(Collections.singletonList(test)));button.setTag("fuel-test-"+test.name());testButtons.add(button);ui.add(options,button);
        }
    }
    private void run(List<FuelTest> tests){
        String receiveFilter=tests.contains(FuelTest.PASSIVE_CAN)?filterText().trim().toUpperCase(Locale.US):"";
        if(!validFilter(receiveFilter)){filter.setError(t("filter_invalid"));return;}
        FuelProfile selected=quick()||tests.contains(FuelTest.STANDARD_DA11)?FuelProfile.ELM_DEFAULT:profile;
        if(!client.runFuelTests(tests,receiveFilter,selected))Toast.makeText(this,t("connect_first"),Toast.LENGTH_LONG).show();
        render();
    }
    private boolean validFilter(String value){return value.isEmpty()||value.matches("[0-9A-F]{3}|[0-9A-F]{8}")&&Long.parseLong(value,16)<=(value.length()==3?0x7FF:0x1FFFFFFF);}
    private void render(){
        if(ui.night!=ThemeSettings.resolve(this).palette.night||language!=I18n.revision())build();
        Snapshot snapshot=client.snapshot();FuelReport report=client.fuelReport();
        List<FuelResult> visible=new ArrayList<>();
        if(quick())visible.addAll(report.latestCheck);
        else for(FuelResult r:report.results)if(r.test.cu2()==cu2)visible.add(r);
        FuelSampling samples=client.fuelSampling();
        boolean busy=report.running||samples.busy;
        if(sampling!=null){
            syncing=true;sampling.setChecked(samples.enabled);syncing=false;
            sampling.setEnabled(!busy&&!snapshot.demo&&client.fuelTestsAvailable()&&!client.selectedDeviceId().isEmpty());
        }
        if(mode!=null)mode.setEnabled(!busy);
        all.setVisibility(quick()&&report.running?View.GONE:View.VISIBLE);
        stop.setVisibility(quick()&&!report.running?View.GONE:View.VISIBLE);
        boolean ready=client.fuelTestsAvailable()&&!snapshot.demo&&snapshot.phase==Phase.LIVE&&!busy;
        all.setEnabled(ready);for(Button button:testButtons)button.setEnabled(ready);stop.setEnabled(report.running);save.setEnabled(!busy&&(!visible.isEmpty()||quick()&&samples.hasLog));
        if(filter!=null)filter.setEnabled(!report.running);
        if(profileChoice!=null)profileChoice.setEnabled(!report.running);
        for(Button button:new Button[]{all,stop,save})button.setAlpha(button.isEnabled()?1f:.45f);
        for(Button button:testButtons)button.setAlpha(button.isEnabled()?1f:.45f);
        String state=snapshot.demo?t("no_demo"):!client.fuelTestsAvailable()?I18n.t(R.string.obd_error_backend_missing):report.running?t("running")+" · "+(report.active==null?t("queued"):title(report.active))+" · "+report.remaining:snapshot.phase==Phase.LIVE?t("ready"):t("connect_first");
        if(quick()&&save.isEnabled())state=t("save_ready");
        if(samples.busy)state=t("sampling");
        if(samples.writeFailed)state=t("write_failed");
        status.setText(state+(snapshot.deviceName.isEmpty()?"":" · "+snapshot.deviceName)+(snapshot.protocol.isEmpty()?"":" · "+snapshot.protocol));
        String signature=report.deviceName+"|"+report.running+"|"+report.active;for(FuelResult result:visible)signature+="|"+result.test+":"+result.atMs+":"+result.outcome+":"+result.raw.length();
        signature+="|"+samples.busy+"|"+samples.hasLog+"|"+samples.enabled+"|"+samples.paused;
        if(signature.equals(rendered)){if(quick())updateSample(samples);return;}rendered=signature;int scroll=resultScroll.getScrollY();results.removeAllViews();
        if(quick()){
            sampleInfo=ui.text("",22,ui.text);sampleInfo.setTag("fuel-sample-summary");ui.add(results,sampleInfo);
            rawInfo=ui.text("",17,ui.muted);rawInfo.setTag("fuel-sample-raw");ui.add(results,rawInfo);
            updateSample(samples);showCheck(report);return;
        }
        ui.add(results,ui.text(t("results"),22,ui.text));
        if(visible.isEmpty())ui.add(results,ui.text(t("empty"),17,ui.muted));
        else {ui.add(results,ui.text(report.deviceName,14,ui.muted));for(FuelResult result:visible)addResult(result);}
        resultScroll.post(()->resultScroll.scrollTo(0,scroll));
    }
    private String captureTime(FuelResult result){
        long wall=System.currentTimeMillis()-Math.max(0,SystemClock.elapsedRealtime()-result.atMs);
        return new java.text.SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new java.util.Date(wall));
    }
    private String outcome(FuelResult result){return t("outcome_"+result.outcome.name().toLowerCase(Locale.US));}
    private String raw(Integer v){return v==null?"—":String.valueOf(v);}
    private void updateSample(FuelSampling status){
        FuelObservation sample=status.current;
        String label;
        if(sample!=null&&sample.percent!=null){
            String quality="held".equals(sample.state)?I18n.t(R.string.obd_quality_held):
                    "projected".equals(sample.state)?I18n.t(R.string.obd_quality_projected):t("experimental_short");
            label=String.format(Locale.getDefault(),"≈ %.0f%%",sample.percent)+" · "+quality;
            if(status.busy)label+=" · "+t("sampling");
        }else label=status.busy?t("sampling"):status.paused?t("auto_paused"):
                sample==null?t(status.enabled?"waiting":"auto_off"):t("state_"+sample.state);
        sampleInfo.setText(label);
        Double litres=client.calculatedFuel();
        double capacity=client.calculatedTankCapacity();
        String tank=litres==null?"—":String.format(Locale.getDefault(),"%.1f L",litres);
        if(litres!=null&&capacity>0)tank+=String.format(Locale.getDefault()," · %.0f%%",litres*100/capacity);
        String raw=t("calculated")+"   "+tank;
        if(sample!=null){
            long mins=Math.max(0,(SystemClock.elapsedRealtime()-sample.elapsedMs)/60000);
            raw+="\nDA11 K   "+raw(sample.k)+"   ·   0x1A6   "+raw(sample.level)+" / "+raw(sample.sender)
                    +"   ·   0x378   "+raw(sample.cluster)+"   ·   "+mins+" "+t("minutes");
            Integer range=sample.rangeCandidateKm();
            if(range!=null)raw+="\n"+t("possible_range")+"   "+range+" "+I18n.t(R.string.mini_km);
        }
        rawInfo.setText(raw);
    }
    private void showCheck(FuelReport report){
        boolean finished=save.isEnabled();
        all.setText(t(!report.latestCheck.isEmpty()?"repeat":"run_check"));
        all.setTextColor(finished?ui.text:ui.accentText);
        all.setBackground(ui.ripple(finished?ui.control:ui.accent,28));
        save.setTextColor(finished?ui.accentText:ui.text);
        save.setBackground(ui.ripple(finished?ui.accent:ui.control,28));
        String heading=report.latestCheck.isEmpty()?t("steps"):t("latest")+" · "+captureTime(report.latestCheck.get(0));
        ui.add(results,ui.text(heading,25,ui.text));
        for(FuelTest test:FuelTest.QUICK_CHECK){
            FuelResult item=null;
            for(FuelResult r:report.latestCheck)if(r.test==test)item=r;
            LinearLayout row=ui.row();row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(ui.text(title(test),21,ui.text),new LinearLayout.LayoutParams(0,-2,1));
            String label=report.active==test?t("running"):report.running?t("queued"):"—";
            if(item!=null)label=item.outcome==FuelOutcome.RESPONSE?t("reply"):item.outcome==FuelOutcome.CAPTURED?t("captured"):outcome(item);
            if(item!=null&&item.truncated)label+=" · "+t("partial");
            boolean ok=item!=null&&(item.outcome==FuelOutcome.RESPONSE||item.outcome==FuelOutcome.CAPTURED);
            TextView value=ui.text(label,20,ok?ui.accent:ui.muted);
            value.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);value.setTag("fuel-step-"+test);
            row.addView(value,new LinearLayout.LayoutParams(0,-2,1));ui.add(results,row);
        }
        if(!report.previousCheck.isEmpty())ui.add(results,ui.text(t("previous")+" · "+captureTime(report.previousCheck.get(0)),19,ui.muted));
    }
    private void addResult(FuelResult result){
        LinearLayout card=ui.column();card.setPadding(0,ui.dp(10),0,ui.dp(16));card.setTag("fuel-result-"+result.test);
        ui.add(card,ui.text(title(result.test),19,ui.text));ui.add(card,ui.text(outcome(result),16,result.outcome==FuelOutcome.RESPONSE?ui.accent:ui.muted));
        String metadata=result.request+" · "+result.ecu+" · "+t("captured_at")+" "+captureTime(result);
        ui.add(card,ui.text(metadata,13,ui.muted));
        if(result.experimental)ui.add(card,ui.text(t("experimental"),14,ui.muted));
        for(FuelValue value:result.values){
            String fmt=value.id.startsWith("can_")||value.id.startsWith("frames_")||value.id.equals("sender_k")?"%.0f":!cu2?"%.2f":value.id.equals("lambda")||value.id.equals("afr")?"%.4f":value.value==Math.rint(value.value)?"%.0f":"%.2f";
            TextView reading=ui.text(t("value_"+value.id)+"  "+String.format(Locale.US,fmt,value.value)+" "+value.unit,20,ui.text);
            reading.setTag("fuel-value-"+value.id);ui.add(card,reading);
        }
        if(result.truncated)ui.add(card,ui.text(t("truncated"),14,ui.muted));
        int start=result.detail.indexOf(cu2?"\nAccord CU2:":result.test.passive()?"\nPassive CAN:":"\nDirect fuel test:");
        String summary=start<0?result.detail:result.detail.substring(0,start);
        if(!summary.isEmpty())ui.add(card,ui.text(summary,13,ui.muted));
        String log=start<0?result.raw:result.detail.substring(start+1);
        if(start>=0&&result.test.passive())log+="\n"+result.raw;
        if(!log.isEmpty()){
            TextView raw=ui.text(log.length()>4096?log.substring(0,4096)+"\n"+t("full_export"):log,14,ui.text);raw.setTypeface(Typeface.MONOSPACE);raw.setTextIsSelectable(true);raw.setTag("fuel-raw-"+result.test);raw.setVisibility(expanded.contains(result.test)?View.VISIBLE:View.GONE);
            Button toggle=ui.button(t(start>=0?"cu2_log":"raw"),false,()->{if(expanded.remove(result.test))raw.setVisibility(View.GONE);else{expanded.add(result.test);raw.setVisibility(View.VISIBLE);}});toggle.setTag("fuel-show-raw-"+result.test);ui.add(card,toggle);ui.add(card,raw);
        }
        ui.add(results,card);
    }
    @Override protected void onResume(){super.onResume();resumed=true;client.setAwake(BackgroundRecovery.awake(this));client.setScreenActive(true);client.setFuelTestScreenActive(true);handler.post(tick);}
    @Override protected void onPause(){resumed=false;handler.removeCallbacks(tick);client.setScreenActive(false);client.setFuelTestScreenActive(false);super.onPause();}
    @Override protected void onDestroy(){if(ui!=null)ui.close();super.onDestroy();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);export.result(request,result,data);}
}
