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
    private boolean cu2;
    private String rendered=null;private final Set<FuelTest> expanded=EnumSet.noneOf(FuelTest.class);
    private final Runnable tick=new Runnable(){public void run(){if(!resumed)return;render();handler.postDelayed(this,500);}};
    private String t(String key){int id=getResources().getIdentifier("obd_fuel_"+key,"string",getPackageName());return id==0?key:I18n.t(id);}
    private String title(FuelTest test){
        if(test.cu2())return t("test_"+test.name().toLowerCase(Locale.US))+" · "+test.command+" → DA"+test.target;
        if(test==FuelTest.ENGINE_ALT_10||test==FuelTest.ENGINE_ALT_11)return "22 2623 → DA"+(test==FuelTest.ENGINE_ALT_10?"10":"11");if(test==FuelTest.STANDARD_DA11)return I18n.language(this).equals("ru")?"Уровень топлива · 01 2F → DA11":"Fuel level · 01 2F → DA11";return t("test_"+test.name().toLowerCase(Locale.US));}
    @Override public void onCreate(Bundle b){super.onCreate(b);client=VehicleDataAccess.get(this);export=new JsonExport(this);build();if(b!=null){filter.setText(b.getString("filter",""));try{profile=FuelProfile.valueOf(b.getString("profile","ELM_DEFAULT"));}catch(IllegalArgumentException ignored){}profileChoice.setSelection(profile.ordinal());}}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("filter",filter.getText().toString());b.putString("profile",profile.name());}
    private void build(){
        cu2=getIntent().getBooleanExtra("accordCu2",false);
        List<FuelTest> group=new ArrayList<>();
        for(FuelTest test:FuelTest.values())if(test.cu2()==cu2)group.add(test);
        boolean directOnly=!cu2&&getIntent().getBooleanExtra("directFuelOnly",false);
        String previousFilter=filter==null?"":filter.getText().toString();if(ui!=null)ui.close();ui=new DuduSettingsUi(this);language=I18n.revision();testButtons.clear();rendered=null;
        getWindow().setStatusBarColor(ui.bg);getWindow().setNavigationBarColor(ui.bg);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(ui.night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        LinearLayout root=ui.column();root.setTag("fuel-tests-root");root.setBackgroundColor(ui.bg);root.setPadding(ui.dp(24),ui.dp(16),ui.dp(24),ui.dp(12));
        LinearLayout header=ui.row();header.addView(ui.backAction("fuel-back",this::finish));TextView heading=ui.text(t(cu2?"cu2_title":"title"),28,ui.text);header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        Button settings=ui.button(I18n.t(R.string.obd_adapter),false,()->startActivity(new Intent(this,SettingsActivity.class).putExtra("settingsCategory",3).putExtra("settingsDetail","obd")));settings.setTag("fuel-adapter");header.addView(settings);ui.add(root,header);
        status=ui.text("",16,ui.muted);status.setTag("fuel-status");ui.add(root,status);
        LinearLayout actions=ui.row();all=ui.button(t("all"),true,()->run(group));all.setTag("fuel-run-all");stop=ui.button(t("stop"),false,()->{client.cancelFuelTests();render();});stop.setTag("fuel-stop");save=ui.button(t("export"),false,()->export.start());save.setTag("fuel-export");
        for(Button button:new Button[]{all,stop,save}){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.rightMargin=ui.dp(8);actions.addView(button,p);}ui.add(root,actions);if(directOnly)all.setVisibility(View.GONE);
        LinearLayout options=ui.column();options.setPadding(ui.dp(14),ui.dp(14),ui.dp(14),ui.dp(14));options.setBackground(ui.shape(ui.card,14));
        ui.add(options,ui.text(t(cu2?"cu2_help":"help"),15,ui.muted));
        if(!cu2)ui.add(options,ui.text(t("profile_help"),14,ui.muted));
        profileChoice=new Spinner(this);profileChoice.setTag("fuel-profile");
        ArrayAdapter<String> modes=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,new String[]{t("profile_baseline"),t("profile_slow"),t("profile_auto"),t("profile_elm_default")}){
            @Override public View getView(int pos,View view,android.view.ViewGroup parent){TextView v=(TextView)super.getView(pos,view,parent);v.setTextColor(ui.text);v.setTextSize(16);return v;}
        };modes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);profileChoice.setAdapter(modes);profileChoice.setSelection(profile.ordinal());
        profileChoice.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){profile=FuelProfile.values()[pos];}public void onNothingSelected(AdapterView<?> p){}});ui.add(options,profileChoice);if(directOnly)profileChoice.setVisibility(View.GONE);filter=ui.input(previousFilter,t("filter_hint"));
        for(FuelTest test:group){
            if(directOnly&&test!=FuelTest.STANDARD_DA11&&test!=FuelTest.ENGINE_ALT_10&&test!=FuelTest.ENGINE_ALT_11)continue;
            if(test==FuelTest.PASSIVE_CAN){ui.add(options,ui.text(t("filter_help"),14,ui.muted));filter=ui.input(previousFilter,t("filter_hint"));filter.setTag("fuel-filter");filter.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8)});ui.add(options,filter);}
            Button button=ui.button(title(test),false,()->run(Collections.singletonList(test)));button.setTag("fuel-test-"+test.name());testButtons.add(button);ui.add(options,button);
        }
        results=ui.column();results.setPadding(ui.dp(18),ui.dp(14),ui.dp(18),ui.dp(14));results.setTag("fuel-results");results.setBackground(ui.shape(ui.card,14));
        boolean wide=getResources().getConfiguration().screenWidthDp>=720;
        if(wide){LinearLayout panels=ui.row();panels.setGravity(Gravity.TOP);ScrollView choices=new ScrollView(this);choices.setTag("fuel-options-scroll");choices.addView(options);panels.addView(choices,new LinearLayout.LayoutParams(0,-1,1));resultScroll=new ScrollView(this);resultScroll.setTag("fuel-result-scroll");resultScroll.addView(results);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-1,1.3f);rp.leftMargin=ui.dp(16);panels.addView(resultScroll,rp);root.addView(panels,new LinearLayout.LayoutParams(-1,0,1));}
        else {LinearLayout stacked=ui.column();ui.add(stacked,options);ui.add(stacked,results);resultScroll=new ScrollView(this);resultScroll.addView(stacked);root.addView(resultScroll,new LinearLayout.LayoutParams(-1,0,1));}
        setContentView(root);
    }
    private void run(List<FuelTest> tests){
        String receiveFilter=filter.getText().toString().trim().toUpperCase(Locale.US);
        if(tests.contains(FuelTest.PASSIVE_CAN)&&!validFilter(receiveFilter)){filter.setError(t("filter_invalid"));return;}
        if(!client.runFuelTests(tests,tests.contains(FuelTest.PASSIVE_CAN)?receiveFilter:"",(getIntent().getBooleanExtra("directFuelOnly",false)||tests.contains(FuelTest.STANDARD_DA11))?FuelProfile.ELM_DEFAULT:profile))Toast.makeText(this,t("connect_first"),Toast.LENGTH_LONG).show();render();
    }
    private boolean validFilter(String value){return value.isEmpty()||value.matches("[0-9A-F]{3}|[0-9A-F]{8}")&&Long.parseLong(value,16)<=(value.length()==3?0x7FF:0x1FFFFFFF);}
    private void render(){
        if(ui.night!=ThemeSettings.resolve(this).palette.night||language!=I18n.revision())build();
        Snapshot snapshot=client.snapshot();FuelReport report=client.fuelReport();
        List<FuelResult> visible=new ArrayList<>();
        for(FuelResult r:report.results)if(r.test.cu2()==cu2)visible.add(r);
        boolean ready=client.fuelTestsAvailable()&&!snapshot.demo&&snapshot.phase==Phase.LIVE&&!report.running;
        all.setEnabled(ready);for(Button button:testButtons)button.setEnabled(ready);stop.setEnabled(report.running);save.setEnabled(!report.running&&!visible.isEmpty());filter.setEnabled(!report.running);profileChoice.setEnabled(!report.running);
        for(Button button:new Button[]{all,stop,save})button.setAlpha(button.isEnabled()?1f:.45f);
        for(Button button:testButtons)button.setAlpha(button.isEnabled()?1f:.45f);
        String state=snapshot.demo?t("no_demo"):!client.fuelTestsAvailable()?I18n.t(R.string.obd_error_backend_missing):report.running?t("running")+" · "+(report.active==null?t("queued"):title(report.active))+" · "+report.remaining:snapshot.phase==Phase.LIVE?t("ready"):t("connect_first");
        status.setText(state+(snapshot.deviceName.isEmpty()?"":" · "+snapshot.deviceName)+(snapshot.protocol.isEmpty()?"":" · "+snapshot.protocol));
        String signature=report.deviceName;for(FuelResult result:visible)signature+="|"+result.test+":"+result.atMs+":"+result.outcome+":"+result.raw.length();
        if(signature.equals(rendered))return;rendered=signature;int scroll=resultScroll.getScrollY();results.removeAllViews();
        ui.add(results,ui.text(t("results"),22,ui.text));
        if(visible.isEmpty())ui.add(results,ui.text(t("empty"),17,ui.muted));
        else {ui.add(results,ui.text(report.deviceName,14,ui.muted));for(FuelResult result:visible)addResult(result);}
        resultScroll.post(()->resultScroll.scrollTo(0,scroll));
    }
    private void addResult(FuelResult result){
        LinearLayout card=ui.column();card.setPadding(0,ui.dp(10),0,ui.dp(16));card.setTag("fuel-result-"+result.test);
        ui.add(card,ui.text(title(result.test),19,ui.text));ui.add(card,ui.text(t("outcome_"+result.outcome.name().toLowerCase(Locale.US)),16,result.outcome==FuelOutcome.RESPONSE?ui.accent:ui.muted));
        String metadata=result.request+" · "+result.ecu+" · "+t("captured_at")+" "+new java.text.SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new java.util.Date(System.currentTimeMillis()-Math.max(0,SystemClock.elapsedRealtime()-result.atMs)));
        ui.add(card,ui.text(metadata,13,ui.muted));
        if(result.experimental)ui.add(card,ui.text(t("experimental"),14,ui.muted));
        for(FuelValue value:result.values){
            String fmt=!cu2?"%.2f":value.id.equals("lambda")||value.id.equals("afr")?"%.4f":value.value==Math.rint(value.value)?"%.0f":"%.2f";
            TextView reading=ui.text(t("value_"+value.id)+"  "+String.format(Locale.US,fmt,value.value)+" "+value.unit,20,ui.text);
            reading.setTag("fuel-value-"+value.id);ui.add(card,reading);
        }
        if(result.truncated)ui.add(card,ui.text(t("truncated"),14,ui.muted));
        int start=cu2?result.detail.indexOf("\nAccord CU2:"):-1;
        String summary=start<0?result.detail:result.detail.substring(0,start);
        if(!summary.isEmpty())ui.add(card,ui.text(summary,13,ui.muted));
        String log=start<0?result.raw:result.detail.substring(start+1);
        if(!log.isEmpty()){
            TextView raw=ui.text(log.length()>4096?log.substring(0,4096)+"\n"+t("full_export"):log,14,ui.text);raw.setTypeface(Typeface.MONOSPACE);raw.setTextIsSelectable(true);raw.setTag("fuel-raw-"+result.test);raw.setVisibility(expanded.contains(result.test)?View.VISIBLE:View.GONE);
            Button toggle=ui.button(t(cu2?"cu2_log":"raw"),false,()->{if(expanded.remove(result.test))raw.setVisibility(View.GONE);else{expanded.add(result.test);raw.setVisibility(View.VISIBLE);}});toggle.setTag("fuel-show-raw-"+result.test);ui.add(card,toggle);ui.add(card,raw);
        }
        ui.add(results,card);
    }
    @Override protected void onResume(){super.onResume();resumed=true;client.setAwake(BackgroundRecovery.awake(this));client.setScreenActive(true);client.setFuelTestScreenActive(true);handler.post(tick);}
    @Override protected void onPause(){resumed=false;handler.removeCallbacks(tick);client.setScreenActive(false);client.setFuelTestScreenActive(false);super.onPause();}
    @Override protected void onDestroy(){if(ui!=null)ui.close();super.onDestroy();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);export.result(request,result,data);}
}
