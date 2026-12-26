package com.crewbeat.hondabox;
import android.app.Activity;import android.content.SharedPreferences;import android.os.SystemClock;import android.view.*;import android.widget.*;import com.crewbeat.vehicle.api.VehicleDataClient;import java.util.*;
/** User-selected overview. Calculated and ECU values have separate stable identities. */
final class OverviewCards extends LinearLayout {
 private final String destination;
 private boolean warningShown;private int serviceShown;private boolean lowRangeShown;
 private final Map<String,ImageView> engineStatusImages=new HashMap<>();
 private final Map<String,View> sensorCards=new HashMap<>();
 private TextView tankSummary,tankCalibrationSummary;
 private String openTrip;private final Map<String,TextView> tripValues=new LinkedHashMap<>();
 private final Activity activity;private final VehicleDataClient client;private final DuduSettingsUi ui;private final SharedPreferences prefs;private final LinkedHashSet<String> selected=new LinkedHashSet<>();private final LinkedHashMap<String,String> names=new LinkedHashMap<>();private final Map<String,TextView> values=new HashMap<>(),notes=new HashMap<>();private final int columns;
 OverviewCards(Activity a,VehicleDataClient c,DuduSettingsUi u,int width){this(a,c,u,width,"overview");}
 OverviewCards(Activity a,VehicleDataClient c,DuduSettingsUi u,int width,String destination){super(a);this.destination=destination;activity=a;client=c;ui=u;columns=width>=700?4:width>=420?2:1;prefs=a.getSharedPreferences(destination,0);setOrientation(VERTICAL);setTag("obd-"+destination+"-cards");selected.addAll(DashboardFields.read(a,destination));catalogue();build();}

