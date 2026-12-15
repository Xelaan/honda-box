package com.crewbeat.hondabox;
import android.content.*;import android.graphics.PixelFormat;import android.os.*;import android.provider.Settings;import android.view.*;import android.widget.*;import com.crewbeat.vehicle.api.*;import java.util.*;
/** Background-service-owned trip summary; no additional vehicle polling. */
final class TripSummaryOverlay {
 private final Context c;private final VehicleDataClient client;private final TripEndDetector detector;private final SharedPreferences history;
 private final HandlerThread thread=new HandlerThread("TripSummary");private Handler worker;private volatile boolean running;
 private static final Handler main=new Handler(Looper.getMainLooper());private static boolean preview;private static View window;private static Context owner;
 TripSummaryOverlay(Context context){
  c=context;client=VehicleDataAccess.get(c);
  history=c.getSharedPreferences("trip-summary-runtime",Context.MODE_PRIVATE);
  detector=new TripEndDetector(history.getLong("shownTrip",-1));
 }
 void start(){running=true;thread.start();worker=new Handler(thread.getLooper());worker.post(tick);}
 void close(){running=false;if(worker!=null){worker.removeCallbacksAndMessages(null);thread.quitSafely();}main.post(TripSummaryOverlay::hide);}
 private final Runnable tick=new Runnable(){public void run(){if(!running)return;try{check();}catch(RuntimeException ignored){}if(running)worker.postDelayed(this,10000);}};
 private void check(){
  if(!c.getSharedPreferences("gps",0).getBoolean("tripSummary",false)){
   detector.reset();main.post(TripSummaryOverlay::hideAutomatic);return;
  }
  VehicleDataClient.TripActivity activity=client.tripActivity();
  long now=SystemClock.elapsedRealtime();
  if(activity==null||TripEndDetector.active(activity,now))main.post(TripSummaryOverlay::hideAutomatic);
  if(!detector.update(activity,now))return;
  Double minutes=null,km=null,cost=null;String currency="";
  for(VehicleDataClient.Calculated x:client.calculated()){
   if(x.id.equals("trip_current_time"))minutes=x.value;
   if(x.id.equals("trip_current_distance"))km=x.value;
   if(x.id.equals("trip_current_cost")){cost=x.value;currency=x.unit;}
  }
  if(minutes==null||minutes<=0||km==null)return;
  final Double m=minutes,d=km,p=cost;final String unit=currency;
  main.post(()->{
   if(!running||!c.getSharedPreferences("gps",0).getBoolean("tripSummary",false)
     ||history.getLong("shownTrip",-1)==activity.tripId)return;
   VehicleDataClient.TripActivity current=client.tripActivity();
   if(!TripEndDetector.stillStopped(activity,current,SystemClock.elapsedRealtime()))return;
   if(show(c,m,d,p,unit,false)){
    detector.markShown(activity.tripId);
    history.edit().putLong("shownTrip",activity.tripId).apply();
    ProbeState.INSTANCE.log(activity.live?"TRIP SUMMARY: confirmed engine stop":"TRIP SUMMARY: parked and OBD offline for 60 seconds");
   }
  });
 }
 private static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
 private static void hideAutomatic(){if(!preview)hide();}
 static void hide(){if(window!=null){try{((WindowManager)owner.getSystemService(Context.WINDOW_SERVICE)).removeViewImmediate(window);}catch(RuntimeException ignored){}window=null;owner=null;}}
 static boolean show(Context context,Double minutes,Double km,Double cost,String currency,boolean demo){
  Context c=context.getApplicationContext();if(!Settings.canDrawOverlays(c))return false;hide();preview=demo;boolean ru=I18n.language(c).equals("ru");ThemeSettings.Palette p=ThemeSettings.resolve(c).palette;
  LinearLayout box=new LinearLayout(c);box.setOrientation(1);box.setPadding(dp(c,24),dp(c,18),dp(c,24),dp(c,20));android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(p.card);bg.setCornerRadius(dp(c,18));box.setBackground(bg);
  LinearLayout header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);TextView title=text(c,(demo?(ru?"Демо · ":"Demo · "):"")+(ru?"Поездка завершена":"Trip completed"),24,p.text);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));Button close=new Button(c);close.setText("×");close.setTextSize(36);close.setPadding(0,0,0,0);close.setContentDescription(ru?"Закрыть":"Dismiss");close.setTextColor(p.text);close.setBackgroundColor(android.graphics.Color.TRANSPARENT);close.setOnClickListener(v->hide());header.addView(close,new LinearLayout.LayoutParams(dp(c,64),dp(c,64)));box.addView(header);
  LinearLayout row=new LinearLayout(c);String[] labels=ru?new String[]{"Время","Расстояние","Стоимость топлива · оценка"}:new String[]{"Duration","Distance","Fuel cost · estimate"};long total=Math.max(0,Math.round(minutes==null?0:minutes*60));String duration=String.format(Locale.getDefault(),"%d:%02d:%02d",total/3600,total/60%60,total%60);String[] data={duration,km==null?"—":String.format(Locale.getDefault(),"%.1f km",km),cost==null?"—":String.format(Locale.getDefault(),"%.2f %s",cost,currency)};
  for(int i=0;i<3;i++){LinearLayout col=new LinearLayout(c);col.setOrientation(1);col.setPadding(0,dp(c,8),dp(c,12),dp(c,8));col.addView(text(c,labels[i],15,p.muted));TextView value=text(c,data[i],28,p.text);value.setSingleLine(true);col.addView(value);row.addView(col,new LinearLayout.LayoutParams(0,-2,1));}box.addView(row);if(cost==null)box.addView(text(c,ru?"Для стоимости задайте цену топлива в параметрах расчётов.":"Set a fuel price in calculation settings to show cost.",15,p.muted));
  box.setOnTouchListener((v,event)->{if(event.getAction()==MotionEvent.ACTION_OUTSIDE){hide();return true;}return false;});
  try{WindowManager.LayoutParams lp=new WindowManager.LayoutParams(Math.min(c.getResources().getDisplayMetrics().widthPixels-dp(c,32),dp(c,740)),-2,Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,PixelFormat.TRANSLUCENT);lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;lp.y=dp(c,24);((WindowManager)c.getSystemService(Context.WINDOW_SERVICE)).addView(box,lp);window=box;owner=c;main.postDelayed(()->{if(window==box)hide();},30000);return true;}catch(RuntimeException ignored){hide();return false;}
 }
 private static TextView text(Context c,String value,int size,int color){TextView t=new TextView(c);t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;}
 static void settings(android.app.Activity a,DuduSettingsUi ui){boolean ru=I18n.language(a).equals("ru");android.content.SharedPreferences prefs=a.getSharedPreferences("gps",0);LinearLayout body=ui.column();ui.add(body,ui.text(ru?"Итоги показываются один раз после подтверждённой остановки двигателя. Если перед потерей связи с OBD машина стояла и GPS не обновлялся хотя бы 5 секунд, приложение ждёт минуту. Движение или восстановление связи отменяет уведомление.":"Show one summary per trip after the engine stops. If OBD disconnects while stopped and GPS was silent for at least 5 seconds beforehand, wait one minute. Movement or reconnection cancels the alert.",18,ui.muted));ui.toggleRow(body,"trip-summary-enabled",ru?"Показывать итоги поездки":"Show trip summary",prefs.getBoolean("tripSummary",false),null,on->{prefs.edit().putBoolean("tripSummary",on).apply();if(on)BackgroundSettings.open(a);else hide();});ui.add(body,ui.button(ru?"Разрешить показ поверх приложений":"Overlay permission",false,()->a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+a.getPackageName())))));ui.add(body,ui.button(ru?"Пример уведомления":"Preview notification",false,()->{if(!Settings.canDrawOverlays(a)){a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+a.getPackageName())));return;}show(a,42.5,28.6,186.40,"₽",true);}));ui.show(ru?"Итоги поездки":"Trip summary",body,null);}
}
