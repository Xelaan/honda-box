package com.crewbeat.hondabox;

import com.crewbeat.vehicle.api.VehicleDataClient.*;
import org.json.*;
import java.util.*;
import static com.crewbeat.hondabox.DriveLog.object;

/** Display-only examples. No writes to the driver's history. */
final class HistorySamples {
    private static JSONObject session(long start,int reconnects,boolean active) {
        JSONArray events=new JSONArray();
        String[] names={"wake","ready","attempt","adapter","ecu","live"};
        long[] offsets={0,1150,1200,2860,3910,5430};
        for(int i=0;i<names.length;i++)events.put(object("type",names[i],"at",start+offsets[i]));
        for(int i=0;i<reconnects;i++){
            long at=start+600000L+i*120000;
            events.put(object("type","lost","detail","CONNECTION","at",at));
            for(int j=2;j<names.length;j++)events.put(object("type",names[j],"at",at+offsets[j]));
        }
        if(!active)events.put(object("type","sleep","at",start+1350000));
        return object("at",start,"active",active,"link","Classic","end","sleep","events",events,
                "connections",1+reconnects,"losses",reconnects,"polls",3980,"missed",reconnects*3,
                "totalMs",468000,"maxMs",574,"gapMs",reconnects>0?6900:2310,"seconds",900,
                "measured",reconnects>0?883:895,"fuelAt",start+899000,"ecuAt",start+3910,
                "calibration",reconnects>0?"gap":"eligible");
    }
    static List<JSONObject> sessions(){
        long now=System.currentTimeMillis();
        return Arrays.asList(session(now-900000,0,true),session(now-86400000,1,false),
                session(now-183600000,0,false),session(now-259200000,2,false));
    }
    private static JSONObject scan(long at,String kind,boolean fault,double km) {
        List<FaultCode> codes=fault?Collections.singletonList(new FaultCode("P0302","18DAF111",
                "Cylinder 2 misfire detected","Пропуски зажигания во втором цилиндре")):Collections.emptyList();
        List<FaultGroup> groups=new ArrayList<>();
        for(String group:new String[]{"stored","pending","permanent"})
            groups.add(new FaultGroup(group,FaultOutcome.OK,group.equals("stored")?codes:Collections.emptyList(),Collections.emptySet()));
        Map<String,Reading> values=new HashMap<>();
        if(fault){
            values.put("speed",new Reading("speed",0,"km/h","",0,0,false));
            values.put("rpm",new Reading("rpm",0,"rpm","",0,0,false));
            values.put("voltage",new Reading("voltage",12.6,"V","",0,0,false));
            values.put("coolant",new Reading("coolant",81,"°C","",0,0,false));
        }
        return DriveLog.scanRow(kind,at,groups,km,values);
    }
    static List<JSONObject> scans() {
        long now=System.currentTimeMillis()-86400000L;
        return Arrays.asList(scan(now,"after",false,184912),scan(now-9000,"before",true,184912),
                scan(now-86400000L,"auto",true,184872));
    }
}
