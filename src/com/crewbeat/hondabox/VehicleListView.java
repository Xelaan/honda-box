package com.crewbeat.hondabox;
import android.app.*;import android.content.*;import android.os.SystemClock;import android.text.*;import android.view.*;import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** Stable rows retain their positions while values age or the adapter reconnects. */
final class VehicleListView extends LinearLayout {
 private final VehicleDataClient client;private final DuduSettingsUi p;private final boolean calculated;
 private final LinkedHashMap<String,Row> rows=new LinkedHashMap<>();private final List<Row> shown=new ArrayList<>();
 private final Map<String,Long> itemIds=new HashMap<>();private long nextId=1;
 private final BaseAdapter adapter;private final GridView list;private final EditText searchInput;private String filter="",sourceKey="";private TextView count;
 static final class Position {final String filter;final android.os.Parcelable grid;final boolean open;Position(String filter,android.os.Parcelable grid,boolean open){this.filter=filter;this.grid=grid;this.open=open;}}
 Position savePosition(){return new Position(filter,list.onSaveInstanceState(),searchInput.getVisibility()==VISIBLE);}
 void restorePosition(Position position){searchInput.setText(position.filter);searchInput.setVisibility(position.open?VISIBLE:GONE);if(position.grid!=null)list.onRestoreInstanceState(position.grid);}
 private void restoreAnchor(int first,int top){list.post(()->{if(first<shown.size())list.smoothScrollToPositionFromTop(first,top,0);});}
 private static final class Row {
  final String id,name,value,base,search;final long at,ttl;String note;int color;
  Row(String id,String name,String value,String base,String search,long at,long ttl){this.id=id;this.name=name;this.value=value;this.base=base;this.search=search;this.at=at;this.ttl=ttl;}
 }
 VehicleListView(Activity a,VehicleDataClient client,DuduSettingsUi p,boolean calculated){super(a);this.client=client;this.p=p;this.calculated=calculated;setOrientation(VERTICAL);
  EditText search=p.input("",t("filter_sensors"));searchInput=search;search.setVisibility(GONE);search.setTag(calculated?"obd-filter-calculated":"obd-filter-sensors");addView(search,new LayoutParams(-1,-2));
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int c,int after){}public void onTextChanged(CharSequence s,int start,int before,int c){filter=s.toString().toLowerCase(Locale.ROOT);filter(true);}public void afterTextChanged(Editable e){}});
  count=text("",16,p.muted);count.setPadding(p.dp(6),p.dp(10),p.dp(6),p.dp(10));count.setTag(calculated?"obd-calculated-count":"obd-sensor-count");addView(count);
  list=new GridView(a){@Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);float width=w/getResources().getDisplayMetrics().density;int columns=width>=700?3:width>=440?2:1;if(getNumColumns()!=columns)setNumColumns(columns);}};
  list.setTag(calculated?"obd-calculated-list":"obd-sensor-list");list.setNumColumns(3);list.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);list.setHorizontalSpacing(p.dp(24));list.setVerticalSpacing(p.dp(18));list.setVerticalScrollBarEnabled(false);list.setPadding(0,0,0,p.dp(8));list.setClipToPadding(false);list.setSelector(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
  adapter=new BaseAdapter(){
   public int getCount(){return shown.size();}public Object getItem(int pos){return shown.get(pos);}
   public long getItemId(int pos){return itemIds.get(shown.get(pos).id);}public boolean hasStableIds(){return true;}
   public View getView(int pos,View reuse,ViewGroup parent){
    LinearLayout box;
    if(reuse instanceof LinearLayout)box=(LinearLayout)reuse;
    else{box=p.column();box.setPadding(p.dp(24),p.dp(14),p.dp(24),p.dp(14));box.setBackground(p.ripple(p.card,14));TextView name=text("",21,p.muted);name.setMinLines(2);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);box.addView(name);TextView value=text("",31,p.text);value.setFontFeatureSettings("tnum");value.setSingleLine(true);value.setEllipsize(TextUtils.TruncateAt.END);value.setPadding(0,p.dp(4),0,0);box.addView(value);TextView note=text("",15,p.muted);note.setSingleLine(true);note.setEllipsize(TextUtils.TruncateAt.END);note.setPadding(0,p.dp(3),0,0);box.addView(note);int height=Math.max(p.layoutDp(132),name.getLineHeight()*2+value.getLineHeight()+note.getLineHeight()+p.dp(36));box.setLayoutParams(new AbsListView.LayoutParams(-1,height));}
    Row row=shown.get(pos);((TextView)box.getChildAt(0)).setText(row.name);TextView value=(TextView)box.getChildAt(1);value.setText(row.value);value.setTextColor(row.color);value.setTag("obd-list-value-"+row.id);((TextView)box.getChildAt(2)).setText(row.note);box.setContentDescription(row.name+": "+row.value+". "+row.note);return box;
   }
  };
  list.setAdapter(adapter);list.setOnItemClickListener((v,view,pos,id)->{Row r=shown.get(pos);TextView detail=text(r.value+"\n\n"+r.note,22,p.text);detail.setTextIsSelectable(true);p.showInformation(r.name,detail,null);});
  addView(list,new LayoutParams(-1,0,1));render();
 }
 void addHeaderActions(LinearLayout header){
  if(calculated){Button profile=p.button(t("profile_short"),false,()->getContext().startActivity(new Intent(getContext(),SettingsActivity.class).putExtra("settingsCategory",3).putExtra("settingsDetail","obd-calculation")));profile.setTag("obd-calculation-profile");addAction(header,profile);for(String trip:new String[]{"A","B"}){Button reset=p.button(t("reset_short")+" "+trip,false,()->confirmReset(trip));reset.setTag("obd-reset-"+trip);addAction(header,reset);}}
  ImageButton filterButton=p.iconButton("search",t("filter_short"),()->{boolean show=searchInput.getVisibility()!=VISIBLE;searchInput.setVisibility(show?VISIBLE:GONE);if(show){searchInput.requestFocus();((android.view.inputmethod.InputMethodManager)getContext().getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(searchInput,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);}else{searchInput.clearFocus();((android.view.inputmethod.InputMethodManager)getContext().getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(searchInput.getWindowToken(),0);}});filterButton.setTag("obd-filter-toggle");addAction(header,filterButton);
 }
 private void addAction(LinearLayout header,View action){LayoutParams lp=new LayoutParams(action instanceof ImageButton?p.touchTarget():-2,action instanceof ImageButton?p.touchTarget():-2);lp.leftMargin=p.dp(8);header.addView(action,lp);}
 private void confirmReset(String trip){LinearLayout body=p.column();p.add(body,p.text(t("reset_trip_note"),20,p.text));LinearLayout actions=p.row();final Dialog[] dialog={null};actions.addView(p.button(I18n.t(R.string.ui_cancel),false,()->dialog[0].dismiss()),new LayoutParams(0,-2,1));Button reset=p.button(t("reset"),true,()->{client.resetLocalTrip(trip);dialog[0].dismiss();render();});LayoutParams rp=new LayoutParams(0,-2,1);rp.leftMargin=p.dp(12);actions.addView(reset,rp);body.addView(actions);dialog[0]=p.show(t("reset_trip")+" "+trip,body,null);}
 private TextView text(String value,int size,int color){return p.text(value,size,color);}
 private String t(String key){int id=getResources().getIdentifier("obd_"+key,"string",getContext().getPackageName());return id==0?key:I18n.t(id);}
 private String sensorName(String id,String fallback){int key=getResources().getIdentifier("obd_"+id,"string",getContext().getPackageName());return key==0?fallback:I18n.t(key);}
 private String calcName(String id){if(id.startsWith("trip_a_")||id.startsWith("trip_b_"))return "Honda Box Trip "+id.substring(5,6).toUpperCase(Locale.US)+" · "+t("calc_trip_"+id.substring(7));return t("calc_"+id);}
 private String number(Double value,String unit){return value==null?"—":String.format(Locale.getDefault(),"%.2f",value)+(unit.isEmpty()?"":" "+unit);}
 private void put(Row row){if(!itemIds.containsKey(row.id))itemIds.put(row.id,nextId++);rows.put(row.id,row);}
 void render(){
  VehicleDataClient.Snapshot s=client.snapshot();long now=SystemClock.elapsedRealtime();String key=client.selectedDeviceId()+"|"+s.demo;
  boolean sourceChanged=!key.equals(sourceKey);if(sourceChanged){sourceKey=key;rows.clear();itemIds.clear();shown.clear();nextId=1;}
  Set<String> currentIds=new HashSet<>();
  if(calculated){for(VehicleDataClient.Calculated c:client.calculated()){currentIds.add(c.id);String name=calcName(c.id);put(new Row(c.id,name,number(c.value,c.unit),t("quality_"+c.quality)+(c.value==null?" · "+t("requires_"+c.requires):""),name+" "+c.id,c.updatedAt,10000));}}
  else for(VehicleDataClient.Sensor sensor:s.sensors){currentIds.add(sensor.id);VehicleDataClient.Reading r=s.readings.get(sensor.id);String name=sensorName(sensor.id,sensor.name),source=r==null?sensor.source:r.source;String value=r==null?"—":!r.text.isEmpty()?r.text:number(r.value,r.unit);put(new Row(sensor.id,name,value,source,name+" "+sensor.id+" "+source,r==null?0:r.updatedAt,r==null?0:r.validFor));}
  // The provider owns retained samples; this view must not retain an old catalogue.
  rows.keySet().retainAll(currentIds);itemIds.keySet().retainAll(currentIds);
  for(Row row:rows.values()){
   row.color=ReadingAge.color(row.at,now,p.text,p.muted,p.card);
   boolean fresh=row.at>0&&now>=row.at&&now-row.at<=row.ttl&&s.phase==VehicleDataClient.Phase.LIVE;
   row.note=row.base+" · "+t(s.demo?"simulated":row.at==0?"waiting":fresh?"live_reading":"stale")+(row.at>0?" · "+Math.max(0,(now-row.at)/1000)+" s":"");
  }
  filter(sourceChanged);
 }
 private void filter(boolean userChanged){
  List<Row> next=new ArrayList<>();for(Row row:rows.values())if(row.search.toLowerCase(Locale.ROOT).contains(filter))next.add(row);
  boolean structural=shown.size()!=next.size();if(!structural)for(int i=0;i<next.size();i++)if(!shown.get(i).id.equals(next.get(i).id)){structural=true;break;}
  int first=list==null?0:list.getFirstVisiblePosition();String anchor=first<shown.size()?shown.get(first).id:null;int top=list==null||list.getChildCount()==0?0:list.getChildAt(0).getTop();
  shown.clear();shown.addAll(next);if(count!=null)count.setText(shown.size()+" / "+rows.size()+" · "+t(calculated?"calculated":"supported_readings"));
  if(adapter==null)return;
  if(structural||userChanged){adapter.notifyDataSetChanged();if(userChanged)list.setSelection(0);else if(anchor!=null)for(int i=0;i<shown.size();i++)if(shown.get(i).id.equals(anchor)){restoreAnchor(i,top);break;}}
  else for(int i=0;i<list.getChildCount();i++){int position=first+i;if(position<shown.size())adapter.getView(position,list.getChildAt(i),list);}
 }
}
