package com.crewbeat.hondabox;
import android.app.*;import android.view.*;import android.content.*;import android.widget.*;import com.crewbeat.vehicle.api.VehicleDataClient;import java.text.*;import java.util.*;
final class MaintenanceView extends LinearLayout {
 private final Activity a;private final VehicleDataClient client;private final DuduSettingsUi ui;private final SharedPreferences prefs;private final boolean ru,demo;private final Map<String,TextView> labels=new HashMap<>();private TextView summary;private LinearLayout grid;private String gridState="";
 static SharedPreferences store(Activity a,VehicleDataClient c){
  boolean demo=c.snapshot().demo;SharedPreferences p=a.getSharedPreferences(demo?"maintenance-demo":"maintenance-cu2-2011",0);
  if(demo){if(c.calculatedOdometer()==null)c.setCalculatedOdometer(185000);if(!p.getBoolean("sample-history-v1",false)){
   double odo=c.calculatedOdometer();SharedPreferences.Editor e=p.edit();int index=0;
   for(MaintenancePlan.Item i:MaintenancePlan.ITEMS){boolean overdue=i.id.equals("air")||i.id.equals("brake");int days=overdue?(i.id.equals("air")?-12:-35):90+index*17;double remaining=overdue?(i.id.equals("air")?-1200:-2300):Math.min(i.km*0.6,4500+index*1300);
    Calendar date=Calendar.getInstance();date.add(Calendar.DAY_OF_YEAR,days);date.add(Calendar.MONTH,-i.months);
    e.putLong(i.id+"-date",date.getTimeInMillis()).putFloat(i.id+"-km",(float)(odo-i.km+remaining)).putInt(i.id+"-interval-km",i.km).putInt(i.id+"-interval-months",i.months);index++;
   }
   e.putBoolean("sample-history-v1",true).apply();
  }}return p;
 }
 static int dueCount(Activity a,VehicleDataClient c){SharedPreferences p=store(a,c);int count=0;for(MaintenancePlan.Item i:MaintenancePlan.ITEMS)if(state(p,i,c.calculatedOdometer())>=1)count++;return count;}
 private static int km(SharedPreferences p,MaintenancePlan.Item i){return p.getInt(i.id+"-interval-km",i.id.equals("oil")&&!p.contains("oil-date")?p.getInt("oil-km",i.km):i.km);}
 private static int months(SharedPreferences p,MaintenancePlan.Item i){return p.getInt(i.id+"-interval-months",i.id.equals("oil")?p.getInt("oil-months",i.months):i.months);}
 private static Double lastKm(SharedPreferences p,String id){return p.contains(id+"-km")?(double)p.getFloat(id+"-km",0):null;}
 private static int state(SharedPreferences p,MaintenancePlan.Item i,Double odo){return MaintenancePlan.status(p.getLong(i.id+"-date",0),lastKm(p,i.id),odo,km(p,i),months(p,i),System.currentTimeMillis());}
 private String tr(String r,String e){return ru?r:e;}
 MaintenanceView(Activity a,VehicleDataClient c,DuduSettingsUi u){super(a);this.a=a;client=c;ui=u;ru=I18n.language(a).equals("ru");demo=c.snapshot().demo;prefs=store(a,c);setOrientation(VERTICAL);
  summary=ui.text("",22,ui.text);ui.add(this,summary);
  ui.add(this,ui.text(tr("Accord CU2 · 2011 · 2.4 · АКПП","Accord CU2 · 2011 · 2.4 · Automatic"),17,ui.muted));
  grid=ui.column();ui.add(this,grid);
  render();
 }
 private void updateGrid(Double odo){long now=System.currentTimeMillis();List<MaintenancePlan.Item> items=new ArrayList<>(Arrays.asList(MaintenancePlan.ITEMS));
  Map<String,Double> priority=new HashMap<>();for(MaintenancePlan.Item i:items)priority.put(i.id,MaintenancePlan.urgency(prefs.getLong(i.id+"-date",0),lastKm(prefs,i.id),odo,km(prefs,i),months(prefs,i),now));
  Collections.sort(items,(left,right)->Double.compare(priority.get(left.id),priority.get(right.id)));
  StringBuilder signature=new StringBuilder();for(MaintenancePlan.Item i:items)signature.append(i.id).append(':').append(state(prefs,i,odo)).append('|');
  if(signature.toString().equals(gridState))return;gridState=signature.toString();grid.removeAllViews();labels.clear();addRows(items,odo);
 }
 private void addRows(List<MaintenancePlan.Item> items,Double odo){
  int columns=a.getResources().getConfiguration().screenWidthDp>=700?3:a.getResources().getConfiguration().screenWidthDp>=450?2:1;
  for(int start=0;start<items.size();start+=columns){LinearLayout line=ui.row();line.setGravity(Gravity.TOP);for(int col=0;col<columns;col++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(col>0)lp.leftMargin=ui.dp(18);if(start+col>=items.size()){line.addView(new View(a),lp);continue;}MaintenancePlan.Item i=items.get(start+col);FrameLayout tile=(FrameLayout)ui.tile("maintenance-"+i.id,ru?i.ru:i.en,"—",null,()->edit(i));
   LinearLayout texts=(LinearLayout)tile.getChildAt(0);FrameLayout.LayoutParams textLayout=(FrameLayout.LayoutParams)texts.getLayoutParams();textLayout.rightMargin=ui.dp(94);texts.setLayoutParams(textLayout);labels.put(i.id,(TextView)texts.getChildAt(1));
   ImageView icon=new ImageView(a);icon.setAlpha(0.8f);icon.setImageResource(a.getResources().getIdentifier("maintenance_"+i.id,"drawable",a.getPackageName()));icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);FrameLayout.LayoutParams iconLayout=new FrameLayout.LayoutParams(ui.dp(86),ui.dp(86),Gravity.RIGHT|Gravity.BOTTOM);iconLayout.setMargins(0,0,ui.dp(8),ui.dp(10));tile.addView(icon,iconLayout);line.addView(tile,lp);}ui.add(grid,line);}
 }
 private View settingsAction(MaintenancePlan.Item i,Runnable changed){FrameLayout v=new FrameLayout(a);v.setContentDescription(tr("Интервал обслуживания","Service interval"));v.setTag("maintenance-settings-"+i.id);v.setBackground(ui.ripple(android.graphics.Color.TRANSPARENT,20));v.setLayoutParams(new LinearLayout.LayoutParams(ui.touchTarget(),ui.touchTarget()));v.addView(ui.icon("adjust",ui.text,28),new FrameLayout.LayoutParams(ui.dp(28),ui.dp(28),Gravity.CENTER));v.setOnClickListener(x->interval(i,changed));return v;}
 void render(){Double odo=client.calculatedOdometer();updateGrid(odo);int count=dueCount(a,client);summary.setText((demo?tr("Демо · ","Demo · "):"")+(count>0?tr("Требуют внимания: ","Need attention: ")+count:tr("Нет известных наступивших ТО","No known services due")));
  for(MaintenancePlan.Item i:MaintenancePlan.ITEMS){int state=state(prefs,i,odo);long date=prefs.getLong(i.id+"-date",0);Double last=lastKm(prefs,i.id);
   String text=tr("Срок неизвестен","Due time unknown");
   if(date>0){long due=MaintenancePlan.nextDate(date,months(prefs,i));long delta=due-System.currentTimeMillis();long days=(long)Math.ceil(Math.abs(delta)/86400000d);text=delta>=0?tr("Через ","In ")+days+tr(" дн."," days"):tr("Просрочено на ","Overdue by ")+days+tr(" дн."," days");
    if(last!=null&&odo!=null&&odo>=last){double left=last+km(prefs,i)-odo;String distance=String.format(ru?new Locale("ru"):Locale.US,"%.1f",Math.abs(left)/1000);text+="\n"+(left>=0?tr("Через ","In "):tr("Просрочено на ","Overdue by "))+distance+tr(" тыс. км","k km");}else text+="\n"+tr("Пробег неизвестен","Mileage unknown");
   }
   labels.get(i.id).setText(text);labels.get(i.id).setTextColor(state==2?(ui.night?0xFFEF9A9A:0xFFB74743):state==1?(ui.night?0xFFFFCC80:0xFFA65B12):ui.muted);
  }
 }
 private String formatDate(long date){return DateFormat.getDateInstance(DateFormat.SHORT,ru?new Locale("ru"):Locale.US).format(new Date(date));}
 private String details(MaintenancePlan.Item i){long date=prefs.getLong(i.id+"-date",0);Double last=lastKm(prefs,i.id),odo=client.calculatedOdometer();int state=state(prefs,i,odo);
  String text=tr("Интервал: ","Interval: ")+km(prefs,i)+tr(" км / "," km / ")+months(prefs,i)+tr(" мес."," months")+"\n"+tr("По пробегу или времени — что раньше. Пробег расчётный.","Mileage or time, whichever comes first. Uses calculated mileage.");
  text+="\n\n"+(state<0?tr("История обслуживания неизвестна","Service history unknown"):state==2?tr("Пора выполнить","Service due"):state==1?tr("Скоро ТО","Service soon"):tr("Срок не наступил","Not due"));
  if(date>0){text+="\n"+tr("Выполнено: ","Completed: ")+formatDate(date)+(last==null?"":" · "+Math.round(last)+tr(" км"," km"));text+="\n"+tr("Следующее ТО: ","Next service: ")+formatDate(MaintenancePlan.nextDate(date,months(prefs,i)))+(last==null?"":" / "+Math.round(last+km(prefs,i))+tr(" км"," km"));if(last==null||odo==null||odo<last)text+="\n"+tr("Пробег не определён — контроль только по дате","Mileage unavailable — date reminders only");}
  return text;
 }
 private void edit(MaintenancePlan.Item i){LinearLayout body=ui.column();TextView detail=ui.text(details(i),20,ui.text);ui.add(body,detail);ui.add(body,ui.text(tr("Укажите дату и пробег выполненной работы. Можно внести прежнее обслуживание. Сохранение начнёт новый интервал.","Enter date and mileage of completed work, including past service. Saving starts a new interval."),18,ui.muted));
  if(i.id.equals("coolant"))ui.add(body,ui.text(tr("Первая замена: 200 000 км / 10 лет. После замены: 100 000 км / 5 лет.","First replacement: 200,000 km / 10 years. After replacement: 100,000 km / 5 years."),18,ui.text));
  if(i.id.equals("inspection"))ui.add(body,ui.text(tr("Проверить фильтры, свечи, ремни, тормоза и стояночный тормоз, жидкости, АКБ, свет, шины, рулевое управление, подвеску, пыльники, шланги, радиаторы, выпуск и топливопроводы; диагностика, перестановка колёс, смазка петель и замков, проверка стеклоподъёмников и поездка.","Inspect filters, plugs, belts, brakes, parking brake, fluids, battery, lights, tyres, steering, suspension, boots, hoses, radiators, exhaust and fuel lines; diagnostics, tyre rotation, lubricate hinges/locks, check windows and road test."),17,ui.text));
  SimpleDateFormat fmt=new SimpleDateFormat("yyyy-MM-dd",Locale.US);fmt.setLenient(false);EditText date=ui.input(fmt.format(new Date()),"YYYY-MM-DD");ui.add(body,date);Double odo=client.calculatedOdometer();EditText mileage=ui.input(odo==null?"":String.valueOf(Math.round(odo)),tr("Пробег, км (если известен)","Mileage, km (if known)"));mileage.setInputType(2);ui.add(body,mileage);TextView error=ui.text("",17,ui.accent);ui.add(body,error);final Dialog[] d={null};
  ui.add(body,ui.button(tr("Отметить выполненным","Mark completed"),true,()->{try{if(demo!=client.snapshot().demo){d[0].dismiss();return;}String input=date.getText().toString();ParsePosition pos=new ParsePosition(0);Date done=fmt.parse(input,pos);if(done==null||pos.getIndex()!=input.length()||done.getTime()>System.currentTimeMillis()||done.getTime()<=0)throw new IllegalArgumentException();String value=mileage.getText().toString().trim();Double n=value.isEmpty()?null:Double.valueOf(value);Double current=client.calculatedOdometer();if(n!=null&&(!Double.isFinite(n)||n<0||n>10000000||current!=null&&n>current))throw new IllegalArgumentException();SharedPreferences.Editor e=prefs.edit().putLong(i.id+"-date",done.getTime());if(n==null)e.remove(i.id+"-km");else e.putFloat(i.id+"-km",n.floatValue());e.apply();d[0].dismiss();render();}catch(Exception ex){error.setText(tr("Проверьте дату и пробег: будущие значения недопустимы.","Check date and mileage: future values are not allowed."));}}));d[0]=ui.showWithHeaderAction(ru?i.ru:i.en,body,null,settingsAction(i,()->{detail.setText(details(i));render();}));
 }
 private void interval(MaintenancePlan.Item i,Runnable changed){LinearLayout b=ui.column();
  ui.add(b,ui.text((ru?i.ru:i.en)+"\n"+tr("По регламенту: ","Scheduled interval: ")+i.km+tr(" км / "," km / ")+i.months+tr(" мес."," months"),18,ui.muted));
  ui.add(b,ui.text(tr("Пробег, км","Distance, km"),18,ui.text));EditText k=ui.input(String.valueOf(km(prefs,i)),tr("Километры","Kilometres"));k.setTag("maintenance-interval-km");k.setInputType(2);ui.add(b,k);
  ui.add(b,ui.text(tr("Срок, месяцев","Time, months"),18,ui.text));EditText m=ui.input(String.valueOf(months(prefs,i)),tr("Месяцы","Months"));m.setTag("maintenance-interval-months");m.setInputType(2);ui.add(b,m);final Dialog[] d={null};
  ui.add(b,ui.button(tr("Сохранить","Save"),true,()->{try{if(demo!=client.snapshot().demo){d[0].dismiss();return;}int x=Integer.parseInt(k.getText().toString().trim()),y=Integer.parseInt(m.getText().toString().trim());if(x<100||x>1000000||y<1||y>120)throw new IllegalArgumentException();prefs.edit().putInt(i.id+"-interval-km",x).putInt(i.id+"-interval-months",y).apply();d[0].dismiss();changed.run();}catch(NumberFormatException ex){k.setError(tr("Введите целые числа","Enter whole numbers"));}catch(IllegalArgumentException ex){k.setError(tr("100–1 000 000 км; 1–120 месяцев","100–1,000,000 km; 1–120 months"));}}));
  ui.add(b,ui.button(tr("По регламенту","Use schedule"),false,()->{k.setText(String.valueOf(i.km));m.setText(String.valueOf(i.months));}));d[0]=ui.show(tr("Интервал обслуживания","Service interval"),b,null);
 }
 void source(){TextView text=ui.text(tr("Программа Honda Accord CU1/CU2 (2009, 2012), опубликованная дилером Honda. Это региональный регламент, а не американский Maintenance Minder. Сроки после последней выполненной работы; охлаждающая жидкость — повторный интервал. Проверки не означают обязательную замену. Напоминания работают внутри приложения; отметка не сбрасывает индикатор автомобиля.\n\n","Honda Accord CU1/CU2 (2009, 2012) dealer-published regional schedule, not US Maintenance Minder. Intervals run from the last completed service; coolant uses the repeat interval. Inspections do not imply mandatory replacement. Reminders are in-app; completion does not reset the vehicle indicator.\n\n")+MaintenancePlan.SOURCE,18,ui.text);text.setTextIsSelectable(true);ui.showInformation(tr("Источник регламента","Schedule source"),text,null);}
}
