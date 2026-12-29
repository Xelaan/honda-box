package com.crewbeat.hondabox;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** DUDU section navigation and grouped data surfaces; provider behaviour is unchanged. */
public final class CarInfoActivity extends Activity {
 private static final String[] SECTIONS={"overview","engine","oem","faults","all_sensors","calculated","maintenance","fuel_analysis","tracks","monthly","can"};
 private static final String[] ICONS={"vehicle","engine","system","faults","list","calculate","check","fuel","history","monthly","can"};
 private VehicleDataClient client;private ThemeSettings.Palette palette;private DuduSettingsUi style;
 private final Handler ui=new Handler(Looper.getMainLooper());
 private final Map<String,TextView> numbers=new LinkedHashMap<>(),captions=new LinkedHashMap<>();
 private final Map<Integer,TextView> oemNumbers=new LinkedHashMap<>(),oemCaptions=new LinkedHashMap<>();private View oemGrid,civicCard;
 private final int[] scrollY=new int[SECTIONS.length];private final VehicleListView.Position[] listPositions=new VehicleListView.Position[SECTIONS.length];
 private MonthlyView monthly;
 private CanView can;private JsonExport export;private boolean resumed;
 private static final int CAN_PAGE=10;
 private TripTracksView tripTracks;private FuelAnalysisView fuelAnalysis;private MaintenanceView maintenance;private TextView maintenanceLabel,faultsLabel;private View faultsIcon;private int shownFaultCount=-1;private OverviewCards overview;private VehicleListView sensorList;private FaultCodesView faults;private TextView raw,civicValue;
 private ScrollView sidebarScroll;private HorizontalScrollView sidebarHorizontal;private int sidebarY,sidebarX;
 private ScrollView readingScroll;private TextView obdStatus;private View obdLight,obdSetup;private int page,builtPage=-1,language=-1;private boolean extras;
 private final Runnable tick=new Runnable(){public void run(){render();ui.postDelayed(this,500);}};
 @Override public void onCreate(Bundle b){super.onCreate(b);client=VehicleDataAccess.get(this);export=new JsonExport(this);sidebarY=b==null?0:b.getInt("sidebarY",0);sidebarX=b==null?0:b.getInt("sidebarX",0);page=b==null?(ProbeState.INSTANCE.overlaySnapshot().civic()?2:0):b.getInt("page",0);build();}
 private String t(String key){if("can".equals(key))return "CAN";if("monthly".equals(key))return I18n.russian()?"По месяцам":"Monthly stats";int id=getResources().getIdentifier("obd_"+key,"string",getPackageName());return id==0?key:I18n.t(id);}
 private void rememberPosition(){if(sidebarScroll!=null)sidebarY=sidebarScroll.getScrollY();if(sidebarHorizontal!=null)sidebarX=sidebarHorizontal.getScrollX();if(builtPage<0)return;if(readingScroll!=null)scrollY[builtPage]=readingScroll.getScrollY();if(sensorList!=null)listPositions[builtPage]=sensorList.savePosition();}
 void choosePage(int index){if(page==index)return;page=index;client.setCanScreenActive(resumed&&page==CAN_PAGE);client.setReadMode(page==4?2:page==1?1:3);build();render();}
 private void build(){
  rememberPosition();if(style!=null)style.close();style=new DuduSettingsUi(this);palette=ThemeSettings.resolve(this).palette;language=I18n.revision();builtPage=page;
  shownFaultCount=-1;VehicleDataClient.Snapshot s=client.snapshot();extras=s.enhanced||s.demo;numbers.clear();captions.clear();oemNumbers.clear();oemCaptions.clear();raw=null;civicValue=null;oemGrid=null;civicCard=null;fuelAnalysis=null;monthly=null;can=null;tripTracks=null;faults=null;overview=null;maintenance=null;sensorList=null;readingScroll=null;
  getWindow().setStatusBarColor(style.bg);getWindow().setNavigationBarColor(style.bg);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);getWindow().getDecorView().setSystemUiVisibility(style.night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  int width=getResources().getConfiguration().screenWidthDp;boolean wide=width>=600;float density=getResources().getDisplayMetrics().density;
  LinearLayout root=new LinearLayout(this);root.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);root.setBackgroundColor(style.bg);root.setTag("car-info-root");
  int railWidth=style.dp(Math.min(420,width*.26f));root.addView(navigation(wide),new LinearLayout.LayoutParams(wide?railWidth:-1,wide?-1:-2));
  LinearLayout content=style.column();content.setTag("car-info-content");content.setPadding(style.layoutDp(16),style.dp(24),style.layoutDp(24),style.dp(24));root.addView(content,new LinearLayout.LayoutParams(wide?0:-1,wide?-1:0,1));
  int contentDp=Math.round(width-(wide?railWidth/density:0)-40*style.layoutScale);
  LinearLayout header=style.row(),heading=style.row();TextView title=style.text(t(SECTIONS[page]),34,style.text);title.setTag("car-info-section-title");heading.addView(title,new LinearLayout.LayoutParams(-2,-2));heading.addView(style.helpAction(t(SECTIONS[page]),this::showHelp));header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout actions=style.row();actions.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
  header.setTag("car-info-header");header.addView(actions);style.add(content,header);
  if(page==CAN_PAGE){
   can=new CanView(style,client,actions,contentDp,export::start);
   content.addView(can.box,new LinearLayout.LayoutParams(-1,0,1));
  }
  else if(page==9){
   monthly=new MonthlyView(style,client,actions);
   content.addView(monthly.box,new LinearLayout.LayoutParams(-1,0,1));
  }
  else if(page==4||page==5){sensorList=new VehicleListView(this,client,style,page==5);content.addView(sensorList,new LinearLayout.LayoutParams(-1,0,1));if(listPositions[page]!=null)sensorList.restorePosition(listPositions[page]);sensorList.addHeaderActions(actions);}
  else{
   readingScroll=new ScrollView(this);readingScroll.setTag("car-info-data-scroll");readingScroll.setFillViewport(true);readingScroll.setVerticalScrollBarEnabled(false);readingScroll.setHorizontalScrollBarEnabled(false);content.addView(readingScroll,new LinearLayout.LayoutParams(-1,0,1));
   LinearLayout body=style.column();body.setTag("car-info-data-panel");body.setPadding(0,style.dp(12),0,style.dp(8));readingScroll.addView(body);
   if(page==3){faults=new FaultCodesView(this,client,style);body.addView(faults);
    View log=style.headerIcon("history",I18n.russian()?"История ошибок":"Fault history",()->new FaultHistoryView(style,client).open());
    log.setTag("open-fault-history");actions.addView(log);
    addAction(actions,faults.clearAction());addAction(actions,faults.readAction());}
   else if(page==0||page==1){overview=new OverviewCards(this,client,style,contentDp,page==1?"engine":"overview");body.addView(overview);actions.addView(overview.editAction());}
   else if(page==7){fuelAnalysis=new FuelAnalysisView(this,client,style);body.addView(fuelAnalysis);actions.addView(fuelAnalysis.journal.action());actions.addView(fuelAnalysis.historyAction());actions.addView(fuelAnalysis.clearAction());}
   else if(page==8){tripTracks=new TripTracksView(this,client,style);body.addView(tripTracks);actions.addView(tripTracks.historyAction());actions.addView(tripTracks.clearAction());}
   else if(page==6){maintenance=new MaintenanceView(this,client,style);body.addView(maintenance);}
   else if(page==2)buildOem(body,contentDp);
   else readings(body,contentDp);
   final ScrollView scroll=readingScroll;final int y=scrollY[page];scroll.post(()->scroll.scrollTo(0,y));
  }
  setContentView(root);
 }
 private void buildOem(LinearLayout body,int contentDp){
  raw=style.text("",19,style.muted);raw.setTag("oem-raw-fields");raw.setTextIsSelectable(true);style.add(body,raw);int columns=contentDp>=700?3:2;
  LinearLayout civic=style.column();civic.setPadding(style.dp(24),style.dp(16),style.dp(24),style.dp(16));civic.setBackground(style.shape(style.card,14));civic.addView(style.text(t("odometer"),21,style.muted));civicValue=style.text("—",31,style.text);civicValue.setTag("civic-distance-value");civic.addView(civicValue);LinearLayout civicRow=style.row();civicRow.addView(civic,new LinearLayout.LayoutParams(0,-2,1));for(int i=1;i<columns;i++){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,1,1);p.leftMargin=style.dp(24);civicRow.addView(new View(this),p);}body.addView(civicRow);civicCard=civicRow;
  LinearLayout grid=style.column();oemGrid=grid;body.addView(grid);
  for(int first=140;first<=147;first+=columns){LinearLayout row=style.row();row.setGravity(Gravity.TOP);for(int i=0;i<columns;i++){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);if(i>0)p.leftMargin=style.dp(24);int code=first+i;if(code>147){row.addView(new View(this),p);continue;}LinearLayout item=style.column();item.setBackground(style.shape(style.card,14));item.setPadding(style.dp(24),style.dp(16),style.dp(24),style.dp(16));item.setMinimumHeight(style.layoutDp(102));item.addView(style.text("FYT "+code,21,style.muted));TextView value=style.text("—",31,style.text);value.setTag("oem-value-"+code);value.setTextIsSelectable(true);item.addView(value);TextView caption=style.text(t("raw_value"),15,style.muted);caption.setSingleLine(true);item.addView(caption);oemNumbers.put(code,value);oemCaptions.put(code,caption);row.addView(item,p);}LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=style.dp(18);grid.addView(row,rp);}
 }
 private View navigation(boolean wide){
  boolean compact=getResources().getConfiguration().screenHeightDp<=540;
  LinearLayout rail=style.column();rail.setTag("car-info-sidebar");rail.setPadding(style.dp(24),style.dp(14),style.dp(14),style.dp(12));
  LinearLayout title=style.row();title.setMinimumHeight(style.touchTarget());title.setPadding(style.dp(28),0,0,0);TextView name=style.text(t("title"),28,style.text);title.addView(name,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.bottomMargin=style.dp(compact?8:16);rail.addView(title,hp);
  LinearLayout sections=style.column();if(!wide)sections.setOrientation(LinearLayout.HORIZONTAL);
  for(int i:new int[]{0,1,7,9,8,6,3,4,CAN_PAGE,2,5}){final int index=i;LinearLayout item=style.row();item.setTag("obd-page-"+i);item.setPadding(style.dp(28),style.dp(8),style.dp(12),style.dp(8));item.setMinimumHeight(Math.max(style.touchTarget(),style.dp(56)));item.setBackground(style.ripple(page==i?style.card:style.bg,14));item.setSelected(page==i);item.setFocusable(true);item.setContentDescription(t(SECTIONS[i]));View navIcon=style.icon(ICONS[i],style.text,28);item.addView(navIcon);if(i==3)faultsIcon=navIcon;TextView label=style.text(t(SECTIONS[i]),23,style.text);if(i==6)maintenanceLabel=label;if(i==3)faultsLabel=label;LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=style.dp(18);item.addView(label,lp);item.setOnClickListener(v->choosePage(index));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(wide?-1:style.dp(220),-2);p.bottomMargin=style.dp(4);sections.addView(item,p);}
  if(wide){ScrollView scroll=new ScrollView(this);sidebarScroll=scroll;sidebarHorizontal=null;scroll.setVerticalScrollBarEnabled(false);scroll.addView(sections);rail.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));final int saved=sidebarY;scroll.post(()->scroll.scrollTo(0,saved));}
  else{HorizontalScrollView scroll=new HorizontalScrollView(this);sidebarHorizontal=scroll;sidebarScroll=null;scroll.setHorizontalScrollBarEnabled(false);scroll.addView(sections);rail.addView(scroll);final int saved=sidebarX;scroll.post(()->scroll.scrollTo(saved,0));}
  LinearLayout status=style.column();status.setTag("car-info-status");status.setPadding(style.dp(28),style.dp(8),0,0);
  LinearLayout obdRow=style.row();
  obdRow.setTag("open-obd-history");
  obdRow.setContentDescription(I18n.russian()?"История подключений OBD":"OBD connection history");
  obdRow.setBackground(style.ripple(style.bg,12));obdRow.setFocusable(true);
  obdRow.setOnClickListener(v->new ConnectionHistoryView(style,client).open());
  obdLight=new View(this);obdRow.addView(obdLight,new LinearLayout.LayoutParams(style.dp(8),style.dp(8)));obdStatus=style.text("",15,style.muted);obdStatus.setSingleLine(true);obdStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams obdText=new LinearLayout.LayoutParams(0,-2,1);obdText.leftMargin=style.dp(12);obdRow.addView(obdStatus,obdText);obdSetup=style.headerIcon("gear",t("adapter"),this::setup);obdSetup.setTag("obd-setup");obdRow.addView(obdSetup);obdRow.setMinimumHeight(style.touchTarget());status.addView(obdRow);rail.addView(status,new LinearLayout.LayoutParams(-1,-2));updateSidebarStatus();return rail;
 }
 private String sidebarObdState(VehicleDataClient.Phase phase,boolean ru){switch(phase){case LIVE:return ru?"Подключено":"Connected";case CONNECTING:return ru?"Подключение":"Connecting";case DISCOVERING:return ru?"Поиск данных":"Discovering";case RETRYING:return ru?"Переподключение":"Reconnecting";case PAUSED:return ru?"Приостановлен":"Paused";case UNAVAILABLE:return ru?"Недоступен":"Unavailable";default:return ru?"Не подключён":"Disconnected";}}
 private void updateSidebarStatus(){if(obdStatus==null)return;boolean ru=I18n.language(this).equals("ru");VehicleDataClient.Snapshot obd=client.snapshot();boolean live=!obd.demo&&obd.phase==VehicleDataClient.Phase.LIVE;obdStatus.setText("OBD: "+(obd.demo?(ru?"Демо":"Demo"):sidebarObdState(obd.phase,ru)));obdLight.setBackground(style.shape(obd.demo?style.accent:live?0xFF59A876:0xFFD66A6A,4));obdLight.setContentDescription(obdStatus.getText());obdSetup.setVisibility(live?View.GONE:View.VISIBLE);}
 private void addAction(LinearLayout actions,Button button){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.leftMargin=style.dp(8);actions.addView(button,p);}
 private void readings(LinearLayout body,int contentDp){
  List<String> ids=new ArrayList<>(Arrays.asList(page==0?new String[]{"speed","rpm","coolant","fuel","voltage","runtime"}:new String[]{"intake","load","throttle","short_trim","long_trim","map","maf","advance"}));
  if(extras)ids.addAll(Arrays.asList(page==0?new String[]{"atf","odometer"}:new String[]{"vtec","vtec_switch","vtc","knock","misfire1","misfire2","misfire3","misfire4","generator","ac_clutch","catalyst"}));
  int columns=contentDp>=700?3:2;body.setContentDescription(t(SECTIONS[page]));
  for(int i=0;i<ids.size();i+=columns){LinearLayout row=style.row();row.setGravity(Gravity.TOP);for(int j=0;j<columns;j++){
   LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);if(j>0)cp.leftMargin=style.dp(24);
   if(i+j>=ids.size()){row.addView(new View(this),cp);continue;}String id=ids.get(i+j);LinearLayout cell=style.column();cell.setTag("obd-card-"+id);cell.setMinimumHeight(style.layoutDp(102));cell.setPadding(style.dp(24),style.dp(14),style.dp(24),style.dp(14));cell.setBackground(style.ripple(style.card,14));cell.setFocusable(true);cell.setOnClickListener(v->showReading(id));
   TextView label=style.text(t(id),21,style.muted);label.setMaxLines(2);cell.addView(label);
   TextView value=style.text("—",31,style.text);value.setTag("obd-value-"+id);value.setFontFeatureSettings("tnum");value.setSingleLine(true);value.setPadding(0,style.dp(4),0,0);cell.addView(value);numbers.put(id,value);
   TextView caption=style.text("",15,style.muted);caption.setSingleLine(true);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);caption.setPadding(0,style.dp(3),0,0);cell.addView(caption);captions.put(id,caption);row.addView(cell,cp);
  }LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=style.dp(18);body.addView(row,rp);}
 }
 private void showHelp(){if(can!=null){can.help();return;}if(monthly!=null){monthly.help();return;}if(page==6&&maintenance!=null){maintenance.source();return;}String text=page==6?(I18n.language(this).equals("ru")?"Регламент для Accord 2011, 2.4 АКПП. Откройте работу, чтобы отметить обслуживание. Источник — внизу списка.":"Schedule for Accord 2011, 2.4 Automatic. Open a service to record completion. Source at the bottom of the list."):page==2?t("oem_note"):page==3?t("fault_scope"):page==5?t("calculated_note"):t("screen_note");if(page!=2&&page!=3)text+="\n\n"+t("age_note");TextView body=style.text(text,20,style.text);body.setTextIsSelectable(true);style.showInformation(t(SECTIONS[page]),body,null);}
 private void showReading(String id){VehicleDataClient.Snapshot s=client.snapshot();VehicleDataClient.Reading r=s.readings.get(id);if(r==null&&id.equals("runtime"))r=s.readings.get("honda_runtime");String text=r==null?t("waiting"):format(r)+"\n\n"+r.source+"\n"+t(s.demo?"simulated":"last_sample")+" · "+Math.max(0,(SystemClock.elapsedRealtime()-r.updatedAt)/1000)+" s";TextView body=style.text(text,22,style.text);body.setTextIsSelectable(true);style.showInformation(t(id),body,null);}
 private void setup(){startActivity(new Intent(this,SettingsActivity.class).putExtra("settingsCategory",3).putExtra("settingsDetail","obd"));}
 private String state(VehicleDataClient.Snapshot s){if(s.demo)return t("demo_banner");String result=t("state_"+s.phase.name().toLowerCase(Locale.US));if(!s.deviceName.isEmpty())result+="\n"+s.deviceName;if(s.phase==VehicleDataClient.Phase.LIVE&&!s.protocol.isEmpty())result+="\n"+s.protocol;if(s.problem!=VehicleDataClient.Problem.NONE)result+="\n"+t("error_"+s.problem.name().toLowerCase(Locale.US));return result;}
 private void render(){
  VehicleDataClient.Snapshot s=client.snapshot();if(language!=I18n.revision()||palette!=ThemeSettings.resolve(this).palette||extras!=(s.enhanced||s.demo)||(can!=null&&can.demo!=s.demo))build();updateSidebarStatus();long now=SystemClock.elapsedRealtime();
  for(String id:numbers.keySet()){VehicleDataClient.Reading r=s.readings.get(id);if(r==null&&id.equals("runtime"))r=s.readings.get("honda_runtime");boolean fresh=r!=null&&s.phase==VehicleDataClient.Phase.LIVE&&r.fresh(now);TextView value=numbers.get(id);value.setText(r==null?"—":format(r));value.setTextColor(r==null?style.muted:ReadingAge.color(r.updatedAt,now,style.text,style.muted,style.card));String note=t(r==null?"waiting":s.demo?"simulated":fresh?"live_reading":"last_sample");if(r!=null&&!fresh)note+=" · "+Math.max(0,(now-r.updatedAt)/1000)+" s";captions.get(id).setText(note);captions.get(id).setVisibility(r!=null&&fresh?View.INVISIBLE:View.VISIBLE);value.setContentDescription(t(id)+": "+value.getText()+", "+note);}
  if(faultsLabel!=null){Set<String> codes=new HashSet<>();for(VehicleDataClient.FaultGroup group:client.faults().groups)for(VehicleDataClient.FaultCode code:group.codes)if(!code.code.isEmpty())codes.add(code.code);int count=codes.size();if(count!=shownFaultCount){shownFaultCount=count;faultsLabel.setText(t("faults")+(count>0?" · "+count:""));faultsIcon.setBackground(style.icon("faults",count>0?(style.night?0xFFEF9A9A:0xFFB74743):style.text,28).getBackground());((View)faultsLabel.getParent()).setContentDescription(t("faults")+(count>0?" · "+count:""));}}
  if(maintenance!=null)maintenance.render();if(maintenanceLabel!=null){int due=MaintenanceView.dueCount(this,client);maintenanceLabel.setText(t("maintenance")+(due>0?" · "+due:""));}
  if(can!=null)can.update(s,now);if(tripTracks!=null)tripTracks.render();if(fuelAnalysis!=null)fuelAnalysis.render();if(overview!=null)overview.render();if(raw!=null)renderOem();if(faults!=null)faults.render();if(sensorList!=null)sensorList.render();
 }
 private String format(VehicleDataClient.Reading r){if(r.unit.equals("bool"))return t(r.value==0?"no":"yes");if(r.unit.equals("s"))return String.format(Locale.getDefault(),"%d:%02d",(int)r.value/60,(int)r.value%60);int decimals=(r.id.equals("voltage")||r.id.contains("trim")||r.id.equals("maf"))?1:r.id.equals("knock")?2:0;return String.format(Locale.getDefault(),"%."+decimals+"f",r.value)+(r.unit.isEmpty()?"":" "+r.unit);}
 private void renderOem(){ProbeState.Snapshot s=ProbeState.INSTANCE.overlaySnapshot();boolean civic=s.civic();civicCard.setVisibility(civic?View.VISIBLE:View.GONE);oemGrid.setVisibility(civic?View.GONE:View.VISIBLE);String note=I18n.t(civic?R.string.car_info_civic_distance_note:R.string.car_info_unconfirmed);if(civic){Integer km=civicDistance(s);civicValue.setText(km==null?"—":java.text.NumberFormat.getIntegerInstance().format(km)+" "+I18n.t(R.string.car_info_km));}else{long now=System.currentTimeMillis();for(int code:oemNumbers.keySet()){ProbeState.Value value=received(s,code);oemNumbers.get(code).setText(value==null?"—":String.valueOf(value.ints[0]));oemNumbers.get(code).setTextColor(value==null?style.muted:ReadingAge.color(value.at,now,style.text,style.muted,style.card));oemCaptions.get(code).setText(value==null?t("waiting"):(s.bsjValues.containsKey(code)?"BSJ 0x0E":"FYT")+" · "+t("raw_value"));}}if(!s.connected)note+="\n"+I18n.t(R.string.car_info_disconnected);raw.setText(note);}
 public static Integer civicDistance(ProbeState.Snapshot s){if(!s.civic())return null;Integer n=s.number(98);return n!=null&&n>0&&n<=0xFFFFFF?n:null;}
 public static ProbeState.Value received(ProbeState.Snapshot s,int code){if(!s.accord())return null;ProbeState.Value v=s.bsjValues.get(code);if(v!=null)return v;v=s.values.get(code);if(v!=null&&v.ints!=null&&v.ints.length>0&&v.ints[0]!=0)return v;return null;}

 @Override protected void onStart(){super.onStart();client.setReadMode(page==4?2:page==1?1:3);ui.post(tick);}
 @Override protected void onStop(){ui.removeCallbacks(tick);super.onStop();}
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);openQuickAction();}
 private void openQuickAction(){
  Intent intent=getIntent();
  String refuel=intent.getStringExtra("refuelAction");
  if(refuel!=null){
   intent.removeExtra("refuelAction");choosePage(0);
   if(overview!=null)overview.openRefuel("full".equals(refuel));
   return;
  }
  String action=intent.getStringExtra("widgetAction");
  if(action==null)return;
  String key=intent.getStringExtra("widgetKey");
  intent.removeExtra("widgetAction");intent.removeExtra("widgetKey");
  switch(action){
   case "faults":choosePage(3);break;
   case "analysis":choosePage(7);break;
   case "history":choosePage(7);fuelAnalysis.openTripHistory(key);break;
   case "sensor":choosePage(4);sensorList.render();sensorList.openSensor(this,key);break;
  }
 }
 @Override protected void onResume(){super.onResume();if(monthly!=null&&monthly.box.isAttachedToWindow())monthly.refresh();if(fuelAnalysis!=null){if(fuelAnalysis.journal.current())fuelAnalysis.journal.reload();else build();}openQuickAction();client.setAwake(BackgroundRecovery.awake(this));client.setScreenActive(true);resumed=true;client.setCanScreenActive(page==CAN_PAGE);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);export.result(request,result,data);}
 @Override protected void onPause(){resumed=false;if(can!=null)can.stopTimer();client.setCanScreenActive(false);rememberPosition();client.setReadMode(3);client.setScreenActive(false);super.onPause();}
 @Override protected void onDestroy(){if(style!=null)style.close();super.onDestroy();}
 @Override protected void onSaveInstanceState(Bundle b){rememberPosition();b.putInt("page",page);b.putInt("sidebarY",sidebarY);b.putInt("sidebarX",sidebarX);super.onSaveInstanceState(b);}
}
