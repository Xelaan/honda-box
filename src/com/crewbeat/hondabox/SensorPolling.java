package com.crewbeat.hondabox;

import android.app.Dialog;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.text.DateFormat;
import java.util.*;

/** The same PID can supply several sensors, monitor flags and ECU sources. */
final class SensorPolling {
    private SensorPolling(){}
    static int color(DuduSettingsUi ui,PollFailure failure){
        if(failure==null)return ui.muted;
        if(failure.paused())return ui.night?0xFFFFA39E:0xFFB32E29;
        return ui.night?0xFFFFC371:0xFF985300;
    }
    static String label(PollFailure failure){
        return failure.paused()?I18n.t(R.string.obd_poll_failed_paused):progress(failure);
    }
    private static String progress(PollFailure failure){
        return String.format(Locale.getDefault(),I18n.t(R.string.obd_poll_failed),failure.attempts,PollFailure.LIMIT);
    }
    static PollFailure strongest(PollFailure a,PollFailure b){
        if(a==null)return b;
        return b!=null&&b.attempts>a.attempts?b:a;
    }
    private static String reason(PollError error){
        switch(error){
            case TIMEOUT:return I18n.t(R.string.obd_poll_timeout);
            case LINK_LOST:return I18n.t(R.string.obd_poll_link_lost);
            case INVALID_REPLY:return I18n.t(R.string.obd_poll_invalid_reply);
            case BUFFER_FULL:return I18n.t(R.string.obd_poll_buffer_full);
            case CAN_ERROR:return I18n.t(R.string.obd_poll_can_error);
            default:return I18n.t(R.string.obd_poll_no_response);
        }
    }
    static void addFailures(DuduSettingsUi ui,VehicleDataClient client,Snapshot snapshot,LinearLayout body,
                            Collection<Sensor> sources,Runnable done){
        if(snapshot.pollFailures.isEmpty())return;
        String device=client.selectedDeviceId();
        Set<String> seen=new HashSet<>();
        for(Sensor sensor:sources){
            PollFailure failure=snapshot.pollFailures.get(sensor.request);
            if(failure==null||!seen.add(failure.request))continue;
            LinearLayout block=ui.column();
            block.setPadding(ui.dp(16),ui.dp(12),ui.dp(16),ui.dp(14));
            block.setBackground(ui.shape(ui.field,12));
            String language=I18n.language(ui.activity);
            Locale locale=language.equals("system")?Locale.getDefault():new Locale(language);
            String when=DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.MEDIUM,locale).format(new Date(failure.atMs));
            block.addView(ui.text("PID "+failure.request+" · "+progress(failure),20,color(ui,failure)));
            block.addView(ui.text(reason(failure.error),18,ui.text));
            block.addView(ui.text(when,15,ui.muted));
            if(failure.paused()){
                int count=0;
                for(Sensor field:snapshot.sensors)if(field.request.equals(failure.request))count++;
                if(count>1)block.addView(ui.text(I18n.t(R.string.obd_poll_shared),16,ui.muted));
                Button resume=ui.button(I18n.t(R.string.obd_poll_resume),true,()->{
                    if(!client.resumePolling(device,failure.request))
                        Toast.makeText(ui.activity,I18n.t(R.string.obd_poll_changed),Toast.LENGTH_SHORT).show();
                    done.run();
                });
                resume.setTag("obd-resume-"+failure.request);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
                lp.topMargin=ui.dp(12);
                block.addView(resume,lp);
            }
            ui.add(body,block);
        }
    }
    static void showDashboardFailure(DuduSettingsUi ui,VehicleDataClient client,String id,String name,Runnable refresh){
        Snapshot snapshot=client.snapshot();
        List<Sensor> sources=SensorGroups.group(snapshot.sensors).get(SensorGroups.key(id));
        if(sources==null)return;
        LinearLayout body=ui.column();
        Dialog[] dialog=new Dialog[1];
        addFailures(ui,client,snapshot,body,sources,()->{dialog[0].dismiss();refresh.run();});
        if(body.getChildCount()>0)dialog[0]=ui.showInformation(name,body,null);
    }
}
