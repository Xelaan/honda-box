package com.crewbeat.hondabox;
import android.app.Activity;
import android.os.SystemClock;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** Standard OBD code results. An absent or malformed response never becomes an empty code list. */
final class FaultCodesView extends LinearLayout {
 private final VehicleDataClient client;private final DuduSettingsUi palette;
 private final Button clear;private final Button read;private final TextView summary;private final LinearLayout groups;
 private VehicleDataClient.FaultReport last;private boolean wasLive;
 FaultCodesView(Activity c,VehicleDataClient client,DuduSettingsUi p){super(c);this.client=client;palette=p;setOrientation(VERTICAL);
  read=p.button(I18n.t(R.string.obd_fault_read),false,()->{client.readFaults();render();});read.setTag("obd-fault-read");
  clear=p.button(I18n.language(c).equals("ru")?"Сбросить ошибки двигателя":"Clear engine faults",false,()->{
   boolean ru=I18n.language(c).equals("ru");
   android.widget.CheckBox extended=new android.widget.CheckBox(c);extended.setText(ru?"Расширенный сброс (экспериментально)":"Extended reset (experimental)");
   new android.app.AlertDialog.Builder(c).setTitle(ru?"Сброс ошибок":"Clear faults")
    .setMessage(ru?"Сначала приложение сохранит коды и доступные показания. Автомобиль должен стоять, зажигание включено, двигатель выключен. Будут удалены ошибки и стоп-кадры, сброшена готовность мониторов. Постоянные ошибки могут остаться. Расширенный режим не проверен на Honda.":"The app will save codes and available readings first. Park with ignition on and engine off. This erases fault and freeze-frame data and resets readiness monitors. Permanent codes may remain. Extended mode is unverified on Honda.")
    .setView(extended).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(d,w)->{client.clearFaults(extended.isChecked());render();}).show();
  });clear.setTag("obd-fault-clear");
  summary=text("",17,p.muted);summary.setTag("obd-fault-summary");addView(summary);groups=p.column();groups.setTag("obd-fault-groups");addView(groups);render();
 }
 Button clearAction(){return clear;}
 Button readAction(){return read;}
 private TextView text(String value,int size,int color){return palette.text(value,size,color);}
 private String t(int id){return I18n.t(id);}
 void render(){VehicleDataClient.Snapshot snapshot=client.snapshot();VehicleDataClient.FaultReport report=client.faults();boolean live=snapshot.phase==VehicleDataClient.Phase.LIVE;read.setEnabled(live&&!report.reading);clear.setEnabled(live&&!snapshot.demo&&!report.reading);
  boolean stale=!live||report.readAt>0&&SystemClock.elapsedRealtime()-report.readAt>600000;
  String state=report.reading?t(R.string.obd_fault_reading):report.readAt==0?t(R.string.obd_fault_not_read):(snapshot.demo?t(R.string.obd_simulated)+" · ":stale?t(R.string.obd_stale)+" · ":"")+t(R.string.obd_fault_last_read)+" "+Math.max(0,(SystemClock.elapsedRealtime()-report.readAt)/1000)+" s";String status=client.faultClearStatus();boolean ru=I18n.russian();if("NO_SAVE".equals(status))state+=ru?" · Не удалось сохранить историю. Сброс отменён.":" · History could not be saved. Clear cancelled.";else if("NO_SCAN".equals(status))state+=ru?" · Нет ответа по сохранённым кодам. Сброс отменён.":" · Stored codes unavailable. Clear cancelled.";else if("LOG_FAILED".equals(status))state+=ru?" · Не удалось сохранить результат":" · Could not save this scan";else if(!status.isEmpty())state+=" · "+(status.equals("BUSY")?(ru?"Сброс и проверка…":"Clearing and checking…"):status.equals("ACK")?(ru?"Сброс подтверждён ЭБУ; результаты проверки ниже":"ECU acknowledged clearing; scan results below"):(ru?"Результат сброса неизвестен":"Clear result unknown"));summary.setText(state);
  if(last==report&&wasLive==live)return;last=report;wasLive=live;groups.removeAllViews();
  for(VehicleDataClient.FaultGroup group:report.groups){
   LinearLayout box=palette.column();box.setPadding(0,palette.dp(8),0,palette.dp(16));LayoutParams lp=new LayoutParams(-1,-2);lp.topMargin=palette.dp(14);groups.addView(box,lp);
   int title=group.kind.equals("stored")?R.string.obd_fault_stored:group.kind.equals("pending")?R.string.obd_fault_pending:R.string.obd_fault_permanent;TextView heading=text(t(title),22,palette.muted);heading.setPadding(0,0,0,palette.dp(8));box.addView(heading);
   String response=group.outcome==VehicleDataClient.FaultOutcome.NO_RESPONSE?t(R.string.obd_fault_no_response):group.outcome==VehicleDataClient.FaultOutcome.MALFORMED?t(R.string.obd_fault_incomplete):group.codes.isEmpty()?t(R.string.obd_fault_none):"";
   if(!response.isEmpty())box.addView(text(response,19,palette.muted));
   for(VehicleDataClient.FaultCode code:group.codes){LinearLayout item=palette.column();item.setBackground(palette.shape(palette.card,14));item.setPadding(palette.dp(24),palette.dp(16),palette.dp(24),palette.dp(12));LayoutParams ip=new LayoutParams(-1,-2);ip.bottomMargin=palette.dp(12);box.addView(item,ip);TextView value=text(code.code+"   ·   ECU "+code.ecu,25,palette.text);value.setTag("obd-fault-"+group.kind+"-"+code.code);value.setTextIsSelectable(true);item.addView(value);String description=I18n.language(getContext()).equals("ru")&&!code.descriptionRu.isEmpty()?code.descriptionRu:code.descriptionEn;if(description.isEmpty()){int resource=getResources().getIdentifier("obd_dtc_"+code.code.toLowerCase(Locale.US),"string",getContext().getPackageName());description=resource==0?t(R.string.obd_fault_unknown):t(resource);}TextView explanation=text(description,21,palette.text);explanation.setPadding(0,palette.dp(4),0,palette.dp(8));explanation.setTag("obd-fault-description-"+group.kind+"-"+code.code);explanation.setTextIsSelectable(true);item.addView(explanation);}
   if(!group.respondingEcus.isEmpty())box.addView(text(t(R.string.obd_fault_ecus)+" "+android.text.TextUtils.join(", ",group.respondingEcus),16,palette.muted));
  }
 }
}
