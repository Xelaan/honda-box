package com.crewbeat.hondabox;
public final class RefuelStopTests {
 static void check(boolean v){if(!v)throw new AssertionError();}
 static RefuelStop arrival(){RefuelStop s=new RefuelStop();s.update("a","Station",100000,20.,1000.);s.update("a","Station",101000,0.,0.);return s;}
 public static void main(String[] args){
  RefuelStop parked=new RefuelStop();check(!parked.update("a","Station",100000,0.,0.));
  RefuelStop early=arrival();check(!early.update("a","Station",280999,0.,1000.));
  RefuelStop minimum=arrival();check(minimum.update("a","Station",281000,0.,1000.));minimum.dismiss(281000);check(!minimum.update("a","Station",282000,10.,1000.));
  RefuelStop drive=arrival();check(drive.update("","",281000,20.,1000.));
  RefuelStop maximum=arrival();check(maximum.update("a","Station",1901000,0.,1000.));
  RefuelStop late=arrival();check(!late.update("a","Station",1901001,0.,1000.));
  RefuelStop pass=arrival();check(!pass.update("","",110000,20.,1000.));
  System.out.println("8 refuel duration checks passed");
 }
}
