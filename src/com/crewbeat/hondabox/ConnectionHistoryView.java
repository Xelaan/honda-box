package com.crewbeat.hondabox;

import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import org.json.*;
import java.util.*;

final class ConnectionHistoryView extends HistoryPanel {
    private JSONObject selected;
    ConnectionHistoryView(DuduSettingsUi ui, VehicleDataClient client) {
        super(ui,client,"obd-history");
    }
    private String ms(long n){return n+tr(" мс"," ms");}
    private String coverage(JSONObject s) {
        double seconds=s.optDouble("seconds",0);
        return seconds<=0?"—":number(Math.min(100,100*s.optDouble("measured",0)/seconds),1)+"%";
    }
    private String average(JSONObject s) {
        int good=s.optInt("polls")-s.optInt("missed");
        return good<=0?"—":ms(Math.round(s.optDouble("totalMs",0)/good));
    }
    private String calibration(JSONObject s) {
        switch(s.optString("calibration")){
            case "eligible":return tr("Без пропусков","Eligible so far");
            case "gap":return tr("Есть пропуск","Gap detected");
            default:return tr("Нет отсчёта","No baseline");
        }
    }
    private String event(String type) {
        switch(type) {
            case "wake":return tr("Пробуждение","Wake");
            case "start":return tr("Запуск подключения","Session started");
            case "wait":return tr("Ожидание Bluetooth","Waiting for Bluetooth");
            case "ready":return tr("Bluetooth готов","Bluetooth ready");
            case "attempt":return tr("Подключение к адаптеру","Connecting to adapter");
            case "adapter":return tr("Адаптер подключён","Adapter connected");
            case "ecu":return tr("Ответ ЭБУ","ECU reply");
            case "live":return tr("Начат опрос","Polling started");
            case "lost":return tr("Сбой подключения","Connection failed");
            case "paused":return tr("Опрос отключён","Polling paused");
            case "resumed":return tr("Опрос возобновлён","Polling resumed");
            case "sleep":return tr("Спящий режим","Sleep");
            case "disconnect":return tr("Отключение вручную","Disconnected manually");
            default:return tr("Сеанс завершён","Session ended");
        }
    }
    private String failure(String detail) {
        if(detail.isEmpty())return "";
        return resource("error_"+detail.toLowerCase(Locale.ROOT),detail);
    }

    @Override void render() {
        if (selected!=null) {detail(selected);return;}
        begin(tr("История подключений OBD","OBD connection history"),null,this::render);
        Snapshot current=client.snapshot();
        tabs(tr("Сеансы","Sessions"),tr("Проблемные датчики","Problem sensors")
                +(current.pollFailures.isEmpty()?"":"  ·  "+current.pollFailures.size()));
        if(tab==1){
            if(current.pollFailures.isEmpty())note(tr("Нет датчиков с ошибками опроса.","No current polling failures."));
            else {
                note(tr("Показаны запросы выбранного адаптера. После пяти ошибок опрос можно включить вручную.",
                        "These requests belong to the selected adapter. You can resume polling after five failures."));
                String device=client.selectedDeviceId();
                for (PollFailure f:current.pollFailures.values()) add(()->{
                    LinearLayout body=ui.column();
                    List<Sensor> sources=new ArrayList<>();
                    for(Sensor s:current.sensors)if(f.request.equals(s.request))sources.add(s);
                    if(sources.isEmpty())sources.add(new Sensor("","","","",f.request));
                    else {
                        Sensor first=sources.get(0);
                        body.addView(line(resource(first.id,first.name),18,ui.text));
                    }
                    // A cached panel must never resume a request on a different adapter.
                    if(!Objects.equals(device,client.selectedDeviceId())||client.snapshot().demo!=demo)
                        body.addView(ui.text(tr("Адаптер изменён","Adapter changed"),18,ui.muted));
                    else SensorPolling.addFailures(ui,client,current,body,sources,this::render);
                    return body;
                });
            }
        }else{
            List<JSONObject> data=demo?HistorySamples.sessions():DriveLog.get(activity).sessions();
            if(data.isEmpty())note(tr("При подключении адаптера здесь появятся последние 30 сеансов.",
                    "The last 30 sessions will appear here when the adapter connects."));
            int index=0;
            for(JSONObject s:data){
                int lost=s.optInt("losses");
                String summary=tr("Ответ ","Reply ")+average(s)+"  ·  "+tr("Пропуски ","Missed ")+
                        s.optInt("missed")+"/"+s.optInt("polls")+"  ·  "+tr("Данные расхода ","Fuel coverage ")+coverage(s);
                String state=s.optBoolean("active")?tr("Сейчас","Current"):
                        s.has("end")?event(s.optString("end")):tr("Прерван","Interrupted");
                String status=!s.has("ecuAt")?tr("Нет ответа ЭБУ","No ECU reply"):
                        tr("Переподключения · ","Reconnects · ")+Math.max(0,s.optInt("connections")-1);
                row("session-"+index++,"bluetooth",date(s.optLong("at"))+"  ·  "+s.optString("link"),summary,
                        state,status,lost>0||!s.has("ecuAt")?(ui.night?0xFFFFBE6C:0xFFA35900):ui.accent,
                        ()->{selected=s;render();});
            }
        }
        finish();
    }

