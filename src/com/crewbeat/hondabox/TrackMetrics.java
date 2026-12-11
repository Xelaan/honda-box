package com.crewbeat.hondabox;
import com.crewbeat.vehicle.api.VehicleDataClient.TrackPoint;
final class TrackMetrics {
 static Double value(TrackPoint point,int metric){
  String unit=point.fuelUnit==null?"":point.fuelUnit.replace(" ","").replace("\u00a0","");
  Double value=metric==0?point.speed:metric==2?point.rpm:"L/100km".equals(unit)?point.instantFuel:null;
  return value!=null&&Double.isFinite(value)?value:null;
 }
}
