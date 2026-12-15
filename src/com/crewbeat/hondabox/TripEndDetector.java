package com.crewbeat.hondabox;

import com.crewbeat.vehicle.api.VehicleDataClient.*;

/** One automatic summary per This Trip. All signal and disconnect times are monotonic. */
final class TripEndDetector {
    private static final long GPS_SILENCE_MS=5_000, RECONNECT_MS=60_000;
    private static final long MAX_DISCONNECT_AGE_MS=RECONNECT_MS+30_000;
    private volatile long reportedTrip;
    private long trip=-1,seenDisconnect,firstZero=-1;
    private String adapter="",zeroSource="";
    private boolean armed,pendingDisconnect;

    TripEndDetector(long lastReportedTrip){reportedTrip=lastReportedTrip;}

    // The main thread may cancel a queued alert if the vehicle starts moving again.
    void markShown(long id){reportedTrip=id;}

    void reset(){
        armed=pendingDisconnect=false;
        trip=firstZero=-1;seenDisconnect=0;adapter="";
    }

    private static boolean valid(Reading r,long now){
        return r!=null&&r.fresh(now)&&Double.isFinite(r.value)&&r.value>=0;
    }
    private static boolean moving(Reading r,long now){return valid(r,now)&&r.value>1;}
    static boolean active(TripActivity s,long now){
        return moving(s.gps,now)||s.live&&(moving(s.speed,now)||valid(s.rpm,now)&&s.rpm.value>0);
    }
    private static boolean stopped(TripActivity s,long now){
        return s.live&&valid(s.rpm,now)&&s.rpm.value==0&&valid(s.speed,now)&&s.speed.value<=1
                &&!moving(s.gps,now)&&s.lastGpsMotionAt<s.rpm.updatedAt;
    }
    private static boolean parkedAtLoss(TripActivity s,long now){
        ConnectionEnd end=s.disconnect;
        // Evaluate the five-second rule at link loss. Waiting never turns a recent fix into a stale one.
        return !s.live&&end!=null&&end.at>0&&end.at<=now&&now-end.at<=MAX_DISCONNECT_AGE_MS
                &&end.gpsUpdatedAt>0&&end.at-end.gpsUpdatedAt>=GPS_SILENCE_MS
                &&valid(end.speed,end.at)&&end.speed.value<=1
                &&s.lastGpsMotionAt<end.at&&!moving(s.gps,now);
    }

    boolean update(TripActivity s,long now){
        if(s==null){reset();return false;}
        if(trip!=s.tripId||!adapter.equals(s.adapter)){
            reset();trip=s.tripId;adapter=s.adapter;
        }
        if(trip==reportedTrip)return false;

        if(s.disconnect!=null&&s.disconnect.at>seenDisconnect){
            seenDisconnect=s.disconnect.at;
            firstZero=-1;
            pendingDisconnect=armed&&parkedAtLoss(s,now);
        }
        if(s.live){
            pendingDisconnect=false;
            if(valid(s.rpm,now)&&s.rpm.value>0)armed=true;
            if(!armed||!stopped(s,now)){firstZero=-1;return false;}
            // Require a confirmed trip stop as well as two separate observations from the same ECU.
            if(firstZero<0||!zeroSource.equals(s.rpm.source)||s.lastGpsMotionAt>=firstZero){
                firstZero=s.rpm.updatedAt;zeroSource=s.rpm.source;return false;
            }
            if(!s.stopConfirmed||s.rpm.updatedAt<=firstZero)return false;
        }else{
            firstZero=-1;
            if(!pendingDisconnect||!parkedAtLoss(s,now)||s.disconnect.at!=seenDisconnect){
                pendingDisconnect=false;return false;
            }
            if(now-seenDisconnect<RECONNECT_MS)return false;
        }
        return true;
    }

    /** A queued window must not survive a restart, reconnect, or resumed movement. */
    static boolean stillStopped(TripActivity decision,TripActivity current,long now){
        if(current==null||decision.tripId!=current.tripId||!decision.adapter.equals(current.adapter))return false;
        if(decision.live)return current.stopConfirmed&&stopped(current,now);
        return parkedAtLoss(current,now)&&current.disconnect.at==decision.disconnect.at;
    }
}
