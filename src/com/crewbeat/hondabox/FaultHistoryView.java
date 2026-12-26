package com.crewbeat.hondabox;

import com.crewbeat.vehicle.api.VehicleDataClient;
import org.json.*;
import java.util.*;

final class FaultHistoryView extends HistoryPanel {
    private List<JSONObject> scans;
    private JSONObject selected;
    private static final String[] GROUPS={"stored","pending","permanent"};

    FaultHistoryView(DuduSettingsUi ui,VehicleDataClient client) { super(ui,client,"fault-history"); }

    private String kind(JSONObject scan) {
        switch(scan.optString("kind")) {
            case "before":return tr("Перед сбросом","Before clearing");
            case "after":return tr("Проверка после сброса","After clearing");
            case "unconfirmed":return tr("Сброс не подтверждён","Clear unconfirmed");
            case "incomplete":return tr("Сброс отменён","Clear cancelled");
            case "auto":return tr("Автопроверка","Automatic scan");
            default:return tr("Проверка","Manual scan");
        }
    }
    private String odometer(JSONObject scan){
        return scan.isNull("km")?tr("Пробег неизвестен","No odometer"):km(scan.optDouble("km"));
    }
    private String status(JSONObject scan) {
        JSONObject outcomes=scan.optJSONObject("outcomes");
        int valid=0;
        for(String group:GROUPS)if(outcomes!=null&&"OK".equals(outcomes.optString(group)))valid++;
        if(valid==0)return tr("Нет данных","No usable reply");
        if(valid<3)return tr("Часть данных","Partial scan");
        return scan.optJSONArray("codes").length()==0?tr("Нет ошибок","No codes"):tr("Есть ошибки","Codes found");
    }
    private String groupName(String key) {return resource("fault_"+key,key);}
    private String list(JSONObject scan) {
        Set<String> codes=new LinkedHashSet<>();
        JSONArray data=scan.optJSONArray("codes");
        if (data!=null) for(int i=0;i<data.length();i++){
            JSONObject row=data.optJSONObject(i);
            if(row!=null)codes.add(row.optString("code"));
        }
        if(codes.isEmpty())return status(scan);
        List<String> top=new ArrayList<>(codes);
        return android.text.TextUtils.join(" · ",top.subList(0,Math.min(2,top.size())))+
                (top.size()>2?" +"+(top.size()-2):"");
    }

    @Override void render() {
        if(selected!=null){detail(selected);return;}
        begin(tr("История ошибок","Fault history"),null,this::render);
        scans=demo?HistorySamples.scans():DriveLog.get(activity).scans();
        tabs(tr("Все проверки","All scans"),tr("Сбросы","Clear attempts"));
        int n=0;
        for(JSONObject scan:scans) {
            if(scan.optJSONArray("codes")==null)continue;
            if(tab==1&&Arrays.asList("scan","auto").contains(scan.optString("kind")))continue;
            boolean found=scan.optJSONArray("codes").length()>0;
            row("fault-scan-"+n++,"faults",kind(scan),date(scan.optLong("at"),"d MMM yyyy, HH:mm:ss")+"  ·  "+odometer(scan),
                    list(scan),found?status(scan):"",found?(ui.night?0xFFFFA39E:0xFFB32E29):ui.muted,
                    ()->{selected=scan;render();});
        }
        if(n==0)note(tab==1?tr("Сбросов пока не было.","No clear attempts yet."):
                tr("Здесь сохраняются результаты проверок, пробег и доступные показания.",
                        "Run a scan to save code history, mileage and available readings."));
        finish();
    }

    private String sightings(JSONObject fault){
        long first=Long.MAX_VALUE,last=0;
        for(JSONObject scan:scans) {
            JSONArray data=scan.optJSONArray("codes");
            for(int i=0;data!=null&&i<data.length();i++){
                JSONObject rec=data.optJSONObject(i);
                if(rec!=null&&rec.optString("code").equals(fault.optString("code"))
                        && rec.optString("ecu").equals(fault.optString("ecu"))){
                    first=Math.min(first,scan.optLong("at"));
                    last=Math.max(last,scan.optLong("at"));
                    break;
                }
            }
        }
        return first==last?tr("Обнаружено · ","Seen · ")+date(first):
                tr("Впервые · ","First seen · ")+date(first)+tr("   Последний раз · ","   Last seen · ")+date(last);
    }

    private void detail(JSONObject scan) {
        begin(kind(scan)+"  ·  "+date(scan.optLong("at"),"d MMM yyyy, HH:mm:ss"),()->{selected=null;render();},null);
        JSONObject outcomes=scan.optJSONObject("outcomes");
        List<String> groups=new ArrayList<>();
        for(String group:GROUPS) {
            String outcome=outcomes==null?"":outcomes.optString(group);
            groups.add("OK".equals(outcome)?tr("Получено","Received"):"MALFORMED".equals(outcome)?
                    tr("Неполный ответ","Incomplete"):tr("Нет ответа","No response"));
        }
        stats(tr("Расчётный пробег","Calculated odometer"),odometer(scan),
                groupName("stored"),groups.get(0),groupName("pending"),groups.get(1),groupName("permanent"),groups.get(2));
        JSONArray codes=scan.optJSONArray("codes");
        if(codes.length()==0)note(status(scan));
        for(int i=0;i<codes.length();i++){
            JSONObject code=codes.optJSONObject(i);
            if(code==null)continue;
            String description=code.optString(ru?"ru":"en");
            if(description.isEmpty())description=code.optString("en");
            String name=code.optString("code")+"  ·  "+groupName(code.optString("kind"))+"  ·  ECU "+code.optString("ecu");
            String text=(description.isEmpty()?"":description+"\n")+sightings(code);
            row("history-code-"+i,"faults",name,text,"","",ui.night?0xFFFFA39E:0xFFB32E29,null);
        }
        JSONObject samples=scan.optJSONObject("samples");
        if(samples==null||samples.length()==0)note(tr("Нет свежих показаний датчиков.","No fresh sensor readings were available."));
        else {
            note(tr("Показания в начале проверки. Это данные приложения, а не стоп-кадр ЭБУ.",
                    "Live readings at scan start. ECU freeze frames are separate."));
            List<String> values=new ArrayList<>();
            for(String id:DriveLog.INPUTS) {
                JSONObject v=samples.optJSONObject(id);
                if(v==null)continue;
                values.add(resource(id,id.equals("fuel_rate")?tr("Расход","Fuel rate"):id));
                values.add(number(v.optDouble("v"),2)+" "+v.optString("unit"));
            }
            if(!values.isEmpty())stats(values.toArray(new String[0]));
        }
        finish();
    }
}
