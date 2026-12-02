package com.crewbeat.vehicle.api;
import java.util.*;import com.crewbeat.vehicle.api.VehicleDataClient.Reading;
/** Secondary IDs are created from the same signal definition as the primary. */
public final class ReadingSources {
 private ReadingSources(){}
 public static String canonical(String id){return id.replaceFirst("^ecu_(?:[0-9A-F]{8}|[0-9A-F]{3})_","");}
 private static boolean usable(Reading r,long now){return r!=null&&r.fresh(now)&&Double.isFinite(r.value);}
 public static Reading select(Map<String,Reading> readings,String id,long now){Reading primary=readings.get(id);if(!canonical(id).equals(id)||usable(primary,now))return primary;Reading best=null;for(Reading candidate:readings.values()){if(candidate.id.equals(id)||!canonical(candidate.id).equals(id)||!usable(candidate,now)||primary!=null&&!primary.unit.equals(candidate.unit))continue;if(best==null||candidate.id.compareTo(best.id)<0)best=candidate;}return best==null?primary:best;}
 public static Map<String,Reading> inputs(Map<String,Reading> readings,long now){Map<String,Reading> out=new LinkedHashMap<>(readings);Set<String> ids=new TreeSet<>();for(String id:readings.keySet())ids.add(canonical(id));for(String id:ids){Reading selected=select(readings,id,now);if(selected!=null)out.put(id,new Reading(id,selected.name,selected.value,selected.text,selected.unit,selected.source,selected.updatedAt,selected.validFor,selected.experimental));}return out;}
}
