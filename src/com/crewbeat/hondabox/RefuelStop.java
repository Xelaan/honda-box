package com.crewbeat.hondabox;
/** Conservative stop/return detector. Times are wall-clock to survive head-unit sleep. */
final class RefuelStop {
 String station="",name="";long started,lastSeen,movingAt,cooldown;boolean engineOff;
 void expire(long now){if(now<lastSeen||started>0&&now-started>RefuelSampleBuffer.WINDOW_MS||lastSeen>0&&now-lastSeen>RefuelSampleBuffer.WINDOW_MS){station="";name="";started=0;lastSeen=0;movingAt=0;engineOff=false;}}
 boolean update(String id,String label,long now,Double speed,Double rpm){
  expire(now);
  if(speed==null||!Double.isFinite(speed))return false;
  if(speed>5){boolean leaving=now>=cooldown&&!station.isEmpty()&&started>0&&now-started>=180000&&now-started<=30*60000L;if(leaving){lastSeen=now;return true;}movingAt=now;if(!station.equals(id)){station="";started=0;engineOff=false;}lastSeen=now;return false;}
  if(speed>1||id==null||id.isEmpty()){lastSeen=now;return false;}
  long gap=now-lastSeen;lastSeen=now;
  if(!station.equals(id)){if(movingAt<=0||now-movingAt>10*60000L)return false;station=id;name=label;started=now;engineOff=false;}
  if(rpm!=null&&rpm==0)engineOff=true;
  boolean returned=engineOff&&rpm!=null&&rpm>0||gap>=180000&&gap<=30*60000L;
  return now>=cooldown&&started>0&&now-started>=180000&&now-started<=30*60000L&&returned;
 }
 void dismiss(long now){cooldown=now+2*3600000L;station="";started=0;engineOff=false;}
}
