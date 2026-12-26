package com.crewbeat.hondabox;

/** Wall-clock times survive head-unit sleep. Count stopped time, excluding a moving queue. */
final class RefuelStop {
    private static final long MIN_STOP=180000;
    String station="",name="";
    long started,lastSeen,movingAt,cooldown,stationary;
    boolean engineOff,wasStill,idlingThroughout;

    private void resetStop(){
        station=name="";started=stationary=0;engineOff=wasStill=idlingThroughout=false;
    }
    void expire(long now){
        if(now<lastSeen||started>0&&now-started>RefuelSampleBuffer.WINDOW_MS
                ||lastSeen>0&&now-lastSeen>RefuelSampleBuffer.WINDOW_MS){
            resetStop();lastSeen=movingAt=0;
        }
    }
    boolean update(String id,String label,long now,Double speed,Double rpm){
        expire(now);
        if(speed==null||!Double.isFinite(speed)||speed<0)return false;
        long gap=now-lastSeen;
        boolean still=speed<=1&&id!=null&&!id.isEmpty();
        boolean returning=gap>=MIN_STOP&&gap<=RefuelSampleBuffer.WINDOW_MS;
        boolean running=rpm!=null&&Double.isFinite(rpm)&&rpm>0;
        if(!running||gap>2*RefuelSampleBuffer.INTERVAL_MS)idlingThroughout=false;
        if(started>0&&wasStill){
            // A genuine location gap can span ACC sleep. A measured crawl is never a gap.
            if(returning||(gap<=2*RefuelSampleBuffer.INTERVAL_MS&&(still||speed>5)))stationary+=gap;
        }
        lastSeen=now;wasStill=still;
        if(speed>5){
            // Continuous positive RPM is evidence of waiting in traffic.
            // With GPS alone a confirmed stop and departure remain sufficient.
            boolean leaving=now>=cooldown&&started>0&&stationary>=MIN_STOP&&!idlingThroughout;
            if(!leaving){movingAt=now;resetStop();}
            return leaving;
        }
        if(!still)return false;
        if(!station.equals(id)){
            resetStop();
            if(movingAt<=0||now-movingAt>600000)return false;
            station=id;name=label;started=now;wasStill=true;idlingThroughout=running;
        }
        if(rpm!=null&&rpm==0)engineOff=true;
        return now>=cooldown&&stationary>=MIN_STOP&&(engineOff&&rpm!=null&&rpm>0||returning);
    }
    void dismiss(long now){cooldown=now+2*3600000L;resetStop();}
}
