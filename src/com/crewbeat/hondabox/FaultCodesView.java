package com.crewbeat.hondabox;
import android.content.Context;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** Standard OBD code results. An absent or malformed response never becomes an empty code list. */
final class FaultCodesView extends LinearLayout {
 private final VehicleDataClient client;private final ThemeSettings.Palette palette;
 private final Button read;private final TextView summary;private final LinearLayout groups;
 private VehicleDataClient.FaultReport last;private boolean wasLive;
 FaultCodesView(Context c,VehicleDataClient client,ThemeSettings.Palette p){super(c);this.client=client;palette=p;setOrientation(VERTICAL);
  TextView scope=text(I18n.t(R.string.obd_fault_scope),13,p.muted);addView(scope);
  read=ConsoleControls.button(c,I18n.t(R.string.obd_fault_read),p,false);read.setTag("obd-fault-read");read.setOnClickListener(v->{client.readFaults();render();});LayoutParams lp=new LayoutParams(-2,-2);lp.topMargin=12;lp.bottomMargin=12;addView(read,lp);
  summary=text("",13,p.muted);summary.setTag("obd-fault-summary");addView(summary);groups=new LinearLayout(c);groups.setOrientation(VERTICAL);groups.setTag("obd-fault-groups");addView(groups);render();
 }
 private TextView text(String value,int size,int color){TextView t=new TextView(getContext());t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;}
 private String t(int id){return I18n.t(id);}
 void render(){VehicleDataClient.Snapshot snapshot=client.snapshot();VehicleDataClient.FaultReport report=client.faults();boolean live=snapshot.phase==VehicleDataClient.Phase.LIVE;read.setEnabled(live&&!report.reading);
  String state=report.reading?t(R.string.obd_fault_reading):report.readAt==0?t(R.string.obd_fault_not_read):(snapshot.demo?t(R.string.obd_simulated)+" · ":!live?t(R.string.obd_stale)+" · ":"")+t(R.string.obd_fault_last_read)+" "+Math.max(0,(SystemClock.elapsedRealtime()-report.readAt)/1000)+" s";summary.setText(state);
  if(last==report&&wasLive==live)return;last=report;wasLive=live;groups.removeAllViews();
  for(VehicleDataClient.FaultGroup group:report.groups){
   LinearLayout box=new LinearLayout(getContext());box.setOrientation(VERTICAL);box.setPadding(16,12,16,12);box.setBackgroundColor(palette.card);LayoutParams lp=new LayoutParams(-1,-2);lp.topMargin=10;groups.addView(box,lp);
   int title=group.kind.equals("stored")?R.string.obd_fault_stored:group.kind.equals("pending")?R.string.obd_fault_pending:R.string.obd_fault_permanent;TextView heading=text(t(title),16,palette.text);heading.setTypeface(Typeface.create("sans-serif-medium",0));box.addView(heading);
   String response=group.outcome==VehicleDataClient.FaultOutcome.NO_RESPONSE?t(R.string.obd_fault_no_response):group.outcome==VehicleDataClient.FaultOutcome.MALFORMED?t(R.string.obd_fault_incomplete):group.codes.isEmpty()?t(R.string.obd_fault_none):"";
   if(!response.isEmpty())box.addView(text(response,13,palette.muted));
   for(VehicleDataClient.FaultCode code:group.codes){TextView value=text(code.code+"   ·   ECU "+code.ecu,17,palette.text);value.setTag("obd-fault-"+group.kind+"-"+code.code);value.setTextIsSelectable(true);box.addView(value);}
   if(!group.respondingEcus.isEmpty())box.addView(text(t(R.string.obd_fault_ecus)+" "+android.text.TextUtils.join(", ",group.respondingEcus),12,palette.muted));
  }
 }
}