 private String t(String key){int id=getResources().getIdentifier("obd_"+key,"string",activity.getPackageName());return id==0?key:I18n.t(id);}
 private String calcName(String id){if(id.startsWith("trip_current_"))return (I18n.language(getContext()).equals("ru")?"Эта поездка":"This Trip")+" · "+t("calc_trip_"+id.substring(13));if(id.startsWith("trip_a_")||id.startsWith("trip_b_"))return "Trip "+id.substring(5,6).toUpperCase(Locale.US)+" · "+t("calc_trip_"+id.substring(7));return t("calc_"+id);}
 private void catalogue(){for(String id:new String[]{"sae_01_MIL","gps_speed","speed","rpm","coolant","fuel","voltage","runtime","atf","odometer","intake","load","throttle","maf"})names.put(id,t(id));for(VehicleDataClient.Sensor s:client.snapshot().sensors){String label=t(s.id);names.put(s.id,label.equals(s.id)?s.name:label);}for(VehicleDataClient.Calculated c:client.calculated())names.put("calc:"+c.id,calcName(c.id));for(String id:selected)if(!names.containsKey(id))names.put(id,id.startsWith("calc:")?calcName(id.substring(5)):t(id));}
 View editAction(){FrameLayout button=new FrameLayout(activity);button.setTag("obd-overview-edit");button.setContentDescription(I18n.language(activity).equals("ru")?"Выбрать показатели":"Choose displayed fields");button.setFocusable(true);button.setBackground(ui.ripple(android.graphics.Color.TRANSPARENT,20));button.addView(ui.icon("list",ui.text,28),new FrameLayout.LayoutParams(ui.dp(28),ui.dp(28),Gravity.CENTER));button.setLayoutParams(new LinearLayout.LayoutParams(ui.touchTarget(),ui.touchTarget()));button.setOnClickListener(v->choose());return button;}
 private void saveSelection(){DashboardFields.save(activity,destination,selected);}
 private void refreshDashboardSelection(){
  Set<String> fields=DashboardFields.read(activity,destination);
  if(selected.equals(fields))return;
  selected.clear();selected.addAll(fields);build();
 }
 private void choose(){
  catalogue();LinearLayout list=ui.column();final boolean[] sorting={false},addedOnly={false};
  List<String> order=new ArrayList<>();String saved=prefs.getString("fieldOrder","");
  if(!saved.isEmpty())for(String id:saved.split("\\|"))if(names.containsKey(id)&&!order.contains(id))order.add(id);
  // Preserve the current card order on first use, then append available fields.
  for(String id:selected)if(!order.contains(id))order.add(id);
  for(String id:names.keySet())if(!order.contains(id))order.add(id);
  Runnable persist=()->{prefs.edit().putString("fieldOrder",android.text.TextUtils.join("|",order)).apply();Set<String> enabled=new HashSet<>(selected);selected.clear();for(String id:order)if(enabled.contains(id))selected.add(id);saveSelection();};
  final Runnable[] draw={null};draw[0]=()->{list.removeAllViews();for(String id:order){if(addedOnly[0]&&!selected.contains(id))continue;
   LinearLayout line=ui.row();line.setTag("overview-order-"+id);
   View choice=ui.choiceRow("overview-choice-"+id,names.get(id),selected.contains(id),null,()->{if(!selected.remove(id))selected.add(id);persist.run();draw[0].run();});
   line.addView(choice,new LinearLayout.LayoutParams(0,-2,1));
   if(sorting[0])for(int direction:new int[]{-1,1}){Button move=ui.button(direction<0?"↑":"↓",false,()->{int from=order.indexOf(id),to=from+direction;if(to<0||to>=order.size())return;Collections.swap(order,from,to);persist.run();draw[0].run();});move.setTag("overview-move-"+(direction<0?"up-":"down-")+id);move.setContentDescription((I18n.language(activity).equals("ru")?(direction<0?"Переместить вверх: ":"Переместить вниз: "):(direction<0?"Move up: ":"Move down: "))+names.get(id));move.setEnabled(direction<0?order.indexOf(id)>0:order.indexOf(id)<order.size()-1);LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(ui.touchTarget(),ui.touchTarget());mp.leftMargin=ui.dp(6);line.addView(move,mp);}
   ui.add(list,line);
  }};draw[0].run();
  FrameLayout sort=new FrameLayout(activity);sort.setTag("overview-sort-mode");sort.setFocusable(true);sort.setContentDescription(I18n.language(activity).equals("ru")?"Сортировка показателей":"Sort fields");sort.setBackground(ui.ripple(android.graphics.Color.TRANSPARENT,16));sort.addView(ui.icon("sort",ui.text,26),new FrameLayout.LayoutParams(ui.dp(26),ui.dp(26),Gravity.CENTER));sort.setOnClickListener(v->{sorting[0]=!sorting[0];sort.setSelected(sorting[0]);sort.setBackground(ui.ripple(sorting[0]?ui.selection:android.graphics.Color.TRANSPARENT,16));draw[0].run();});
  LinearLayout headerActions=ui.row();headerActions.setLayoutParams(new LinearLayout.LayoutParams(ui.touchTarget()*2,ui.touchTarget()));FrameLayout filter=new FrameLayout(activity);filter.setTag("overview-added-only");filter.setFocusable(true);filter.setContentDescription(I18n.language(activity).equals("ru")?"Только добавленные":"Added fields only");filter.setBackground(ui.ripple(android.graphics.Color.TRANSPARENT,16));filter.addView(ui.icon("check",ui.text,26),new FrameLayout.LayoutParams(ui.dp(26),ui.dp(26),Gravity.CENTER));filter.setOnClickListener(v->{addedOnly[0]=!addedOnly[0];filter.setSelected(addedOnly[0]);filter.setBackground(ui.ripple(addedOnly[0]?ui.selection:android.graphics.Color.TRANSPARENT,16));filter.setContentDescription(I18n.language(activity).equals("ru")?(addedOnly[0]?"Показать все показатели":"Только добавленные"):(addedOnly[0]?"Show all fields":"Added fields only"));draw[0].run();});headerActions.addView(filter,new LinearLayout.LayoutParams(ui.touchTarget(),ui.touchTarget()));headerActions.addView(sort,new LinearLayout.LayoutParams(ui.touchTarget(),ui.touchTarget()));
  Button restore=ui.button(I18n.language(activity).equals("ru")?"Восстановить по умолчанию":"Reset to defaults",false,()->{selected.clear();selected.addAll(DashboardFields.defaults(destination));order.clear();order.addAll(selected);for(String id:names.keySet())if(!order.contains(id))order.add(id);persist.run();draw[0].run();});
  ui.showInformationWithHeaderAction(destination.equals("engine")?(I18n.language(activity).equals("ru")?"Показатели двигателя":"Engine fields"):(I18n.language(activity).equals("ru")?"Показатели обзора":"Overview fields"),list,()->{persist.run();build();render();},headerActions,restore);
 }
 void openRefuel(boolean full){if(full&&client.calculatedTankCapacity()>0)showFullTank("");else showTank();}
 private void showTank(){
  boolean demo=client.snapshot().demo;String device=client.selectedDeviceId();boolean ru=I18n.language(activity).equals("ru");LinearLayout body=ui.column();
  tankSummary=ui.text("",24,ui.text);tankSummary.setTag("tank-dialog-summary");ui.add(body,tankSummary);
  ui.add(body,ui.text(ru?(demo?"Демо: бак 65 л. Изменения не затрагивают данные автомобиля.":"Расчётная оценка. Поездки без данных расхода не учитываются."):(demo?"Demo: 65 L tank. Changes do not affect vehicle data.":"Calculated estimate. Travel without fuel-rate data is not deducted."),17,ui.muted));
  tankCalibrationSummary=ui.text("",17,ui.muted);ui.add(body,tankCalibrationSummary);
  EditText litres=ui.input("",ru?"Количество топлива, л":"Fuel quantity, L");litres.setTag("tank-dialog-litres");litres.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);ui.add(body,litres);
  if(client.calculatedTankCapacity()<=0)ui.add(body,ui.text(ru?"Для полного бака сначала сохраните его объём в параметрах расчётов.":"Save tank capacity in calculation settings before using Full tank.",17,ui.muted));
  final android.app.Dialog[] dialog={null};
  for(int mode=0;mode<3;mode++){final int action=mode;String label=I18n.t(mode==0?R.string.obd_tank_set:mode==1?R.string.obd_tank_add:R.string.obd_tank_full);Button button=ui.button(label,false,()->{
   if(demo!=client.snapshot().demo||!device.equals(client.selectedDeviceId())){dialog[0].dismiss();return;}
   try{if(action==2){showFullTank(litres.getText().toString());return;}else{String input=litres.getText().toString().trim().replace(',','.');if(input.isEmpty())throw new IllegalArgumentException();double amount=Double.parseDouble(input);if(action==0)client.setCalculatedFuel(amount);else client.addCalculatedFuel(amount);}litres.setText("");litres.setError(null);render();}catch(IllegalArgumentException e){litres.setError(I18n.t(R.string.obd_tank_invalid));}
  });button.setTag("tank-dialog-action-"+mode);button.setEnabled(mode!=2||client.calculatedTankCapacity()>0);ui.add(body,button);}
  dialog[0]=ui.show(ru?"Расчётный бак":"Calculated tank",body,()->{tankSummary=null;tankCalibrationSummary=null;});render();
 }
 private String calibrationText(){boolean ru=I18n.language(activity).equals("ru");VehicleDataClient.TankCalibration c=client.tankCalibration();String text=(ru?"Поправка расхода: ":"Fuel correction: ")+String.format(Locale.getDefault(),"×%.3f",c.factor);
  if(c.candidate!=null)text+="\n"+(ru?"Временная оценка: ":"Provisional estimate: ")+String.format(Locale.getDefault(),"×%.3f",c.candidate)+" · "+c.samples+"/3";
  if(c.active&&!c.complete)return text+"\n"+(ru?"Пропуск данных о расходе. Следующая полная заправка начнёт новый цикл.":"Fuel data gap. The next full refill starts a new calibration cycle.");
  if(c.active)text+="\n"+(ru?"Текущий цикл без пропусков данных.":"Current cycle has no detected fuel gaps.");
  String note;
  switch(c.outcome){case "STARTED":note=ru?"Точка отсчёта сохранена. Нужны ещё три полные заправки.":"Baseline saved. Three more full refills are needed.";break;
   case "PENDING":note=ru?"Замер сохранён временно. Поправка пока не изменена.":"Observation saved provisionally. Correction is unchanged.";break;
   case "APPLIED":note=ru?"Три замера согласованы. Поправка применяется к новым расчётам.":"Three consistent observations. Correction applies to new calculations.";break;
   case "UNSTABLE":note=ru?"Замеры расходятся или значение вне диапазона 0,5–2. Нужны дополнительные заправки; поправка не изменена.":"Measurements disagree or fall outside 0.5–2. More refills needed; correction unchanged.";break;
   case "INCOMPLETE":note=ru?"Замер пропущен: обнаружены пропуски данных. Полный бак стал новой точкой отсчёта.":"Observation skipped: missing data detected. Full tank is the new baseline.";break;
   case "TOO_SMALL":note=ru?"Замер пропущен: нужно не менее 5 л по факту и по расчёту.":"Observation skipped: at least 5 L actual and calculated consumption required.";break;
   case "UNCONFIRMED":note=ru?"Учёт поездок не подтверждён. Сохранена только новая точка отсчёта.":"Trip coverage not confirmed. Only a new baseline was saved.";break;
   default:note=ru?"Начните калибровку с полной заправки.":"Start calibration with a full refill.";
  }
  text+="\n"+note;if(c.lastActual>0)text+="\n"+String.format(Locale.getDefault(),ru?"За цикл: %.1f л по заправкам / %.1f л без поправки":"Cycle: %.1f L from refills / %.1f L uncorrected",c.lastActual,c.lastRaw);return text;
 }
 private void showFullTank(String initial){boolean ru=I18n.language(activity).equals("ru"),demo=client.snapshot().demo;String device=client.selectedDeviceId();double capacity=client.calculatedTankCapacity();if(capacity<=0)return;
  LinearLayout body=ui.column();ui.add(body,ui.text(ru?"Сколько литров заправлено? Для уточнения показаний расхода. Каждый раз заправляйте до одинакового полного уровня и учитывайте промежуточные доливы.":"How many litres did you add? Used to refine fuel-consumption readings. Fill to the same full level each time and record intermediate top-ups.",18,ui.muted));
  EditText amount=ui.input(initial,ru?"Заправлено, л":"Added fuel, L");amount.setTag("full-tank-litres");amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);ui.add(body,amount);
  CheckBox covered=new CheckBox(activity);covered.setText(ru?"Все поездки и заправки с прошлого полного бака учтены":"All trips and refills since the previous full tank were recorded");covered.setTextColor(ui.text);covered.setButtonTintList(android.content.res.ColorStateList.valueOf(ui.accent));covered.setTag("full-tank-coverage");boolean baseline=client.tankCalibration().active;if(baseline)ui.add(body,covered);
  ui.add(body,ui.text(ru?"Поправка сначала временная: применится после 3 согласованных замеров (разброс до 10%). Поездки без записи нельзя использовать для калибровки. Ранее накопленные Trip A/B не пересчитываются.":"Correction stays provisional until 3 consistent observations (within 10%). Trips without recording cannot calibrate consumption. Existing Trip A/B totals are not recalculated.",17,ui.muted));
  final android.app.Dialog[] dialog={null};ui.add(body,ui.button(ru?"Сохранить заправку":"Save refill",true,()->{if(demo!=client.snapshot().demo||!device.equals(client.selectedDeviceId())||capacity!=client.calculatedTankCapacity()){dialog[0].dismiss();return;}try{double litres=Double.parseDouble(amount.getText().toString().trim().replace(',','.'));client.fillCalculatedTank(litres,covered.isChecked());dialog[0].dismiss();render();}catch(IllegalArgumentException e){amount.setError(ru?"Укажите заправленные литры: больше 0 и не больше объёма бака.":"Enter added litres: greater than 0 and no more than tank capacity.");}}));
  ui.add(body,ui.button(ru?"Сбросить калибровку":"Reset calibration",false,()->{final android.app.Dialog[] confirm={null};TextView message=ui.text(ru?"Удалить временные замеры и вернуть коэффициент 1? Остаток топлива сохранится.":"Clear provisional observations and restore factor 1? Remaining fuel is kept.",20,ui.text);Button yes=ui.button(ru?"Сбросить":"Reset",true,()->{if(demo==client.snapshot().demo&&device.equals(client.selectedDeviceId()))client.resetTankCalibration();confirm[0].dismiss();dialog[0].dismiss();render();});confirm[0]=ui.showInformation(ru?"Сброс калибровки":"Reset calibration",message,null,yes);}));
  dialog[0]=ui.show(ru?"Полный бак":"Full tank",body,null);
 }
 private String tripTitle(String trip){return trip.equals("CURRENT")?(I18n.language(activity).equals("ru")?"Эта поездка":"This Trip"):"Trip "+trip;}
 private void showTrip(String trip){
  openTrip=trip;tripValues.clear();LinearLayout body=ui.column();
  TextView note=ui.text(trip.equals("CURRENT")?(I18n.language(activity).equals("ru")?"Новая поездка начинается после перезапуска двигателя или выключения питания ACC. Переподключение OBD само по себе поездку не сбрасывает.":"Starts a new trip when the engine restarts or runs again after ACC power-off. An OBD reconnect alone keeps the trip."):t(client.snapshot().demo?"simulated":"reset_trip_note"),17,ui.muted);ui.add(body,note);
  String prefix="trip_"+trip.toLowerCase(Locale.US)+"_";
  Map<String,VehicleDataClient.Calculated> available=new HashMap<>();for(VehicleDataClient.Calculated metric:client.calculated())if(metric.id.startsWith(prefix))available.put(metric.id.substring(prefix.length()),metric);List<VehicleDataClient.Calculated> metrics=new ArrayList<>();for(String id:TripCardLayout.visible(activity))if(available.containsKey(id))metrics.add(available.get(id));if(metrics.isEmpty())ui.add(body,ui.text(I18n.language(activity).equals("ru")?"Выберите карточки кнопкой справа сверху":"Choose cards using the top-right button",20,ui.muted));
  int perRow=3;
  for(int start=0;start<metrics.size();start+=perRow){LinearLayout row=ui.row();for(int col=0;col<perRow;col++){
   LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,ui.dp(150),1);if(col>0)cp.leftMargin=ui.dp(14);
   if(start+col>=metrics.size()){row.addView(new View(activity),cp);continue;}VehicleDataClient.Calculated metric=metrics.get(start+col);
   String fieldId="calc:"+metric.id;
   FrameLayout card=new FrameLayout(activity);card.setTag("trip-card-"+metric.id);card.setBackground(ui.ripple(ui.field,10));card.setFocusable(true);
   int resource=getResources().getIdentifier("overview_"+art(metric.id),"drawable",activity.getPackageName());if(resource!=0){ImageView image=new ImageView(activity);image.setImageResource(resource);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(ui.dp(84),ui.dp(84),Gravity.RIGHT|Gravity.BOTTOM);ip.setMargins(0,0,ui.dp(2),ui.dp(2));card.addView(image,ip);}
   TextView label=ui.text(t("calc_trip_"+metric.id.substring(prefix.length())),19,ui.text);label.setMaxLines(3);label.setEllipsize(android.text.TextUtils.TruncateAt.END);
   LinearLayout heading=ui.row(),badges=ui.row();heading.setGravity(Gravity.TOP);
   heading.addView(label,new LinearLayout.LayoutParams(0,-2,1));heading.addView(badges,new LinearLayout.LayoutParams(-2,-2));
   DashboardFields.badges(activity,ui,badges,fieldId);
   FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);lp.setMargins(ui.dp(14),ui.dp(12),ui.dp(12),0);card.addView(heading,lp);
   card.setOnLongClickListener(v->{
    DashboardFields.addMenu(activity,ui,fieldId,calcName(metric.id),()->{
     DashboardFields.badges(activity,ui,badges,fieldId);
     refreshDashboardSelection();
    });
    return true;
   });
   TextView value=ui.text("—",23,ui.text);value.setMaxLines(2);value.setTag("trip-detail-"+metric.id);value.setFontFeatureSettings("tnum");FrameLayout.LayoutParams vp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);vp.setMargins(ui.dp(14),0,ui.dp(68),ui.dp(14));card.addView(value,vp);tripValues.put(metric.id,value);row.addView(card,cp);
  }LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=ui.dp(14);body.addView(row,rp);}
  FrameLayout reset=new FrameLayout(activity);reset.setTag("trip-detail-reset-"+trip);reset.setContentDescription((I18n.language(activity).equals("ru")?"Сбросить: ":"Reset: ")+tripTitle(trip));reset.setFocusable(true);reset.setBackground(ui.ripple(android.graphics.Color.TRANSPARENT,16));reset.addView(ui.icon("restart",ui.text,26),new FrameLayout.LayoutParams(ui.dp(26),ui.dp(26),Gravity.CENTER));reset.setOnClickListener(v->confirmTripReset(trip));
  final android.app.Dialog[] tripWindow={null};LinearLayout actions=ui.row();actions.setLayoutParams(new LinearLayout.LayoutParams(ui.touchTarget()*2,ui.touchTarget()));View manage=ui.headerIcon("list",I18n.language(activity).equals("ru")?"Выбрать карточки поездки":"Choose trip cards",()->TripCardLayout.show(activity,ui,()->{if(tripWindow[0].isShowing()&&!activity.isFinishing()&&!activity.isDestroyed()){tripWindow[0].dismiss();showTrip(trip);}}));manage.setTag("trip-layout-manage");actions.addView(manage);actions.addView(reset,new LinearLayout.LayoutParams(ui.touchTarget(),ui.touchTarget()));tripWindow[0]=ui.showWideInformationWithHeaderAction(tripTitle(trip),body,()->{openTrip=null;tripValues.clear();},actions);render();
 }
 private void confirmTripReset(String trip){
  boolean demo=client.snapshot().demo;String device=client.selectedDeviceId();
  String title=(I18n.language(activity).equals("ru")?"Сбросить: ":"Reset: ")+tripTitle(trip);
  TextView message=ui.text(I18n.language(activity).equals("ru")?"Сбросить все накопленные параметры «"+tripTitle(trip)+"»"+"? Другая поездка и расчётный общий пробег не изменятся.":"Reset all accumulated "+tripTitle(trip)+" values? The other trip and calculated odometer will be kept.",20,ui.text);
  final android.app.Dialog[] confirmation={null};Button yes=ui.button(title,true,()->{if(client.snapshot().demo==demo&&device.equals(client.selectedDeviceId())){client.resetLocalTrip(trip);render();}confirmation[0].dismiss();});yes.setTag("trip-detail-confirm-reset-"+trip);confirmation[0]=ui.showInformation(title,message,null,yes);
 }
 private String art(String id){if(id.contains("gps_"))return "gps";if(id.equals("sae_01_MIL")||id.endsWith("_sae_01_MIL"))return "check_engine";if(id.startsWith("calc:"))id=id.substring(5);if(id.contains("acceleration")||id.startsWith("time_"))return "acceleration";if(id.contains("power")||id.contains("torque")||id.contains("volumetric"))return "power";if(id.contains("co2"))return "emissions";if(id.contains("cost"))return "cost";if(id.contains("coverage"))return "coverage";if(id.startsWith("tank_"))return id.equals("tank_range")?"distance":"fuel";if(id.contains("voltage"))return "battery";if(id.contains("coolant")||id.contains("intake")||id.equals("atf"))return "temperature";if(id.contains("time")||id.contains("idle")||id.contains("moving")&&!id.contains("average"))return "time";if(id.contains("odometer")||id.contains("distance")||id.contains("range"))return "distance";if(id.contains("fuel")||id.contains("consumption")||id.contains("economy"))return "fuel";return "gauge";}
 private boolean activeEngineWarning(){VehicleDataClient.Snapshot s=client.snapshot();VehicleDataClient.Reading r=com.crewbeat.vehicle.api.ReadingSources.select(s.readings,"sae_01_MIL",SystemClock.elapsedRealtime());return destination.equals("overview")&&OverviewAlerts.enabled(activity,"mil")&&r!=null&&r.value==1&&(s.demo||s.phase==VehicleDataClient.Phase.LIVE&&r.fresh(SystemClock.elapsedRealtime()));}
 private boolean lowRange(){Double range=FuelReminders.range(client);return destination.equals("overview")&&FuelReminders.option(activity,"rangeCard")&&range!=null&&range<=100;}
 private int serviceCount(){return destination.equals("overview")&&OverviewAlerts.enabled(activity,"service")?MaintenanceView.dueCount(activity,client):0;}
 private View serviceCard(){
  FrameLayout card=new FrameLayout(activity);card.setTag("overview-card-service-required");card.setBackground(ui.ripple(ui.card,10));card.setFocusable(true);
  TextView title=ui.text(I18n.t(R.string.overview_alert_required),18,ui.text);FrameLayout.LayoutParams tp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);tp.setMargins(ui.dp(14),ui.dp(12),ui.dp(12),0);card.addView(title,tp);
  ImageView image=new ImageView(activity);image.setImageResource(R.drawable.maintenance_inspection);image.setAlpha(.65f);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(ui.dp(136),ui.dp(120),Gravity.RIGHT|Gravity.BOTTOM);card.addView(image,ip);
  LinearLayout text=ui.column();text.addView(ui.text(String.valueOf(serviceShown),30,ui.text));TextView note=ui.text(I18n.t(R.string.overview_alert_count),12,ui.muted);note.setMaxLines(2);text.addView(note);FrameLayout.LayoutParams vp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);vp.setMargins(ui.dp(14),0,ui.dp(104),ui.dp(12));card.addView(text,vp);
  View corner=ui.icon("corner",ui.control,17);FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(ui.dp(17),ui.dp(17),Gravity.RIGHT|Gravity.BOTTOM);cp.setMargins(0,0,ui.dp(8),ui.dp(8));card.addView(corner,cp);
  card.setContentDescription(I18n.t(R.string.overview_alert_required)+": "+serviceShown);card.setOnClickListener(v->{if(activity instanceof CarInfoActivity)((CarInfoActivity)activity).choosePage(6);});return card;
 }
 private void build(){warningShown=activeEngineWarning();serviceShown=serviceCount();lowRangeShown=lowRange();removeAllViews();engineStatusImages.clear();sensorCards.clear();values.clear();notes.clear();List<String> ids=CheckEngineCardPolicy.displayed(selected,warningShown);if(lowRangeShown){ids.remove("calc:tank_range");ids.add(0,"calc:tank_range");}if(serviceShown>0)ids.add(0,"service-required");if(ids.isEmpty()){addView(ui.text(I18n.language(activity).equals("ru")?"Выберите показатели кнопкой справа сверху":"Choose fields using the top-right button",20,ui.muted));return;}for(int start=0;start<ids.size();start+=columns){LinearLayout row=ui.row();for(int col=0;col<columns;col++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,ui.dp(150),1);if(col>0)lp.leftMargin=ui.dp(14);if(start+col>=ids.size()){row.addView(new View(activity),lp);continue;}String id=ids.get(start+col);if(id.equals("service-required")){row.addView(serviceCard(),lp);continue;}FrameLayout card=new FrameLayout(activity);card.setTag("overview-card-"+id);card.setBackground(ui.shape(ui.card,10));card.setClipChildren(true);
 int resource=getResources().getIdentifier("overview_"+art(id),"drawable",activity.getPackageName());if(resource!=0){ImageView image=new ImageView(activity);image.setImageResource(resource);if(art(id).equals("check_engine"))engineStatusImages.put(id,image);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(ui.dp(136),ui.dp(120),Gravity.RIGHT|Gravity.BOTTOM);ip.rightMargin=ui.dp(2);ip.bottomMargin=ui.dp(2);card.addView(image,ip);}
 TextView title=ui.text(names.get(id),18,ui.text);title.setMaxLines(3);title.setEllipsize(android.text.TextUtils.TruncateAt.END);FrameLayout.LayoutParams tp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);tp.setMargins(ui.dp(14),ui.dp(12),ui.dp(12),0);card.addView(title,tp);
 LinearLayout text=ui.column();TextView value=ui.text("—",23,ui.text);value.setMaxLines(2);value.setFontFeatureSettings("tnum");value.setTag("overview-value-"+id);text.addView(value);TextView note=ui.text("",12,ui.muted);note.setSingleLine(true);note.setEllipsize(android.text.TextUtils.TruncateAt.END);text.addView(note);FrameLayout.LayoutParams vp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);vp.setMargins(ui.dp(14),0,ui.dp(104),ui.dp(12));card.addView(text,vp);values.put(id,value);notes.put(id,note);
 if(!id.startsWith("calc:")){
    sensorCards.put(id,card);
    card.setOnClickListener(v->SensorPolling.showDashboardFailure(ui,client,id,names.get(id),this::render));
    card.setClickable(false);
 }
 if(id.equals("calc:fuel_possible")||id.startsWith("calc:tank_")){card.setBackground(ui.ripple(ui.card,10));card.setFocusable(true);card.setContentDescription(names.get(id));card.setOnClickListener(v->{
   if(id.equals("calc:fuel_possible"))activity.startActivity(new android.content.Intent(activity,ObdFuelTestsActivity.class));
   else showTank();
  });View corner=ui.icon("corner",ui.control,17);FrameLayout.LayoutParams cornerParams=new FrameLayout.LayoutParams(ui.dp(17),ui.dp(17),Gravity.RIGHT|Gravity.BOTTOM);cornerParams.setMargins(0,0,ui.dp(8),ui.dp(8));card.addView(corner,cornerParams);}
 if(id.startsWith("calc:trip_a_")||id.startsWith("calc:trip_b_")||id.startsWith("calc:trip_current_")){String trip=id.startsWith("calc:trip_current_")?"CURRENT":id.substring(10,11).toUpperCase(Locale.US);card.setBackground(ui.ripple(ui.card,10));card.setFocusable(true);card.setContentDescription(names.get(id));card.setOnClickListener(v->showTrip(trip));View corner=ui.icon("corner",ui.control,17);FrameLayout.LayoutParams cornerParams=new FrameLayout.LayoutParams(ui.dp(17),ui.dp(17),Gravity.RIGHT|Gravity.BOTTOM);cornerParams.setMargins(0,0,ui.dp(8),ui.dp(8));card.addView(corner,cornerParams);}
 card.setOnLongClickListener(v->{
  DashboardFields.showMenu(activity,ui,selected.contains(id)?destination:null,id,names.get(id),this::refreshDashboardSelection);
  return true;
 });
 row.addView(card,lp);}LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=ui.dp(14);addView(row,rp);}render();}
 void render(){if(warningShown!=activeEngineWarning()||serviceShown!=serviceCount()||lowRangeShown!=lowRange()){build();return;}if(tankCalibrationSummary!=null)tankCalibrationSummary.setText(calibrationText());if(tankSummary!=null){Double remaining=client.calculatedFuel();double capacity=client.calculatedTankCapacity();tankSummary.setText((remaining==null?"—":String.format(Locale.getDefault(),"%.1f",remaining))+" L"+(capacity>0?String.format(Locale.getDefault()," / %.0f L",capacity):""));}VehicleDataClient.Snapshot snapshot=client.snapshot();Map<String,VehicleDataClient.Calculated> calculated=new HashMap<>();for(VehicleDataClient.Calculated c:client.calculated())calculated.put("calc:"+c.id,c);if(openTrip!=null)for(Map.Entry<String,TextView> entry:tripValues.entrySet()){VehicleDataClient.Calculated metric=calculated.get("calc:"+entry.getKey());entry.getValue().setText(metric==null||metric.value==null?"—":("interpolated".equals(metric.quality)?"≈ ":"")+String.format(Locale.getDefault(),"%.2f",metric.value)+(metric.unit.isEmpty()?"":" "+metric.unit));}
 long now=SystemClock.elapsedRealtime();calculated.put("calc:consumption",FuelDisplay.instant(snapshot,calculated.get("calc:consumption"),calculated.get("calc:fuel_rate"),now));
 for(String id:values.keySet()){Double number=null;String unit="",note="";long at=0;if(id.startsWith("calc:")){VehicleDataClient.Calculated c=calculated.get(id);if(c!=null){number=c.value;unit=c.unit;at=c.updatedAt;note=c.id.startsWith("trip_")&&c.quality.equals("recorded")?"":t("quality_"+c.quality);if(id.equals("calc:tank_range")&&c.value==null)note=t("requires_"+c.requires);}}else{VehicleDataClient.Reading r=com.crewbeat.vehicle.api.ReadingSources.select(snapshot.readings,id,now);if(r==null&&id.equals("runtime"))r=snapshot.readings.get("honda_runtime");if(r!=null){number=r.value;unit=r.unit;at=r.updatedAt;note=id.equals("gps_speed")?"GPS":t(snapshot.demo?"simulated":snapshot.phase==VehicleDataClient.Phase.LIVE&&r.fresh(now)?"live_reading":"last_sample");if(!r.id.equals(id))note+=" · "+(I18n.language(activity).equals("ru")?"Резерв: ":"Fallback: ")+r.source;}}ImageView statusImage=engineStatusImages.get(id);if(statusImage!=null){VehicleDataClient.Reading status=com.crewbeat.vehicle.api.ReadingSources.select(snapshot.readings,id,now);boolean current=status!=null&&Double.isFinite(status.value)&&(status.value==0||status.value==1)&&(snapshot.demo||snapshot.phase==VehicleDataClient.Phase.LIVE&&status.fresh(now));statusImage.setVisibility(current?VISIBLE:INVISIBLE);if(current){int icon=status.value==0?R.drawable.overview_check_engine_ok:R.drawable.overview_check_engine;if(!Integer.valueOf(icon).equals(statusImage.getTag())){statusImage.setImageResource(icon);statusImage.setTag(icon);}}}TextView value=values.get(id);value.setText(number==null||!Double.isFinite(number)?"—":String.format(Locale.getDefault(),id.equals("calc:gps_latitude")||id.equals("calc:gps_longitude")?"%.5f":id.contains("odometer")||id.equals("rpm")||id.equals("speed")?"%.0f":"%.1f",number)+(unit.isEmpty()?"":" "+unit));if(number!=null&&Double.isFinite(number)&&unit.equals("bool"))value.setText(t(number==0?"no":"yes"));value.setTextColor(number==null?ui.muted:at==0?ui.text:ReadingAge.color(at,now,ui.text,ui.muted,ui.card));TextView caption=notes.get(id);
 if(!id.startsWith("calc:")){
    VehicleDataClient.PollFailure failure=snapshot.failureFor(id);
    if(failure!=null)note=failure.paused()?t("poll_paused"):SensorPolling.label(failure);
    caption.setTextColor(SensorPolling.color(ui,failure));
    sensorCards.get(id).setClickable(failure!=null);
 }
 if(id.equals("calc:fuel_possible")&&!snapshot.demo){
   VehicleDataClient.FuelSampling sampling=client.fuelSampling();
   if(number!=null){
    value.setText(String.format(Locale.getDefault(),"≈ %.0f%%",number));
    if(sampling.current!=null)note+=" · "+Math.max(0,(now-sampling.current.elapsedMs)/60000)+" "+t("fuel_minutes");
   }else if(sampling.paused)note=t("fuel_auto_paused");
   else if(sampling.current!=null){
    if("below".equals(sampling.current.state))value.setText("< 60%");
    else note=t("fuel_state_"+sampling.current.state);
   }else note=t(sampling.enabled?"fuel_waiting":"fuel_enable_hint");
   value.setContentDescription(names.get(id)+" "+value.getText()+" "+note);
 }
 caption.setText(snapshot.demo?t("simulated"):note);if(number!=null&&unit.equals("s"))value.setText(String.format(Locale.getDefault(),"%d:%02d",number.longValue()/60,number.longValue()%60));if(id.equals("calc:gps_compass"))value.setText(CompassDisplay.format(number,I18n.language(activity).equals("ru")));value.setContentDescription(names.get(id)+": "+value.getText());}}
}
