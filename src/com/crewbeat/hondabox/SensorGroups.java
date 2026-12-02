package com.crewbeat.hondabox;
import java.util.*;import com.crewbeat.vehicle.api.VehicleDataClient.Sensor;
/** Only removes explicit ECU identity; distinct signals within a PID stay distinct. */
final class SensorGroups {
 static String key(String id){return id.replaceFirst("^ecu_(?:[0-9A-F]{8}|[0-9A-F]{3})_","").replaceFirst("^raw_(?:18DAF1[0-9A-F]{2}|7E[8-F])(?=01[0-9A-F]{2}$)","raw_");}
 static Map<String,List<Sensor>> group(List<Sensor> sensors){Map<String,List<Sensor>> groups=new LinkedHashMap<>();for(Sensor s:sensors)groups.computeIfAbsent(key(s.id),k->new ArrayList<>()).add(s);return groups;}
 static String monitor(String id){java.util.regex.Matcher m=java.util.regex.Pattern.compile("^sae_(?:01|41)_([A-Z0-9]+?)_?(?:RDY|SUP|CMPL|ENA)$").matcher(key(id));return m.matches()?m.group(1):null;}
 // Availability takes precedence: a disabled monitor may still have its completion bit clear.
 static int monitorState(Boolean available,Boolean complete){if(Boolean.FALSE.equals(available))return 0;if(complete!=null)return complete?2:1;return Boolean.TRUE.equals(available)?3:-1;}
 static Sensor representative(String key,List<Sensor> sensors){for(Sensor s:sensors)if(s.id.equals(key))return s;return sensors.get(0);}
}
