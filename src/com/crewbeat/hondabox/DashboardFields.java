package com.crewbeat.hondabox;
import android.app.*;import android.content.*;import android.view.*;import android.widget.*;import java.util.*;
final class DashboardFields {
 private static final String TRIP_DISTANCES="calc:trip_current_distance|calc:trip_a_distance|calc:trip_b_distance";
 static LinkedHashSet<String> defaults(String target){return new LinkedHashSet<>(Arrays.asList(((target.equals("engine")?"":TRIP_DISTANCES+"|")+(target.equals("engine")?"rpm|coolant|voltage|intake|load|short_trim|long_trim|throttle|maf|map|advance|runtime":"rpm|speed|coolant|calc:consumption|calc:trip_current_consumption|calc:tank_remaining|calc:tank_range|voltage|calc:odometer")).split("\\|")));}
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
   if(target.equals("engine")){previous.addAll(Arrays.asList(TRIP_DISTANCES.split("\\|")));}
   previous.add("sae_01_MIL");
   if(fields.equals(previous))fields.remove("sae_01_MIL");
   prefs.edit().putString("fields",android.text.TextUtils.join("|",fields)).putBoolean("conditional-mil-v1",true).apply();
  }
  if(target.equals("engine")&&!prefs.getBoolean("engine-no-trips-v1",false)){
   fields.removeIf(id->id.startsWith("calc:trip_"));
   prefs.edit().putString("fields",android.text.TextUtils.join("|",fields)).putBoolean("engine-no-trips-v1",true).apply();
  }
  return fields;
 }
 static void save(Context c,String target,Set<String> fields){c.getSharedPreferences(target,0).edit().putString("fields",android.text.TextUtils.join("|",fields)).apply();VehicleDataAccess.get(c);}
 static String name(Context c,String target){boolean ru=I18n.language(c).equals("ru");return target.equals("engine")?(ru?"Двигатель":"Engine"):(ru?"Обзор":"Overview");}
 static void addMenu(Activity a,DuduSettingsUi ui,String id,String title,Runnable changed){LinearLayout body=ui.column();final Dialog[] dialog={null};boolean ru=I18n.language(a).equals("ru");for(String target:new String[]{"overview","engine"}){boolean added=read(a,target).contains(id);Button button=ui.button((added?(ru?"Уже добавлено: ":"Already added: "):(ru?"Добавить: ":"Add to: "))+name(a,target),false,()->{Set<String> fields=read(a,target);fields.add(id);save(a,target,fields);dialog[0].dismiss();changed.run();});button.setEnabled(!added);ui.add(body,button);}dialog[0]=ui.show(title,body,null);}
 static void removeMenu(Activity a,DuduSettingsUi ui,String target,String id,String title,Runnable changed){final Dialog[] dialog={null};Button button=ui.button((I18n.language(a).equals("ru")?"Удалить из: ":"Remove from: ")+name(a,target),false,()->{Set<String> fields=read(a,target);fields.remove(id);save(a,target,fields);dialog[0].dismiss();changed.run();});dialog[0]=ui.show(title,button,null);}
 static void badges(Context c,DuduSettingsUi ui,LinearLayout host,String id){host.removeAllViews();for(String target:new String[]{"overview","engine"})if(read(c,target).contains(id)){View icon=ui.icon(target.equals("engine")?"engine":"vehicle",ui.muted,18);icon.setContentDescription(name(c,target));LinearLayout.LayoutParams spacing=new LinearLayout.LayoutParams(ui.dp(22),ui.dp(22));if(host.getChildCount()>0)spacing.leftMargin=ui.dp(8);host.addView(icon,spacing);}}
}
