package com.crewbeat.hondabox;
import com.crewbeat.vehicle.api.VehicleDataClient.TrackPoint;
public final class TrackMetricsTests {
 static TrackPoint point(String unit,Double fuel){return new TrackPoint(1,50,20,false,"OBD",unit,new Double[]{null,5.,60.,fuel,6.,2000.,80.,null,null});}
 public static void main(String[] args){
  for(String unit:new String[]{"L/100 km","L/100km","L/100\u00a0km"})if(!Double.valueOf(12.2).equals(TrackMetrics.value(point(unit,12.2),1)))throw new AssertionError("consumption units");
  for(TrackPoint p:new TrackPoint[]{point("L/h",1.),point("",12.),point(null,12.),point("L/100 km",null),point("L/100 km",Double.NaN)})if(TrackMetrics.value(p,1)!=null)throw new AssertionError("invalid or idle consumption");
  if(TrackMetrics.value(point("L/100 km",0.),1)!=0||TrackMetrics.value(point("",null),0)!=60||TrackMetrics.value(point("",null),2)!=2000)throw new AssertionError("zero fuel and other metrics");
  System.out.println("PASS: track consumption units, missing/idle values, zero, speed and RPM");
 }
}
