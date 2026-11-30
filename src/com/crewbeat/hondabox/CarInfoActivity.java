package com.crewbeat.hondabox;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** Presentation depends only on the client contract. No adapter or packet implementation here. */
public final class CarInfoActivity extends Activity {
 private static final int PERMISSION=740;
 private VehicleDataClient client;private ThemeSettings.Palette palette;
 private final Handler ui=new Handler(Looper.getMainLooper());
 private final Map<String,TextView> numbers=new LinkedHashMap<>(),captions=new LinkedHashMap<>();
 private VehicleListView sensorList;private FaultCodesView faults;private TextView status,raw,civicValue;private Button stop,demo;private int page,language=-1;private boolean extras;
 private final Runnable tick=new Runnable(){public void run(){render();ui.postDelayed(this,500);}};
 @Override public void onCreate(Bundle b){super.onCreate(b);client=VehicleDataAccess.get(this);page=b==null?(ProbeState.INSTANCE.overlaySnapshot().civic()?2:0):b.getInt("page",0);build();}
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private String t(String id){int r=getResources().getIdentifier("obd_"+id,"string",getPackageName());return r==0?id:I18n.t(r);}
 private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);l.setBaselineAligned(false);return l;}
 private TextView text(String value,int size,int color){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setFontFeatureSettings("tnum");return v;}
 private View space(int n){View v=new View(this);v.setLayoutParams(new LinearLayout.LayoutParams(1,dp(n)));return v;}
 private Button button(String id,boolean active){return ConsoleControls.button(this,t(id),palette,active);}
 private void action(LinearLayout r,Button b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(40));p.leftMargin=dp(8);b.setMinHeight(0);b.setMinimumHeight(0);r.addView(b,p);}
 private void build(){
  palette=ThemeSettings.resolve(this).palette;language=I18n.revision();VehicleDataClient.Snapshot s=client.snapshot();extras=s.enhanced||s.demo;numbers.clear();captions.clear();raw=null;civicValue=null;faults=null;sensorList=null;
  getWindow().setStatusBarColor(palette.bg);getWindow().setNavigationBarColor(palette.bg);getWindow().getDecorView().setSystemUiVisibility(palette.night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);scroll.setBackgroundColor(palette.bg);LinearLayout root=column();root.setPadding(dp(24),dp(10),dp(24),dp(10));scroll.addView(root);setContentView(scroll);
  LinearLayout header=row(),title=column();title.addView(text("HONDA BOX · "+BuildInfo.DISPLAY_VERSION,10,palette.accent));TextView heading=text(t("title"),25,palette.text);heading.setTypeface(Typeface.create("sans-serif-medium",0));title.addView(heading);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout actions=row();Button setup=button("adapter",false);setup.setTag("obd-setup");setup.setEnabled(s.problem!=VehicleDataClient.Problem.BACKEND_MISSING);setup.setOnClickListener(v->setup());action(actions,setup);
  stop=button("disconnect",false);stop.setTag("obd-disconnect");stop.setOnClickListener(v->{client.disconnect();render();});action(actions,stop);
  demo=button(s.demo?"demo_end":"demo",false);demo.setTag("obd-demo");demo.setEnabled(s.problem!=VehicleDataClient.Problem.BACKEND_MISSING);demo.setOnClickListener(v->{client.setDemo(!client.snapshot().demo);build();render();});action(actions,demo);
  Button back=ConsoleControls.button(this,I18n.t(R.string.ui_back),palette,false);back.setOnClickListener(v->finish());
  if(getResources().getConfiguration().screenWidthDp>=900)header.addView(actions);action(header,back);root.addView(header);if(actions.getParent()==null){root.addView(space(8));root.addView(actions);}
  root.addView(space(8));status=text("",13,palette.muted);status.setTag("obd-status");root.addView(status);root.addView(space(8));
  LinearLayout tabs=row();String[] names={"overview","engine","oem","faults","all_sensors","calculated"};for(int i=0;i<names.length;i++){final int n=i;Button b=button(names[i],page==i);b.setTag("obd-page-"+i);b.setOnClickListener(v->{page=n;client.setReadMode(page==4?2:page==5?3:page==1?1:0);build();render();});LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(36),1);if(i>0)p.leftMargin=dp(8);b.setMinHeight(0);b.setMinimumHeight(0);tabs.addView(b,p);}root.addView(tabs);root.addView(space(8));
  if(page==4||page==5){sensorList=new VehicleListView(this,client,palette,page==5);root.addView(sensorList);return;}
  if(page==3){faults=new FaultCodesView(this,client,palette);root.addView(faults);return;}
  if(page==2){root.addView(text(t("oem_note"),13,palette.muted));root.addView(space(8));civicValue=text("—",28,palette.text);civicValue.setTag("civic-distance-value");root.addView(civicValue);raw=text("",14,palette.text);raw.setTag("oem-raw-fields");raw.setTypeface(Typeface.MONOSPACE);raw.setTextIsSelectable(true);root.addView(raw);return;}
  List<String> ids=new ArrayList<>(Arrays.asList(page==0?new String[]{"coolant","rpm","voltage","fuel","speed","runtime"}:new String[]{"intake","load","throttle","short_trim","long_trim","map","maf","advance"}));
  if(extras)ids.addAll(Arrays.asList(page==0?new String[]{"atf","odometer"}:new String[]{"vtec","vtec_switch","vtc","knock","misfire1","misfire2","misfire3","misfire4","generator","ac_clutch","catalyst"}));
  int width=getResources().getConfiguration().screenWidthDp,cols=width>=1000?4:width>=720?3:2;
  for(int i=0;i<ids.size();i+=cols){LinearLayout line=row();for(int j=0;j<cols;j++){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(78),1);if(j>0)p.leftMargin=dp(10);if(i+j>=ids.size()){line.addView(new View(this),p);continue;}String id=ids.get(i+j);
   LinearLayout card=column();card.setPadding(dp(16),dp(6),dp(16),dp(6));GradientDrawable bg=new GradientDrawable();bg.setColor(palette.card);bg.setCornerRadius(dp(12));card.setBackground(bg);card.setTag("obd-card-"+id);
   TextView label=text(t(id),12,palette.muted);label.setSingleLine(true);label.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(label);
   TextView value=text("—",27,palette.text);value.setTag("obd-value-"+id);value.setTypeface(Typeface.create("sans-serif-medium",0));value.setSingleLine(true);if(Build.VERSION.SDK_INT>=26)value.setAutoSizeTextTypeUniformWithConfiguration(16,27,1,android.util.TypedValue.COMPLEX_UNIT_SP);card.addView(value,new LinearLayout.LayoutParams(-1,dp(30)));
   TextView caption=text("",10,palette.muted);caption.setSingleLine(true);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(caption);numbers.put(id,value);captions.put(id,caption);line.addView(card,p);
  }root.addView(line);root.addView(space(8));}root.addView(text(t("screen_note"),11,palette.muted));
 }
 private void setup(){startActivity(new Intent(this,SettingsActivity.class).putExtra("settingsCategory",3).putExtra("settingsDetail","obd"));}
 private String state(VehicleDataClient.Snapshot s){if(s.demo)return t("demo_banner");String result=t("state_"+s.phase.name().toLowerCase(Locale.US));if(!s.deviceName.isEmpty())result+=" · "+s.deviceName;if(s.phase==VehicleDataClient.Phase.LIVE&&!s.protocol.isEmpty())result+=" · "+s.protocol;if(s.problem!=VehicleDataClient.Problem.NONE)result+=" · "+t("error_"+s.problem.name().toLowerCase(Locale.US));return result;}
 private void render(){VehicleDataClient.Snapshot s=client.snapshot();if(language!=I18n.revision()||palette!=ThemeSettings.resolve(this).palette||extras!=(s.enhanced||s.demo))build();status.setText(state(s));status.setTextColor(s.demo?palette.warning:s.phase==VehicleDataClient.Phase.LIVE?palette.accent:palette.muted);stop.setEnabled(s.enabled||s.demo);demo.setText(t(s.demo?"demo_end":"demo"));long now=SystemClock.elapsedRealtime();
  for(String id:numbers.keySet()){VehicleDataClient.Reading r=s.readings.get(id);if(r==null&&id.equals("runtime"))r=s.readings.get("honda_runtime");boolean fresh=r!=null&&s.phase==VehicleDataClient.Phase.LIVE&&r.fresh(now);TextView v=numbers.get(id);v.setText(r==null?"—":format(r));v.setTextColor(fresh?palette.text:palette.muted);String note=t(r==null?"waiting":s.demo?"simulated":!fresh?"stale":r.experimental?"honda_candidate":"live_reading");captions.get(id).setText(note);v.setContentDescription(t(id)+": "+v.getText()+", "+note);}
  if(raw!=null)renderOem();if(faults!=null)faults.render();if(sensorList!=null)sensorList.render();
 }
 private String format(VehicleDataClient.Reading r){if(r.unit.equals("bool"))return t(r.value==0?"no":"yes");if(r.unit.equals("s"))return String.format(Locale.getDefault(),"%d:%02d",(int)r.value/60,(int)r.value%60);int decimals=(r.id.equals("voltage")||r.id.contains("trim")||r.id.equals("maf"))?1:r.id.equals("knock")?2:0;return String.format(Locale.getDefault(),"%."+decimals+"f",r.value)+(r.unit.isEmpty()?"":" "+r.unit);}
 private void renderOem(){ProbeState.Snapshot s=ProbeState.INSTANCE.overlaySnapshot();StringBuilder b=new StringBuilder();if(s.civic()){civicValue.setVisibility(View.VISIBLE);Integer km=civicDistance(s);civicValue.setText(km==null?"—":java.text.NumberFormat.getIntegerInstance().format(km)+" "+I18n.t(R.string.car_info_km));b.append(I18n.t(R.string.car_info_civic_distance_note));}else{civicValue.setVisibility(View.GONE);b.append(I18n.t(R.string.car_info_unconfirmed)).append("\n\n");for(int code=140;code<=147;code++){ProbeState.Value v=received(s,code);b.append('[').append(code).append("] ").append(v==null?"—":v.ints[0]+" · "+(s.bsjValues.containsKey(code)?"BSJ 0x0E":"FYT")).append('\n');}}if(!s.connected)b.append('\n').append(I18n.t(R.string.car_info_disconnected));raw.setText(b.toString());}
 public static Integer civicDistance(ProbeState.Snapshot s){if(!s.civic())return null;Integer n=s.number(98);return n!=null&&n>0&&n<=0xFFFFFF?n:null;}
 public static ProbeState.Value received(ProbeState.Snapshot s,int code){if(!s.accord())return null;ProbeState.Value v=s.bsjValues.get(code);if(v!=null)return v;v=s.values.get(code);return v!=null&&v.ints!=null&&v.ints.length>0&&v.ints[0]!=0?v:null;}
 @Override protected void onStart(){super.onStart();client.setReadMode(page==4?2:page==5?3:page==1?1:0);ui.post(tick);}
 @Override protected void onStop(){ui.removeCallbacks(tick);super.onStop();}
 @Override protected void onResume(){super.onResume();client.setAwake(BackgroundRecovery.awake(this));client.setScreenActive(true);}
 @Override protected void onPause(){client.setScreenActive(false);super.onPause();}
 @Override protected void onSaveInstanceState(Bundle b){b.putInt("page",page);super.onSaveInstanceState(b);}
}
