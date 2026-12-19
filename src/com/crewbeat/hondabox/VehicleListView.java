package com.crewbeat.hondabox;
import android.app.*;import android.content.*;import android.os.SystemClock;import android.text.*;import android.view.*;import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** Stable rows retain their positions while values age or the adapter reconnects. */
final class VehicleListView extends LinearLayout {
 private final VehicleDataClient client;private final DuduSettingsUi p;private final boolean calculated;
 private final LinkedHashMap<String,Row> rows=new LinkedHashMap<>();private final List<Row> shown=new ArrayList<>();
 private boolean groupMonitors;private View groupingButton;
 private Map<String,List<VehicleDataClient.Sensor>> sensorGroups=new LinkedHashMap<>();
 private final Map<String,Long> itemIds=new HashMap<>();private long nextId=1;
 private final BaseAdapter adapter;private final GridView list;private final EditText searchInput;private String filter="",sourceKey="";private TextView count;
 static final class Position {final String filter;final android.os.Parcelable grid;final boolean open;Position(String filter,android.os.Parcelable grid,boolean open){this.filter=filter;this.grid=grid;this.open=open;}}
 Position savePosition(){return new Position(filter,list.onSaveInstanceState(),searchInput.getVisibility()==VISIBLE);}
 void restorePosition(Position position){searchInput.setText(position.filter);searchInput.setVisibility(position.open?VISIBLE:GONE);if(position.grid!=null)list.onRestoreInstanceState(position.grid);}
 private void restoreAnchor(int first,int top){list.post(()->{if(first<shown.size())list.smoothScrollToPositionFromTop(first,top,0);});}
 private static final class Row {
  final String id,name,value,base,search;final long at,ttl;String note,actionId;int color;List<Row> members;Boolean monitorValue;VehicleDataClient.PollFailure failure;
  Row(String id,String name,String value,String base,String search,long at,long ttl){this.id=id;this.actionId=id;this.name=name;this.value=value;this.base=base;this.search=search;this.at=at;this.ttl=ttl;}
 }
 VehicleListView(Activity a,VehicleDataClient client,DuduSettingsUi p,boolean calculated){super(a);this.client=client;this.p=p;this.calculated=calculated;groupMonitors=a.getSharedPreferences("sensor-list",0).getBoolean("group-monitors",true);setOrientation(VERTICAL);
  EditText search=p.input("",t("filter_sensors"));searchInput=search;search.setVisibility(GONE);search.setTag(calculated?"obd-filter-calculated":"obd-filter-sensors");addView(search,new LayoutParams(-1,-2));
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int c,int after){}public void onTextChanged(CharSequence s,int start,int before,int c){filter=s.toString().toLowerCase(Locale.ROOT);filter(true);}public void afterTextChanged(Editable e){}});
  count=text("",16,p.muted);count.setPadding(p.dp(6),p.dp(10),p.dp(6),p.dp(10));count.setTag(calculated?"obd-calculated-count":"obd-sensor-count");addView(count);
  list=new GridView(a){@Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);float width=w/getResources().getDisplayMetrics().density;int columns=width>=700?3:width>=440?2:1;if(getNumColumns()!=columns)setNumColumns(columns);}};
  list.setTag(calculated?"obd-calculated-list":"obd-sensor-list");list.setNumColumns(3);list.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);list.setHorizontalSpacing(p.dp(24));list.setVerticalSpacing(p.dp(18));list.setVerticalScrollBarEnabled(false);list.setPadding(0,0,0,p.dp(8));list.setClipToPadding(false);list.setSelector(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
  adapter=new BaseAdapter(){
   public int getCount(){return shown.size();}public Object getItem(int pos){return shown.get(pos);}
   public long getItemId(int pos){return itemIds.get(shown.get(pos).id);}public boolean hasStableIds(){return true;}
   public View getView(int pos,View reuse,ViewGroup parent){
    FrameLayout card;LinearLayout box;
    if(reuse instanceof FrameLayout){card=(FrameLayout)reuse;box=(LinearLayout)card.getChildAt(0);}
    else{card=new FrameLayout(a);box=p.column();box.setPadding(p.dp(24),p.dp(14),p.dp(24),p.dp(14));box.setBackground(p.ripple(p.card,14));TextView name=text("",21,p.muted);name.setMinLines(2);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);LinearLayout heading=p.row();heading.addView(name,new LinearLayout.LayoutParams(0,-2,1));LinearLayout badges=p.row();heading.addView(badges,new LinearLayout.LayoutParams(-2,-2));box.addView(heading);TextView value=text("",31,p.text);value.setFontFeatureSettings("tnum");value.setSingleLine(true);value.setEllipsize(TextUtils.TruncateAt.END);value.setPadding(0,p.dp(4),0,0);box.addView(value);TextView note=text("",15,p.muted);note.setSingleLine(true);note.setEllipsize(TextUtils.TruncateAt.END);note.setPadding(0,p.dp(3),0,0);box.addView(note);int height=Math.max(p.layoutDp(132),name.getLineHeight()*2+value.getLineHeight()+note.getLineHeight()+p.dp(36));card.addView(box,new FrameLayout.LayoutParams(-1,-1));View corner=p.icon("corner",p.control,17);FrameLayout.LayoutParams cornerParams=new FrameLayout.LayoutParams(p.dp(17),p.dp(17),Gravity.RIGHT|Gravity.BOTTOM);cornerParams.setMargins(0,0,p.dp(8),p.dp(8));card.addView(corner,cornerParams);card.setLayoutParams(new AbsListView.LayoutParams(-1,height));}
    Row row=shown.get(pos);LinearLayout heading=(LinearLayout)box.getChildAt(0);TextView label=(TextView)heading.getChildAt(0);label.setText(row.name);android.graphics.drawable.Drawable gpsIcon=row.id.startsWith("gps_")?a.getDrawable(R.drawable.overview_gps):null;if(gpsIcon!=null)gpsIcon.setBounds(0,0,p.dp(26),p.dp(26));label.setCompoundDrawables(gpsIcon,null,null,null);label.setCompoundDrawablePadding(p.dp(8));if(row.members==null)DashboardFields.badges(a,p,(LinearLayout)heading.getChildAt(1),(calculated?"calc:":"")+row.actionId);else ((LinearLayout)heading.getChildAt(1)).removeAllViews();TextView value=(TextView)box.getChildAt(1);value.setText(row.value);value.setTextColor(row.color);value.setTag("obd-list-value-"+row.id);
    String cardNote=row.failure!=null?SensorPolling.label(row.failure):!calculated&&groupMonitors?compactSource(row):row.note;
    TextView note=(TextView)box.getChildAt(2);
    note.setText(cardNote);
    note.setTextColor(SensorPolling.color(p,row.failure));
    card.setContentDescription(row.name+": "+row.value+". "+cardNote);
    return card;
   }
  };
  list.setOnItemLongClickListener((parent,view,pos,id)->{Row r=shown.get(pos);if(r.members!=null){showMonitor(a,r);return true;}DashboardFields.addMenu(a,p,(calculated?"calc:":"")+r.actionId,r.name,()->adapter.notifyDataSetChanged());return true;});
  list.setAdapter(adapter);list.setOnItemClickListener((v,view,pos,id)->{Row r=shown.get(pos);if(r.members!=null){showMonitor(a,r);return;}if(!calculated){showSources(a,r);return;}TextView detail=text(r.value+"\n\n"+r.note,22,p.text);detail.setTextIsSelectable(true);p.showInformation(r.name,detail,null);});
  addView(list,new LayoutParams(-1,0,1));render();
 }
 void addHeaderActions(LinearLayout header){
  if(!calculated){groupingButton=p.headerIcon("list","",()->{groupMonitors=!groupMonitors;getContext().getSharedPreferences("sensor-list",0).edit().putBoolean("group-monitors",groupMonitors).apply();updateGroupingButton();filter(true);});groupingButton.setTag("obd-group-monitors");updateGroupingButton();addAction(header,groupingButton);}

  if(calculated){View profile=p.headerIcon("adjust",t("profile_short"),()->getContext().startActivity(new Intent(getContext(),SettingsActivity.class).putExtra("settingsCategory",3).putExtra("settingsDetail","obd-calculation")));profile.setTag("obd-calculation-profile");addAction(header,profile);}
  View filterButton=p.headerIcon("search",t("filter_short"),()->{boolean show=searchInput.getVisibility()!=VISIBLE;searchInput.setVisibility(show?VISIBLE:GONE);if(show){searchInput.requestFocus();((android.view.inputmethod.InputMethodManager)getContext().getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(searchInput,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);}else{searchInput.clearFocus();((android.view.inputmethod.InputMethodManager)getContext().getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(searchInput.getWindowToken(),0);}});filterButton.setTag("obd-filter-toggle");addAction(header,filterButton);
 }
 private void addAction(LinearLayout header,View action){LayoutParams lp=new LayoutParams(p.touchTarget(),p.touchTarget());lp.leftMargin=p.dp(8);header.addView(action,lp);}
 private TextView text(String value,int size,int color){return p.text(value,size,color);}
 private String t(String key){int id=getResources().getIdentifier("obd_"+key,"string",getContext().getPackageName());return id==0?key:I18n.t(id);}
 private String sensorName(String id,String fallback){int key=getResources().getIdentifier("obd_"+id,"string",getContext().getPackageName());return key==0?fallback:I18n.t(key);}
 private String calcName(String id){if(id.startsWith("trip_current_"))return (I18n.language(getContext()).equals("ru")?"Эта поездка":"This Trip")+" · "+t("calc_trip_"+id.substring(13));if(id.startsWith("trip_a_")||id.startsWith("trip_b_"))return "Honda Box Trip "+id.substring(5,6).toUpperCase(Locale.US)+" · "+t("calc_trip_"+id.substring(7));return t("calc_"+id);}
 private String number(Double value,String unit){return value==null?"—":String.format(Locale.getDefault(),unit.equals("°")?"%.5f":"%.2f",value)+(unit.isEmpty()?"":" "+unit);}
 private void put(Row row){if(!itemIds.containsKey(row.id))itemIds.put(row.id,nextId++);rows.put(row.id,row);}
 void render(){
  VehicleDataClient.Snapshot s=client.snapshot();long now=SystemClock.elapsedRealtime();String key=client.selectedDeviceId()+"|"+s.demo;
  boolean sourceChanged=!key.equals(sourceKey);if(sourceChanged){sourceKey=key;rows.clear();itemIds.clear();shown.clear();nextId=1;}
  Set<String> currentIds=new HashSet<>();
  if(calculated){for(VehicleDataClient.Calculated c:client.calculated()){currentIds.add(c.id);String name=calcName(c.id);put(new Row(c.id,name,c.id.equals("gps_compass")?CompassDisplay.format(c.value,I18n.language(getContext()).equals("ru")):number(c.value,c.unit),t("quality_"+c.quality)+(c.value==null?" · "+t("requires_"+c.requires):""),name+" "+c.id,c.updatedAt,10000));}}
  else {sensorGroups=SensorGroups.group(s.sensors);for(Map.Entry<String,List<VehicleDataClient.Sensor>> group:sensorGroups.entrySet()){String id=group.getKey();VehicleDataClient.Sensor sensor=SensorGroups.representative(id,group.getValue());currentIds.add(id);VehicleDataClient.Reading r=com.crewbeat.vehicle.api.ReadingSources.select(s.readings,id,now);String name=sensorName(id,sensor.name.replaceFirst(" · ECU [0-9A-F]+$","")),source=r==null?sensor.source:r.source;String value=readingValue(r);StringBuilder search=new StringBuilder(name+" "+id);for(VehicleDataClient.Sensor member:group.getValue())search.append(' ').append(member.id).append(' ').append(member.source);if(r!=null&&!r.id.equals(id))source=(I18n.language(getContext()).equals("ru")?"Резерв: ":"Fallback: ")+source;String sources=group.getValue().size()>1?" · "+group.getValue().size()+(I18n.language(getContext()).equals("ru")?" источника":" sources"):"";Row row=new Row(id,name,value,source+sources,search.toString(),r==null?0:r.updatedAt,r==null?0:r.validFor);row.actionId=id;
    for(VehicleDataClient.Sensor member:group.getValue())
     row.failure=SensorPolling.strongest(row.failure,s.pollFailures.get(member.request));
    if(r!=null&&r.fresh(now)&&Double.isFinite(r.value)&&(s.demo||s.phase==VehicleDataClient.Phase.LIVE)){if(r.unit.equals("yesno"))row.monitorValue=r.value==0;else if(r.unit.equals("noyes")||r.unit.equals("bool"))row.monitorValue=r.value!=0;}put(row);}}

  // The provider owns retained samples; this view must not retain an old catalogue.
  rows.keySet().retainAll(currentIds);itemIds.keySet().removeIf(id->!id.startsWith("monitor:")&&!currentIds.contains(id));
  for(Row row:rows.values()){
   row.color=ReadingAge.color(row.at,now,p.text,p.muted,p.card);
   boolean fresh=row.at>0&&now>=row.at&&now-row.at<=row.ttl&&s.phase==VehicleDataClient.Phase.LIVE;
   row.note=row.base+" · "+t(s.demo?"simulated":row.at==0?"waiting":fresh?"live_reading":"stale")+(row.at>0?" · "+Math.max(0,(now-row.at)/1000)+" s":"");
  }
  filter(sourceChanged);
 }
 private String readingValue(VehicleDataClient.Reading r){if(r==null)return "—";if(r.unit.equals("bool")&&Double.isFinite(r.value))return t(r.value==0?"no":"yes");return !r.text.isEmpty()?r.text:number(r.value,r.unit);}
 void openSensor(Activity a,String id){
  Row row=rows.get(id);
  if(row!=null)showSources(a,row);
 }
 private void showSources(Activity a,Row row){showSources(a,row,null);}
 private void showSources(Activity a,Row row,Dialog parent){LinearLayout body=p.column();VehicleDataClient.Snapshot snapshot=client.snapshot();long now=SystemClock.elapsedRealtime();VehicleDataClient.Reading active=com.crewbeat.vehicle.api.ReadingSources.select(snapshot.readings,row.id,now);List<VehicleDataClient.Sensor> members=sensorGroups.get(row.id);if(members==null)return;boolean ru=I18n.language(a).equals("ru");
  Dialog[] dialog=new Dialog[1];
  SensorPolling.addFailures(p,client,snapshot,body,members,()->{
   dialog[0].dismiss();
   if(parent!=null)parent.dismiss();
   render();
  });
  for(VehicleDataClient.Sensor sensor:members){VehicleDataClient.Reading r=snapshot.readings.get(sensor.id);LinearLayout card=p.column();card.setPadding(p.dp(16),p.dp(12),p.dp(16),p.dp(12));card.setBackground(p.ripple(p.field,12));String source=r==null?sensor.source:r.source;card.addView(text(source,18,p.muted));card.addView(text(readingValue(r),25,p.text));VehicleDataClient.PollFailure issue=snapshot.pollFailures.get(sensor.request);
   String age=issue!=null&&issue.paused()?t("poll_paused"):t(snapshot.demo?"simulated":r==null?"waiting":snapshot.phase==VehicleDataClient.Phase.LIVE&&r.fresh(now)?"live_reading":"stale");if(r!=null)age+=" · "+Math.max(0,(now-r.updatedAt)/1000)+" s";card.addView(text(age,16,p.muted));if(active!=null&&active.id.equals(sensor.id)&&active.fresh(now))card.addView(text(ru?"Используется сейчас":"Currently used",16,p.accent));card.addView(text(sensor.id.equals(row.id)?(ru?"Основной источник":"Primary source"):(ru?"Дополнительный источник ЭБУ":"Additional ECU source"),16,p.muted));card.setOnLongClickListener(v->{DashboardFields.addMenu(a,p,sensor.id,row.name,()->adapter.notifyDataSetChanged());return true;});p.add(body,card);}
  dialog[0]=p.showInformation(row.name,body,null);
 }
 private String compactSource(Row row){return row.base.contains("Honda")?"Honda OBD-II":"OBD-II";}
 private boolean ru(){return I18n.language(getContext()).equals("ru");}
 private void updateGroupingButton(){groupingButton.setSelected(groupMonitors);groupingButton.setAlpha(groupMonitors?1f:.55f);((FrameLayout)groupingButton).getChildAt(0).setBackground(p.icon("list",groupMonitors?p.accent:p.text,28).getBackground());groupingButton.setContentDescription(ru()?(groupMonitors?"Отключить группировку":"Группировать мониторы"):(groupMonitors?"Turn off grouping":"Group monitors"));if(android.os.Build.VERSION.SDK_INT>=26)groupingButton.setTooltipText(groupingButton.getContentDescription());}
 private String monitorName(String code){String[] codes={"CCM","FUEL","MIS","EGR","HTR","O2S","CAT","HCAT","EVAP","AIR","ACRF"};String[] en={"Components","Fuel system","Misfire","EGR system","Oxygen sensor heater","Oxygen sensor","Catalyst","Heated catalyst","Evaporative system","Secondary air","A/C refrigerant"};String[] rs={"Компоненты","Топливная система","Пропуски зажигания","Система EGR","Нагреватель кислородного датчика","Кислородный датчик","Катализатор","Подогреваемый катализатор","Система EVAP","Вторичный воздух","Хладагент кондиционера"};for(int i=0;i<codes.length;i++)if(codes[i].equals(code))return (ru()?rs:en)[i];return code;}
 private void showMonitor(Activity a,Row group){
  LinearLayout body=p.column();
  Dialog[] dialog=new Dialog[1];
  List<VehicleDataClient.Sensor> sources=new ArrayList<>();
  for(Row member:group.members)sources.addAll(sensorGroups.get(member.id));
  SensorPolling.addFailures(p,client,client.snapshot(),body,sources,()->{dialog[0].dismiss();render();});
  for(Row member:group.members){LinearLayout card=p.column();card.setPadding(p.dp(16),p.dp(12),p.dp(16),p.dp(12));card.setBackground(p.ripple(p.field,12));String phase=member.id.startsWith("sae_41_")?(ru()?"Текущая поездка":"This drive cycle"):(ru()?"После сброса ошибок":"Since codes cleared");String status=member.id.endsWith("SUP")?(ru()?"Поддерживается":"Supported"):member.id.endsWith("ENA")?(ru()?"Включён":"Enabled"):member.id.endsWith("RDY")?(ru()?"Готов":"Ready"):(ru()?"Завершён":"Completed");card.addView(text(phase+" · "+status,18,p.muted));card.addView(text(member.value,25,member.color));card.addView(text(member.failure==null?member.note:SensorPolling.label(member.failure),15,SensorPolling.color(p,member.failure)));
   card.setOnClickListener(v->showSources(a,member,dialog[0]));card.setOnLongClickListener(v->{DashboardFields.addMenu(a,p,member.actionId,member.name,()->adapter.notifyDataSetChanged());return true;});p.add(body,card);}dialog[0]=p.showInformation(group.name,body,null);}
 private String monitorSummary(List<Row> members,boolean drive){Boolean available=null,complete=null;for(Row member:members){if(member.id.startsWith(drive?"sae_41_":"sae_01_")){if(member.id.endsWith(drive?"ENA":"SUP"))available=member.monitorValue;else if(member.id.endsWith(drive?"CMPL":"RDY"))complete=member.monitorValue;}}int state=SensorGroups.monitorState(available,complete);if(state==0)return ru()?(drive?"Не активен":"Не поддерживается"):(drive?"Inactive":"Not supported");if(state==1)return ru()?(drive?"Не завершён":"Не готов"):(drive?"Incomplete":"Not ready");if(state==2)return ru()?(drive?"Завершён":"Готов"):(drive?"Completed":"Ready");if(state==3)return ru()?(drive?"Активен":"Поддерживается"):(drive?"Enabled":"Supported");return ru()?"Нет данных":"No data";}
 private List<Row> displayRows(){if(calculated||!groupMonitors)return new ArrayList<>(rows.values());List<Row> result=new ArrayList<>();Map<String,List<Row>> monitors=new LinkedHashMap<>();for(Row row:rows.values()){String code=SensorGroups.monitor(row.id);if(code!=null)monitors.computeIfAbsent(code,k->new ArrayList<>()).add(row);}
  Set<String> added=new HashSet<>();for(Row row:rows.values()){String code=SensorGroups.monitor(row.id);if(code==null){result.add(row);continue;}if(!added.add(code))continue;List<Row> members=monitors.get(code);String name=monitorName(code),search=name;for(Row member:members)search+=" "+member.search;boolean sinceClear=false;for(Row member:members)if(member.id.startsWith("sae_01_"))sinceClear=true;String summary=monitorSummary(members,!sinceClear);Row group=new Row("monitor:"+code,name,summary,"",search+" "+summary,0,0);group.members=members;
   for(Row member:members)group.failure=SensorPolling.strongest(group.failure,member.failure);
   group.note=(ru()?"Поездка: ":"Drive cycle: ")+monitorSummary(members,true);if(!sinceClear)group.note=ru()?"Текущая поездка":"This drive cycle";group.color=p.text;if(!itemIds.containsKey(group.id))itemIds.put(group.id,nextId++);result.add(group);}return result;}
 private void filter(boolean userChanged){
  List<Row> display=displayRows();List<Row> next=new ArrayList<>();
  for(Row row:display)if(filter.isEmpty()||row.search.toLowerCase(Locale.ROOT).contains(filter)
    ||row.failure!=null&&SensorPolling.label(row.failure).toLowerCase(Locale.ROOT).contains(filter))next.add(row);
  boolean structural=shown.size()!=next.size();if(!structural)for(int i=0;i<next.size();i++)if(!shown.get(i).id.equals(next.get(i).id)){structural=true;break;}
  int first=list==null?0:list.getFirstVisiblePosition();String anchor=first<shown.size()?shown.get(first).id:null;int top=list==null||list.getChildCount()==0?0:list.getChildAt(0).getTop();
  shown.clear();shown.addAll(next);if(count!=null)count.setText(shown.size()+" / "+display.size()+" · "+t(calculated?"calculated":"supported_readings"));
  if(adapter==null)return;
  if(structural||userChanged){adapter.notifyDataSetChanged();if(userChanged)list.setSelection(0);else if(anchor!=null)for(int i=0;i<shown.size();i++)if(shown.get(i).id.equals(anchor)){restoreAnchor(i,top);break;}}
  else for(int i=0;i<list.getChildCount();i++){int position=first+i;if(position<shown.size())adapter.getView(position,list.getChildAt(i),list);}
 }
}
