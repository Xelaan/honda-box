package com.crewbeat.hondabox;
import android.app.*;import android.content.*;import android.view.*;import android.widget.*;import java.util.*;
final class DashboardFields {
 private static final String TRIP_DISTANCES="calc:trip_current_distance|calc:trip_a_distance|calc:trip_b_distance";
 static LinkedHashSet<String> defaults(String target){return new LinkedHashSet<>(Arrays.asList(((target.equals("engine")?"":TRIP_DISTANCES+"|")+(target.equals("engine")?"rpm|coolant|voltage|intake|load|short_trim|long_trim|throttle|maf|map|advance|runtime":"rpm|speed|coolant|calc:consumption|calc:trip_current_consumption|calc:tank_remaining|calc:fuel_possible|calc:tank_range|voltage|calc:odometer")).split("\\|")));}
 static LinkedHashSet<String> read(Context c,String target){
  SharedPreferences prefs=c.getSharedPreferences(target,0);String saved=prefs.getString("fields",null);
  LinkedHashSet<String> fields=saved==null?defaults(target):saved.isEmpty()?new LinkedHashSet<>():new LinkedHashSet<>(Arrays.asList(saved.split("\\|")));
  if(!prefs.getBoolean("driving-priorities-v2",false)){
   if(target.equals("overview"))fields.removeAll(Arrays.asList("calc:trip_a_consumption","calc:trip_b_consumption","calc:trip_a_average","calc:range","runtime"));
   LinkedHashSet<String> ordered=defaults(target);ordered.addAll(fields);fields=ordered;
   prefs.edit().putString("fields",android.text.TextUtils.join("|",fields)).putBoolean("trip-distance-first-v1",true).putBoolean("driving-priorities-v2",true).apply();
  }
  if(!prefs.getBoolean("conditional-mil-v1",false)){
   // Remove the former default only when the saved layout still matches it.
   LinkedHashSet<String> previous=defaults(target);
   if(!fields.contains("calc:fuel_possible"))previous.remove("calc:fuel_possible");
   if(target.equals("engine")){previous.addAll(Arrays.asList(TRIP_DISTANCES.split("\\|")));}
   previous.add("sae_01_MIL");
   if(fields.equals(previous))fields.remove("sae_01_MIL");
   prefs.edit().putString("fields",android.text.TextUtils.join("|",fields)).putBoolean("conditional-mil-v1",true).apply();
  }
  if(target.equals("engine")&&!prefs.getBoolean("engine-no-trips-v1",false)){
   fields.removeIf(id->id.startsWith("calc:trip_"));
   prefs.edit().putString("fields",android.text.TextUtils.join("|",fields)).putBoolean("engine-no-trips-v1",true).apply();
  }
  if(target.equals("overview")&&!prefs.getBoolean("cu2-level-v1",false)){
   // Insert once next to the tank without resetting the owner's choices or sort order.
   if(!fields.isEmpty()&&!fields.contains("calc:fuel_possible")){
    LinkedHashSet<String> ordered=new LinkedHashSet<>();
    for(String item:fields){ordered.add(item);if(item.equals("calc:tank_remaining"))ordered.add("calc:fuel_possible");}
    ordered.add("calc:fuel_possible");fields=ordered;
   }
   prefs.edit().putString("fields",android.text.TextUtils.join("|",fields)).putBoolean("cu2-level-v1",true).apply();
  }
  return fields;
 }
 static void save(Context c,String target,Set<String> fields){c.getSharedPreferences(target,0).edit().putString("fields",android.text.TextUtils.join("|",fields)).apply();VehicleDataAccess.get(c);}
 private static String name(String target){return I18n.t(target.equals("engine")?R.string.obd_engine:R.string.obd_overview);}
 static void addMenu(Activity a,DuduSettingsUi ui,String id,String title,Runnable changed){
  showMenu(a,ui,null,id,title,changed);
 }
 static void showMenu(Activity a,DuduSettingsUi ui,String removeFrom,String id,String title,Runnable changed){
  LinearLayout body=ui.column();
  final Dialog[] dialog={null};
  Runnable done=()->{dialog[0].dismiss();changed.run();};
  boolean ru=I18n.russian();
  if(removeFrom!=null){
   String label=name(removeFrom);
   ui.add(body,ui.button(ru?"Убрать из раздела «"+label+"»":"Remove from "+label,false,()->{
    Set<String> fields=read(a,removeFrom);fields.remove(id);save(a,removeFrom,fields);done.run();
   }));
  }else for(String target:new String[]{"overview","engine"}){
   boolean added=read(a,target).contains(id);
   String label=name(target);
   String action=ru?(added?"Уже в разделе «":"Добавить в раздел «")+label+"»":(added?"Already in ":"Add to ")+label;
   Button button=ui.button(action,false,()->{
    Set<String> fields=read(a,target);fields.add(id);save(a,target,fields);done.run();
   });
   setAvailable(ui,button,!added);ui.add(body,button);
  }
  String widgetId=MiniWidgetData.widgetId(id);
  if(widgetId!=null)ui.add(body,widgetButton(a,ui,widgetId,done));
  dialog[0]=ui.show(title,body,null);
 }
 private static void setAvailable(DuduSettingsUi ui,Button button,boolean available){
  button.setEnabled(available);
  if(!available){button.setTextColor(ui.muted);button.setAlpha(.72f);}
 }
 private static Button widgetButton(Activity a,DuduSettingsUi ui,String id,Runnable done){
  List<String> fields=MiniWidget.selectedFields(a);
  boolean added=fields.contains(id),full=fields.size()>=MiniWidget.MAX;
  String label=I18n.t(added?R.string.mini_in_widget:full?R.string.mini_full:R.string.mini_add_to_widget);
  if(full&&!added)label+=" ("+fields.size()+"/"+MiniWidget.MAX+")";
  Button button=ui.button(label,false,()->{
   if(MiniWidget.addField(a,id)){
    boolean enabled=MiniWidget.enabled(a);
    if(enabled&&ProbeState.INSTANCE.overlaySnapshot().running)MiniWidgetOverlay.request(a,null);
    Toast.makeText(a,I18n.t(enabled?R.string.mini_added:R.string.mini_added_off),enabled?Toast.LENGTH_SHORT:Toast.LENGTH_LONG).show();
   }
   done.run();
  });
  button.setTag("sensor-add-widget");
  setAvailable(ui,button,!added&&!full);
  return button;
 }
 static void badges(Context c,DuduSettingsUi ui,LinearLayout host,String id){
  boolean overview=read(c,"overview").contains(id),engine=read(c,"engine").contains(id);
  String widgetId=MiniWidgetData.widgetId(id);
  boolean widget=widgetId!=null&&MiniWidget.selectedFields(c).contains(widgetId);
  // The grid rebinds visible cards every 500 ms. Reuse unchanged icons across value updates.
  int mask=(overview?1:0)|(engine?2:0)|(widget?4:0);
  if(Integer.valueOf(mask).equals(host.getTag())&&host.getChildCount()==Integer.bitCount(mask))return;
  host.removeAllViews();host.setTag(mask);
  if(overview)badge(ui,host,"vehicle",name("overview"));
  if(engine)badge(ui,host,"engine",name("engine"));
  if(widget)badge(ui,host,"widget",I18n.t(R.string.mini_title));
 }
 private static void badge(DuduSettingsUi ui,LinearLayout host,String iconName,String label){
  View icon=ui.icon(iconName,ui.muted,18);icon.setContentDescription(label);
  LinearLayout.LayoutParams spacing=new LinearLayout.LayoutParams(ui.dp(22),ui.dp(22));
  if(host.getChildCount()>0)spacing.leftMargin=ui.dp(8);
  host.addView(icon,spacing);
 }
}
