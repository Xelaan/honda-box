package com.crewbeat.hondabox;
import android.app.*;import android.graphics.*;import android.os.SystemClock;import android.view.*;import android.widget.*;import com.crewbeat.vehicle.api.VehicleDataClient;import java.util.*;
/** Offline route preview with point telemetry, sharing IDs with trip statistics. */
final class TripTracksView extends LinearLayout {
 private final Activity a;private final VehicleDataClient client;private final DuduSettingsUi ui;private final boolean ru;private int tab;private String archive="";private VehicleDataClient.TripRecord record;private final Route route;private final TextView summary,point,legend;private int metric;private final SeekBar timeline;private List<VehicleDataClient.TrackPoint> points=Collections.emptyList();private long nextRefresh;
 TripTracksView(Activity a,VehicleDataClient client,DuduSettingsUi ui){this(a,client,ui,null,null);}
 private TripTracksView(Activity a,VehicleDataClient client,DuduSettingsUi ui,String trip,VehicleDataClient.TripRecord record){super(a);this.a=a;this.client=client;this.ui=ui;ru=I18n.language(a).equals("ru");setOrientation(VERTICAL);this.record=record;tab=trip==null?a.getSharedPreferences("trip-tracks",0).getInt("tab",0):Arrays.asList("CURRENT","A","B").indexOf(trip);tab=Math.max(0,Math.min(2,tab));if(record!=null)archive=record.id;
  metric=Math.max(0,Math.min(2,a.getSharedPreferences("trip-tracks",0).getInt("metric",0)));if(record==null)addView(tabs());LinearLayout main=ui.row();main.setGravity(Gravity.TOP);LinearLayout details=ui.column();summary=ui.text("",22,ui.text);summary.setPadding(ui.dp(18),ui.dp(14),ui.dp(18),ui.dp(14));summary.setBackground(ui.shape(ui.card,12));ui.add(details,summary);point=ui.text("",18,ui.text);point.setPadding(ui.dp(18),ui.dp(14),ui.dp(18),ui.dp(14));point.setBackground(ui.shape(ui.card,12));ui.add(details,point);main.addView(details,new LayoutParams(0,-2,1));route=new Route();LinearLayout right=ui.column();right.addView(route,new LayoutParams(-1,ui.dp(290)));LayoutParams map=new LayoutParams(0,-2,2);map.leftMargin=ui.dp(18);main.addView(right,map);LayoutParams body=new LayoutParams(-1,-2);body.topMargin=ui.dp(18);addView(main,body);
  LinearLayout controls=ui.column();ui.add(controls,indicatorTabs(controls));legend=ui.text("",14,ui.muted);controls.addView(legend,new LayoutParams(-1,-2));right.addView(controls);
  timeline=new SeekBar(a);timeline.setProgressTintList(android.content.res.ColorStateList.valueOf(ui.accent));timeline.setThumbTintList(android.content.res.ColorStateList.valueOf(ui.accent));timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int value,boolean user){showPoint(value);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});timeline.setPadding(timeline.getPaddingLeft(),0,timeline.getPaddingRight(),0);addView(timeline,new LayoutParams(-1,Math.round(32*a.getResources().getDisplayMetrics().density)));TextView note=ui.text(ru?"Схема маршрута без карты · Разрывы GPS не соединяются · Оценочный момент отмечен отдельно":"Route preview without a basemap · GPS gaps are not joined · Estimated torque is labelled separately",14,ui.muted);addView(note);
 }
 private View indicatorTabs(LinearLayout controls){return ui.segments("tracks-indicator",new String[]{ru?"Скорость":"Speed",ru?"Расход":"Consumption",ru?"Обороты":"RPM"},metric,index->{metric=index;a.getSharedPreferences("trip-tracks",0).edit().putInt("metric",index).apply();controls.removeViewAt(0);controls.addView(indicatorTabs(controls),0);updateLegend();route.invalidate();});}
 private String trip(){return new String[]{"CURRENT","A","B"}[tab];}
 private View tabs(){return ui.segments("tracks-trip",new String[]{ru?"Эта поездка":"This Trip","Trip A","Trip B"},tab,index->{cancelLoad();points=Collections.emptyList();timeline.setMax(0);route.invalidate();tab=index;a.getSharedPreferences("trip-tracks",0).edit().putInt("tab",index).apply();removeViewAt(0);addView(tabs(),0);nextRefresh=0;render();});}
 View historyAction(){return ui.headerIcon("history",ru?"История поездок":"Trip history",this::history);}
 View clearAction(){return ui.headerIcon("delete",ru?"Удалить сохранённые треки":"Delete archived tracks",()->{String selected=trip();final Dialog[] d={null};d[0]=ui.showInformation(ru?"Удалить треки?":"Delete tracks?",ui.text(ru?"Удалить маршруты из истории этой вкладки? Статистика поездок и текущий трек сохранятся.":"Delete archived routes for this tab? Trip statistics and the active route are kept.",20,ui.text),null,ui.button(ru?"Удалить":"Delete",true,()->{client.clearTripTracks(selected);d[0].dismiss();nextRefresh=0;render();}));});}
 private void history(){LinearLayout body=ui.column();List<VehicleDataClient.TripRecord> records=client.tripHistory(trip());if(records.isEmpty())ui.add(body,ui.text(ru?"История пуста":"No history yet",20,ui.muted));for(VehicleDataClient.TripRecord r:records){String title=date(r.endedAt)+" · "+format(r.distance,"km");ui.add(body,ui.button(title+"\n"+format(r.fuel,"L")+" · "+format(r.seconds/60,"min"),false,()->showRecord(a,client,ui,trip(),r)));}ui.show(ru?"История треков":"Track history",body,null);}
 static void showRecord(Activity a,VehicleDataClient client,DuduSettingsUi ui,String trip,VehicleDataClient.TripRecord record){ui.showWideInformationWithHeaderAction(I18n.language(a).equals("ru")?"Маршрут поездки":"Trip route",new TripTracksView(a,client,ui,trip,record),null,null);}
 private String date(long at){return at<=0?(ru?"Демо":"Demo"):android.text.format.DateFormat.getDateFormat(a).format(new Date(at))+" "+android.text.format.DateFormat.getTimeFormat(a).format(new Date(at));}
 private String format(Double value,String unit){return value==null||!Double.isFinite(value)?"—":String.format(Locale.getDefault(),"%.1f",value)+(unit.isEmpty()?"":" "+unit);}
 private static final java.util.concurrent.ExecutorService reader=
        java.util.concurrent.Executors.newSingleThreadExecutor(r->new Thread(r,"TripRouteReader"));
 private int generation;
 private java.util.concurrent.Future<?> pending;
 private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();nextRefresh=0;render();}
 @Override protected void onDetachedFromWindow(){cancelLoad();super.onDetachedFromWindow();}
 private void cancelLoad(){
  ++generation;
  if(pending!=null)pending.cancel(false);
  pending=null;
 }
 void render(){
  long now=SystemClock.elapsedRealtime();
  if(!isAttachedToWindow()||now<nextRefresh||pending!=null)return;
  nextRefresh=record==null?now+5000:Long.MAX_VALUE;
  int request=++generation;
  String key=trip(),id=archive;
  boolean demo=client.snapshot().demo;
  if(points.isEmpty()){timeline.setEnabled(false);point.setText(ru?"Загрузка маршрута…":"Loading route…");}
  pending=reader.submit(()->{
   try{
    List<VehicleDataClient.TrackPoint> result=record!=null&&id.isEmpty()&&!demo?Collections.emptyList():client.tripTrack(key,id);
    main.post(()->{
     if(request!=generation||!isAttachedToWindow())return;
     pending=null;
     if(client.snapshot().demo!=demo){nextRefresh=0;render();return;}
     points=result;drawData();
    });
   }catch(RuntimeException error){
    main.post(()->{
     if(request!=generation||!isAttachedToWindow())return;
     pending=null;point.setText(ru?"Не удалось загрузить маршрут":"Could not load route");
    });
   }
  });
 }
 private void drawData(){
  Double distance=null,fuel=null,seconds=null;if(record!=null){distance=record.distance;fuel=record.fuel;seconds=record.seconds;}else{String prefix="trip_"+new String[]{"current","a","b"}[tab]+"_";for(VehicleDataClient.Calculated c:client.calculated()){if(c.id.equals(prefix+"distance"))distance=c.value;if(c.id.equals(prefix+"fuel"))fuel=c.value;if(c.id.equals(prefix+"time"))seconds=c.value==null?null:c.value*60;}}summary.setText((client.snapshot().demo?(ru?"Демо · ":"Demo · "):"")+(record==null?(ru?"Текущая поездка":"Active trip"):date(record.endedAt))+"\n"+format(distance,"km")+" · "+format(fuel,"L")+"\n"+format(seconds==null?null:seconds/60,"min")+" · "+points.size()+(ru?" точек":" points"));timeline.setMax(Math.max(0,points.size()-1));timeline.setEnabled(!points.isEmpty());showPoint(Math.min(timeline.getProgress(),Math.max(0,points.size()-1)));updateLegend();route.invalidate();}
 private void showPoint(int index){index=Math.max(0,Math.min(index,points.size()-1));route.selected=index;route.invalidate();if(points.isEmpty()){point.setText(ru?"Трек не записан. Включите запись треков и GPS в настройках автомобиля. Старые поездки нельзя восстановить по итоговым данным.":"No track recorded. Enable GPS and track recording in Vehicle settings. Older routes cannot be reconstructed from trip totals.");return;}VehicleDataClient.TrackPoint p=points.get(Math.min(index,points.size()-1));point.setText(date(p.at)+"\n"+(ru?"Скорость: ":"Speed: ")+format(p.speed,"km/h")+" · "+p.speedSource+"\n"+(ru?"Расход: ":"Consumption: ")+format(p.instantFuel,p.fuelUnit)+" · "+format(p.fuelRate,"L/h")+"\n"+format(p.rpm,"rpm")+" · "+format(p.coolant,"°C")+"\n"+(ru?"Момент ECU: ":"ECU torque: ")+(p.torque==null?(ru?"нет данных ECU":"no ECU data"):format(p.torque,"Nm"))+"\n"+(ru?"Момент, оценка: ":"Estimated torque: ")+(p.estimatedTorque==null?(ru?"нет данных для оценки":"estimate unavailable"):format(p.estimatedTorque,"Nm"))+"\n"+(ru?"Высота: ":"Altitude: ")+format(p.altitude,"m")+" · GPS ±"+format(p.accuracy,"m"));}
 private Double metricValue(VehicleDataClient.TrackPoint p){return TrackMetrics.value(p,metric);}
 private double[] bounds(){double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;for(VehicleDataClient.TrackPoint p:points){Double v=metricValue(p);if(v!=null){low=Math.min(low,v);high=Math.max(high,v);}}return new double[]{low,high};}
 private void updateLegend(){double[] b=bounds();String unit=metric==0?"km/h":metric==2?"rpm":"L/100 km";legend.setText((Double.isFinite(b[0])?(ru?"Синий: ":"Blue: ")+format(b[0],unit)+"  →  "+(ru?"Красный: ":"Red: ")+format(b[1],unit):(ru?"Нет данных показателя":"No indicator data"))+" · "+(ru?"Серый — нет данных":"Grey — no data")+(metric==1?(ru?" · На остановках расход в L/h не сравнивается":" · Idle L/h values are not compared"):""));}
 private int metricColor(Double value,double[] b){if(value==null)return ui.muted;float ratio=b[1]>b[0]?(float)((value-b[0])/(b[1]-b[0])):.5f;return Color.HSVToColor(new float[]{220*(1-Math.max(0,Math.min(1,ratio))),.72f,.92f});}
 private final class Route extends View {final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);int selected;Route(){super(a);setBackground(ui.shape(ui.card,12));setContentDescription(ru?"Схема записанного маршрута":"Recorded route preview");}protected void onDraw(Canvas canvas){super.onDraw(canvas);if(points.isEmpty())return;double lat0=points.get(0).latitude,lon0=points.get(0).longitude,minX=Double.MAX_VALUE,maxX=-Double.MAX_VALUE,minY=Double.MAX_VALUE,maxY=-Double.MAX_VALUE;double[] xs=new double[points.size()],ys=new double[points.size()];for(int i=0;i<points.size();i++){VehicleDataClient.TrackPoint p=points.get(i);double delta=p.longitude-lon0;if(delta>180)delta-=360;if(delta< -180)delta+=360;xs[i]=delta*Math.cos(Math.toRadians(lat0));ys[i]=-(p.latitude-lat0);minX=Math.min(minX,xs[i]);maxX=Math.max(maxX,xs[i]);minY=Math.min(minY,ys[i]);maxY=Math.max(maxY,ys[i]);}double scale=Math.min((getWidth()-ui.dp(40))/Math.max(.00001,maxX-minX),(getHeight()-ui.dp(40))/Math.max(.00001,maxY-minY));float px=0,py=0;double[] range=bounds();paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(ui.dp(4));for(int i=0;i<points.size();i++){float x=(float)((xs[i]-(minX+maxX)/2)*scale+getWidth()/2),y=(float)((ys[i]-(minY+maxY)/2)*scale+getHeight()/2);if(i>0&&!points.get(i).segment){Double before=metricValue(points.get(i-1)),after=metricValue(points.get(i));paint.setColor(metricColor(before==null||after==null?null:(before+after)/2,range));canvas.drawLine(px,py,x,y,paint);}if(i==selected){paint.setColor(ui.text);canvas.drawCircle(x,y,ui.dp(7),paint);paint.setColor(ui.accent);canvas.drawCircle(x,y,ui.dp(4),paint);}px=x;py=y;}}}
}
