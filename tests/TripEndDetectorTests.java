package com.crewbeat.hondabox;

import com.crewbeat.vehicle.api.VehicleDataClient.*;

/** Synthetic drive and reconnect timelines, using only monotonic milliseconds. */
public final class TripEndDetectorTests {
    private static int checks;
    private static void check(boolean value,String message){
        checks++;
        if(!value)throw new AssertionError(message);
    }
    private static Reading sample(double value,long at){
        return new Reading("sample",value,"","DA11",at,5_000,false);
    }
    private static TripActivity live(long id,long at,double rpm,double speed,boolean confirmed){
        return new TripActivity(id,"A",true,confirmed,sample(rpm,at),sample(speed,at),null,0,null);
    }
    private static TripActivity lost(long id,ConnectionEnd end,Reading gps,long gpsMotion){
        return new TripActivity(id,"A",false,false,null,null,gps,gpsMotion,end);
    }
    private static void repeatedDrops(){
        TripEndDetector d=new TripEndDetector(-1);
        int alerts=0;
        for(long t=10_000;t<=50_000;t+=20_000){
            if(d.update(live(0,t,2200,56,false),t))alerts++;
            ConnectionEnd end=new ConnectionEnd(t+6_000,t,sample(56,t+5_000));
            TripActivity moving=lost(0,end,sample(56,t+7_000),t+7_000);
            check(TripEndDetector.active(moving,t+7_000),"GPS still hides an alert while offline");
            if(d.update(moving,t+7_000))alerts++;
        }
        check(alerts==0,"no summaries during three drops at 56 km/h");
        System.out.println("Same drive, three moving disconnects: "+alerts+" summaries");
        check(!d.update(live(0,70_000,750,0,false),70_000),"still running");
        check(!d.update(live(0,80_000,0,0,true),80_000),"first stopped observation");
        check(d.update(live(0,90_000,0,0,true),90_000),"real shutdown still works");
    }
    private static void engineStop(){
        TripEndDetector d=new TripEndDetector(-1);
        check(!d.update(live(4,10_000,0,0,true),10_000),"no startup alert while parked");
        check(!d.update(live(4,20_000,800,0,false),20_000),"running at lights");
        check(!d.update(live(4,30_000,0,10,true),30_000),"coasting");
        check(!d.update(live(4,40_000,0,0,false),40_000),"isolated zero");
        check(!d.update(live(4,50_000,0,0,false),50_000),"calculator has not confirmed a stop");
        check(!d.update(live(4,60_000,830,0,false),60_000),"traffic resumes");
        TripActivity zero=live(4,70_000,0,0,true);
        check(!d.update(zero,70_000)&&!d.update(zero,71_000),"cached sample cannot count twice");
        TripActivity gps=new TripActivity(4,"A",true,true,sample(0,80_000),sample(0,80_000),sample(20,80_000),80_000,null);
        check(!d.update(gps,80_000),"GPS vetoes stationary OBD");
        check(!d.update(live(4,90_000,0,0,true),90_000),"restart stop confirmation");
        TripActivity stopped=live(4,100_000,0,0,true);
        check(d.update(stopped,100_000),"confirmed stop");
        check(TripEndDetector.stillStopped(stopped,stopped,100_005),"stop survives UI queue");
        check(!TripEndDetector.stillStopped(stopped,live(5,100_010,780,0,false),100_010),"queued alert dropped on restart");
        d.markShown(stopped.tripId);
        for(int i=0;i<2;i++){
            d.reset();
            check(!d.update(live(4,110_000,1200,20,false),110_000),"same trip running after reconnect");
            check(!d.update(live(4,120_000,0,0,true),120_000)
                    &&!d.update(live(4,130_000,0,0,true),130_000),"once even after reset or service recreation");
            d=new TripEndDetector(4);
        }
        check(!d.update(live(5,140_000,900,0,false),140_000),"new drive");
        check(!d.update(live(5,150_000,0,0,true),150_000)
                &&d.update(live(5,160_000,0,0,true),160_000),"next drive gets its own summary");
    }
    private static TripEndDetector armed(){
        TripEndDetector d=new TripEndDetector(-1);
        d.update(live(2,10_000,805,0,false),10_000);
        return d;
    }
    private static void disconnect(){
        ConnectionEnd end=new ConnectionEnd(20_000,15_000,sample(0,19_500));
        TripActivity offline=lost(2,end,null,0);
        TripEndDetector d=armed();
        check(!d.update(offline,20_000)&&!d.update(offline,79_999),"wait a minute from disconnect");
        check(d.update(offline,80_000),"parked fallback at exactly 60 seconds");
        d.markShown(offline.tripId);
        check(!d.update(offline,90_000),"no repeat while still parked");
        check(TripEndDetector.stillStopped(offline,offline,80_001),"valid parked decision");
        check(!TripEndDetector.stillStopped(offline,live(2,80_001,820,0,false),80_001),"cancel on reconnect before display");
        check(!TripEndDetector.stillStopped(offline,lost(2,end,null,79_000),80_001),"cancel for short GPS movement between checks");
        check(!d.update(live(2,100_000,820,0,false),100_000),"same trip after fallback");
        check(!d.update(lost(2,new ConnectionEnd(120_000,110_000,sample(0,119_000)),null,0),180_000),"no repeat after another long loss");

        d=armed();
        check(d.update(offline,80_000),"ready for UI confirmation");
        TripActivity reconnect=live(2,80_001,820,0,false);
        check(!TripEndDetector.stillStopped(offline,reconnect,80_001),"queued alert cancelled");
        check(!d.update(reconnect,80_001)&&!d.update(live(2,90_000,0,0,true),90_000)
                &&d.update(live(2,100_000,0,0,true),100_000),"cancelled window does not suppress the real end");

        d=armed();
        check(!d.update(offline,25_000),"start grace period");
        check(!d.update(live(2,30_000,750,0,false),30_000)&&!d.update(offline,80_000),"reconnect cancels pending event");
        d=armed();
        check(!d.update(offline,25_000)&&!d.update(lost(2,end,sample(15,31_000),31_000),31_000)
                &&!d.update(offline,80_000),"motion cancels permanently even if fix expires");
        check(!armed().update(lost(2,end,null,32_000),80_000),"GPS moved while worker slept");
        check(!armed().update(offline,150_000),"no old alert after sleep");
        check(!armed().update(lost(3,end,null,0),80_000),"no old event on new trip");
        check(!armed().update(new TripActivity(2,"B",false,false,null,null,null,0,end),80_000),"adapter change");
        for(ConnectionEnd invalid:new ConnectionEnd[]{
                new ConnectionEnd(20_000,15_001,sample(0,19_500)),
                new ConnectionEnd(20_000,0,sample(0,19_500)),
                new ConnectionEnd(20_000,15_000,sample(15,19_500)),
                new ConnectionEnd(20_000,15_000,sample(0,12_000)),
                new ConnectionEnd(20_000,15_000,sample(Double.NaN,19_500)),
                new ConnectionEnd(20_000,15_000,null)}){
            d=armed();
            TripActivity loss=lost(2,invalid,null,0);
            check(!d.update(loss,21_000)&&!d.update(loss,80_000),"silence cannot manufacture stationary evidence");
        }
    }
    public static void main(String[] args){
        repeatedDrops();engineStop();disconnect();
        System.out.println("PASS: "+checks+" trip summary checks");
    }
}
