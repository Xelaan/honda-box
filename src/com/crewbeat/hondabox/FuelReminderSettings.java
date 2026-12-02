package com.crewbeat.hondabox;
import android.app.*;import android.content.*;import android.os.*;import android.provider.Settings;import android.net.Uri;import android.widget.*;
final class FuelReminderSettings {
 static void show(Activity a,DuduSettingsUi ui){boolean ru=I18n.language(a).equals("ru");SharedPreferences prefs=a.getSharedPreferences("gps",0);LinearLayout body=ui.column();
  ui.add(body,ui.text(ru?"Оверлеи появляются поверх других приложений, в том числе в движении. Включите фоновую геолокацию для определения остановок на АЗС.":"Overlays appear above other apps, including while driving. Enable background location for station-stop detection.",18,ui.muted));
  String[] keys={"refuel","range100","range50","rangeCard"};String[] labels=ru?new String[]{"Спрашивать о заправке после остановки на АЗС","Запас хода меньше 100 км","Запас хода меньше 50 км","Карточка малого запаса хода в обзоре"}:new String[]{"Ask about refuelling after a station stop","Range below 100 km","Range below 50 km","Low-range card on Overview"};
  for(int i=0;i<keys.length;i++){final String key=keys[i];ui.toggleRow(body,"fuel-reminder-"+key,labels[i],prefs.getBoolean(key,false),null,on->{prefs.edit().putBoolean(key,on).apply();if(on)BackgroundSettings.open(a);});}
  ui.add(body,ui.text(ru?"Каждый порог показывается один раз. Запись заправки с запасом хода больше 100 км включает напоминания заново. Требуется настроенный расчётный бак.":"Each threshold alerts once. Recording a refill that raises range above 100 km re-arms alerts. Requires a configured calculated tank.",17,ui.muted));
  ui.add(body,ui.button(ru?"Разрешить показ поверх приложений":"Overlay permission",false,()->a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+a.getPackageName())))));
  ui.add(body,ui.button(ru?"Страны: базы АЗС":"Country station databases",false,()->StationSettings.show(a,ui)));
  ui.show(ru?"Напоминания о топливе":"Fuel reminders",body,null);
 }
}
