package com.crewbeat.hondabox;
/** Two distinct fresh stopped-engine readings after a running engine. */
final class TripEndDetector {
 private boolean armed;private long zeroAt=-1,seenDisconnectAt;private String source="";
 void reset(){armed=false;zeroAt=-1;seenDisconnectAt=0;source="";}
 boolean update(String key,boolean live,Double rpm,Double speed,Double gps,long sampleAt){return update(key,live,rpm,speed,gps,sampleAt,0,0);}
 boolean update(String key,boolean live,Double rpm,Double speed,Double gps,long sampleAt,long disconnectedAt,long gpsUpdatedAt){
  if(!source.equals(key)){reset();source=key;}
  boolean disconnect=false;
  if(disconnectedAt>seenDisconnectAt){seenDisconnectAt=disconnectedAt;disconnect=!live&&armed&&gpsUpdatedAt>0&&disconnectedAt>=gpsUpdatedAt&&disconnectedAt-gpsUpdatedAt>=5000;}
  if(disconnect){armed=false;zeroAt=-1;return true;}
  if(!live||rpm==null||!Double.isFinite(rpm)){zeroAt=-1;return false;}
  if(rpm>0){armed=true;zeroAt=-1;return false;}
  if(rpm!=0||!armed||speed==null||!Double.isFinite(speed)||speed>1||speed<0||gps!=null&&Double.isFinite(gps)&&gps>1){zeroAt=-1;return false;}
  if(zeroAt<0){zeroAt=sampleAt;return false;}
  if(sampleAt<=zeroAt)return false;
  armed=false;zeroAt=-1;return true;
 }
}
