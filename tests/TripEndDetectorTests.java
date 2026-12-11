package com.crewbeat.hondabox;
public final class TripEndDetectorTests {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){TripEndDetector d=new TripEndDetector();
 check(!d.update("A",true,0.,0.,0.,1));check(!d.update("A",true,0.,0.,0.,2));
 check(!d.update("A",true,800.,0.,0.,3));check(!d.update("A",false,null,0.,0.,4));check(!d.update("A",true,0.,0.,0.,5));check(!d.update("A",true,0.,0.,0.,5));check(d.update("A",true,0.,0.,0.,6));check(!d.update("A",true,0.,0.,0.,7));
 check(!d.update("A",true,800.,0.,0.,8));check(!d.update("A",true,0.,0.,30.,9));check(!d.update("A",true,0.,0.,0.,10));check(!d.update("A",false,null,null,null,11));check(!d.update("A",true,0.,0.,0.,12));check(d.update("A",true,0.,0.,0.,13));
 check(!d.update("A",true,800.,0.,0.,14));check(!d.update("B",true,0.,0.,0.,15));check(!d.update("B",true,0.,0.,0.,16));
 d.reset();check(!d.update("A",true,800.,0.,0.,1));
 check(d.update("A",false,null,null,null,0,10000,5000));
 check(!d.update("A",false,null,null,null,0,10000,5000));
 check(!d.update("A",true,800.,0.,0.,2,10000,5000));
 check(!d.update("A",false,null,null,null,0,20000,15001));
 // Waiting after disconnect must not convert a recent GPS fix into a trigger.
 check(!d.update("A",false,null,null,null,0,20000,15001));
 check(!d.update("A",true,800.,0.,0.,3,20000,15001));
 check(!d.update("A",false,null,null,null,0,30000,0));
 check(!d.update("A",true,800.,0.,0.,4,30000,0));
 check(!d.update("B",false,null,null,null,0,40000,35000));
 // A reconnect observed before the overlay check must not display an old disconnect.
 check(!d.update("B",true,800.,0.,0.,5,40000,35000));
 check(!d.update("B",false,null,null,null,0,40000,35000));
 System.out.println("PASS: trip-end transitions, reconnects, GPS motion, duplicates and device changes");}
}
