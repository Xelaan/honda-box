package com.crewbeat.hondabox;

import android.content.Context;
import android.os.SystemClock;
import com.crewbeat.vehicle.api.ReadingSources;
import com.crewbeat.vehicle.api.VehicleDataClient;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.util.*;

/** The editor and the overlay use the same provider, IDs, units and formatter. */
final class MiniWidgetData {
    static final String[] POPULAR={
        MiniWidget.TIME,MiniWidget.DISTANCE,"speed","rpm","coolant","voltage",
        "calc:consumption","calc:tank_range","calc:tank_remaining","calc:tank_percent","calc:trip_current_consumption",
        "calc:odometer","calc:gps_speed","calc:gps_compass","clock","sae_01_MIL","fuel","atf","load"
    };
    private static final String[] TRIP={"time","distance","average","moving","idle","max","moving_average","fuel","consumption","cost","coverage","co2"};
    private static final String[] PREFIX={"","calc:trip_current_","calc:trip_a_","calc:trip_b_"};
    final Snapshot snapshot;
    private final Map<String,Calculated> calculated=new LinkedHashMap<>();
    private final long now;
    final boolean sample;
    MiniWidgetData(VehicleDataClient client,boolean preview){
        this(client.snapshot(),client.calculated(),preview);
    }
    MiniWidgetData(Snapshot snapshot,List<Calculated> derived,boolean preview){
        this.snapshot=snapshot;
        for(Calculated c:derived)calculated.put(c.id,c);
        now=SystemClock.elapsedRealtime();
        sample=preview&&!snapshot.demo&&snapshot.phase!=Phase.LIVE;
    }
    private static String t(int id){return I18n.t(id);}
    private static String label(Context c,String id,String fallback){
        int res=c.getResources().getIdentifier("obd_"+id,"string",c.getPackageName());
        return res!=0?t(res):fallback;
    }
    static String name(Context c,String id){
        if(id.equals("clock"))return t(R.string.mini_time);
        if(id.equals(MiniWidget.TIME))return t(R.string.mini_duration);
        if(id.equals(MiniWidget.DISTANCE))return t(R.string.mini_distance);
        for(int i=1;i<=3;i++)if(id.startsWith(PREFIX[i])){
            String key=id.substring(PREFIX[i].length());
            return label(c,"calc_trip_"+key,key);
        }
        String raw=id.replace("calc:","calc_");
        return label(c,raw,id.replace("calc:","").replace('_',' '));
    }
    // Match the editor even when a card represents an individual ECU or the raw GPS feed.
    static String widgetId(String id){
        if(id.startsWith("ecu_"))id=ReadingSources.canonical(id);
        if(id.startsWith("raw_"))return null;
        return id.equals("gps_speed")?"calc:gps_speed":id;
    }
    Map<String,String> options(Context c,int tab){
        Map<String,String> names=new LinkedHashMap<>();
        if(tab==0)for(String id:POPULAR)names.put(id,name(c,id));
        else if(tab<=3)for(String key:TRIP){
            String id=PREFIX[tab]+key;names.put(id,label(c,"calc_trip_"+key,key));
        }else if(tab==4){
            for(String id:calculated.keySet())if(!id.startsWith("trip_"))names.put("calc:"+id,name(c,"calc:"+id));
            for(String id:POPULAR)if(id.startsWith("calc:")&&!id.startsWith("calc:trip_"))names.put(id,name(c,id));
        }else{
            for(String id:new String[]{"speed","rpm","voltage","coolant","fuel","sae_01_MIL","intake","load","throttle","runtime","atf","maf"})
                names.put(id,name(c,id));
            for(Sensor sensor:snapshot.sensors){
                String id=widgetId(sensor.id);
                if(id==null||id.startsWith("calc:"))continue;
                if(id.equals(sensor.id)||!names.containsKey(id))names.put(id,label(c,id,sensor.name));
            }
        }
        return names;
    }
    List<String> values(List<String> ids){
        List<String> result=new ArrayList<>();
        for(String id:ids)result.add(value(id));
        return result;
    }
    private Reading reading(String id){
        Reading r=ReadingSources.select(snapshot.readings,id,now);
        if(r==null||!Double.isFinite(r.value))return null;
        if(snapshot.demo)return r;
        if(snapshot.phase!=Phase.LIVE||!r.fresh(now))return null;
        PollFailure f=snapshot.failureFor(id);
        return f!=null&&f.paused()?null:r;
    }
    private Double number(Calculated c){
        if(c==null||c.value==null||!Double.isFinite(c.value))return null;
        if(snapshot.demo||c.id.startsWith("trip_")||c.id.startsWith("tank_")||c.id.equals("odometer"))return c.value;
        if(c.id.startsWith("gps_")||c.id.equals("fuel_possible"))return c.value; // provider checks the age of the fix
        return snapshot.phase==Phase.LIVE&&c.updatedAt>0&&now>=c.updatedAt&&now-c.updatedAt<=5000?c.value:null;
    }
    static final class Point {
        final Double number;
        final String unit;
        Point(Double n,String u){number=n;unit=u;}
    }
    String value(String id){
        if(id.equals("clock"))return android.text.format.DateFormat.format("HH:mm",System.currentTimeMillis()).toString();
        Point point=point(id);
        String value=format(id,point.number,point.unit);
        if(id.equals("calc:fuel_possible")&&point.number!=null){
            Calculated fuel=calculated.get("fuel_possible");
            if(fuel!=null&&"held".equals(fuel.quality))return value+" · "+t(R.string.obd_quality_held);
        }
        return value;
    }
    Point point(String id){
        Double n=null;String unit=defaultUnit(id);
        if(id.startsWith("calc:")){
            Calculated c=calculated.get(id.substring(5));
            if(c!=null){n=number(c);unit=c.unit;}
            if(id.equals("calc:consumption")){
                Calculated instant=FuelDisplay.instant(snapshot,c,calculated.get("fuel_rate"),now);
                n=instant.value;unit=instant.unit;
            }
        }else{
            Reading r=reading(id);
            if(r!=null){n=r.value;unit=r.unit;}
        }
        if(sample){
            Double example=example(id);
            if(example!=null){n=example;unit=defaultUnit(id);}
        }
        return new Point(n,unit);
    }
    static String format(String id,Double n,String unit){
        if(id.equals("calc:gps_compass"))return CompassDisplay.format(n,I18n.russian());
        if(id.equals("calc:fuel_possible"))return n==null?"—":String.format(Locale.getDefault(),"≈%.0f%%",n);
        if(unit.equals("bool")||unit.equals("yesno")||unit.equals("noyes")){
            if(n==null)return "—";
            boolean yes=unit.equals("yesno")?n==0:n!=0;
            return t(yes?R.string.obd_yes:R.string.obd_no);
        }
        if(id.equals("runtime")&&n!=null){n/=60;unit="min";}
        if(unit.equals("min")&&n!=null&&n>=60)
            return String.format(Locale.getDefault(),"%d%s %02d%s",n.intValue()/60,t(R.string.mini_hr),n.intValue()%60,t(R.string.mini_minutes));
        boolean whole=unit.equals("km/h")||unit.equals("min")||unit.equals("rpm")||unit.equals("°C")
                ||unit.equals("%")||id.contains("odometer")||id.endsWith("_range")||id.endsWith("_cost")||id.endsWith("altitude");
        String format=whole?"%.0f":id.endsWith("latitude")||id.endsWith("longitude")?"%.5f":"%.1f";
        String v=n==null?"—":String.format(Locale.getDefault(),format,unit.equals("min")?Math.floor(n):n);
        return v+(unit.isEmpty()||unit.equals("%")||unit.startsWith("°")?"":" ")+localized(unit);
    }
    private static String localized(String unit){
        switch(unit){
            case "min":return t(R.string.mini_minutes);case "km":return t(R.string.mini_km);
            case "km/h":return t(R.string.mini_speed);case "rpm":return t(R.string.mini_rpm);
            case "V":return t(R.string.mini_volts);case "L":return t(R.string.mini_fuel);
            case "L/h":return t(R.string.mini_rate);case "L/100 km":return t(R.string.mini_consumption);
            default:return unit;
        }
    }
    private static String defaultUnit(String id){
        if(id.endsWith("_time")||id.endsWith("_moving")||id.endsWith("_idle")||id.equals("runtime"))return "min";
        if(id.endsWith("distance")||id.endsWith("range")||id.endsWith("odometer"))return "km";
        if(id.endsWith("speed")||id.endsWith("_average")||id.endsWith("_max"))return "km/h";
        if(id.endsWith("consumption"))return "L/100 km";
        if(id.endsWith("remaining")||id.endsWith("_fuel"))return "L";
        if(id.endsWith("coverage")||id.endsWith("percent"))return "%";
        switch(id){
            case "rpm":return "rpm";case "voltage":return "V";case "sae_01_MIL":return "bool";
            case "intake":case "coolant":case "atf":return "°C";
            case "fuel":case "load":case "throttle":return "%";default:return "";
        }
    }
    // Examples are confined to the explicitly labelled offline editor preview.
    private static Double example(String id){
        if(id.endsWith("_time"))return 18.;if(id.endsWith("_distance"))return 12.4;
        if(id.endsWith("_consumption"))return 9.8;
        switch(id){
            case "speed":case "calc:gps_speed":return 48.;case "rpm":return 1850.;
            case "voltage":return 14.2;case "coolant":return 86.;case "calc:tank_range":return 412.;
            case "calc:tank_remaining":return 40.4;case "calc:tank_percent":return 62.;case "calc:odometer":return 285462.;
            case "calc:consumption":return 8.6;case "calc:gps_compass":return 45.;
            case "sae_01_MIL":return 0.;case "fuel":return 62.;case "load":return 34.;
            case "atf":return 74.;default:return null;
        }
    }
}