    private void detail(JSONObject s) {
        begin(s.optString("link")+"  ·  "+date(s.optLong("at")),()->{selected=null;render();},()->{
            if(!demo&&s.optBoolean("active")) {
                for(JSONObject updated:DriveLog.get(activity).sessions())
                    if(updated.optLong("at")==s.optLong("at"))selected=updated;
            }
            render();
        });
        stats(tr("Средний ответ","Avg response"),average(s),
                tr("Макс. ответ","Slowest reply"),s.optInt("polls")>s.optInt("missed")?ms(s.optLong("maxMs")):"—",
                tr("Пропуски опроса","Missed polls"),s.optInt("missed")+" / "+s.optInt("polls"),
                tr("Переподключения","Reconnects"),""+Math.max(0,s.optInt("connections")-1));
        stats(tr("Данные расхода","Fuel coverage"),coverage(s),
                tr("Наибольший интервал","Longest fuel gap"),s.has("gapMs")?number(s.optLong("gapMs")/1000.,2)+tr(" с"," s"):"—",
                tr("Последний замер","Last fuel input"),s.has("fuelAt")?date(s.optLong("fuelAt"),"HH:mm:ss"):"—",
                tr("Калибровка","Calibration"),calibration(s));
        JSONObject issues=s.optJSONObject("issues");
        if(issues!=null&&issues.length()>0){
            note(tr("Ошибки запросов за сеанс","Request errors during this session"));
            for(Iterator<String> it=issues.keys();it.hasNext();){
                String key=it.next();
                JSONObject f=issues.optJSONObject(key);
                if(f==null)continue;
                String error=f.optString("error");
                try{error=SensorPolling.reason(PollError.valueOf(error));}catch(IllegalArgumentException ignored){}
                row("past-"+key,"engine","PID "+key,error,date(f.optLong("at"),"HH:mm:ss"),
                        f.optInt("attempts")+" / "+PollFailure.LIMIT,ui.muted,null);
            }
        }
        JSONArray events=s.optJSONArray("events");
        note(tr("Хронология","Connection timeline"));
        for(int i=0;events!=null&&i<events.length();i++){
            JSONObject item=events.optJSONObject(i);
            if(item==null)continue;
            String kind=item.optString("type");
            long at=item.optLong("at");
            String label=kind.equals("ecu")&&s.optLong("ecuAt")==at?tr("Первый ответ ЭБУ","First ECU reply"):event(kind);
            row("event-"+i,"history",label,failure(item.optString("detail")),date(at,"HH:mm:ss"),
                    "+"+number(Math.max(0,at-s.optLong("at"))/1000.,2)+tr(" с"," s"),ui.text,null);
        }
        finish();
    }
}
