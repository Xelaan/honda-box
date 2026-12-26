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
  RefuelStop crawl=arrival();
  for(int i=1;i<=20;i++)check(!crawl.update("a","Station",101000+10000*i,3.,800.));
  check(!crawl.update("","",311000,12.,1200.));
  for(Double rpm:new Double[]{850.,null}){
   RefuelStop stopped=new RefuelStop();stopped.update("a","Station",100000,20.,rpm);
   for(int i=0;i<=19;i++)check(!stopped.update("a","Station",101000+i*10000,0.,rpm));
   check(stopped.update("","",301000,12.,rpm)==(rpm==null));
  }
  RefuelStop queue=arrival();
  for(int i=1;i<22;i++)check(!queue.update("a","Station",101000+i*10000,i==7?3.:0.,0.));
  check(queue.update("a","Station",321000,0.,800.));
  RefuelStop real=arrival();
  for(int i=1;i<=18;i++)check(!real.update("a","Station",101000+i*10000,0.,0.));
  check(real.update("","",291000,12.,1200.));
  RefuelStop near=arrival();
  for(int i=1;i<=20;i++)check(!near.update("","",101000+i*10000,0.,0.));
  check(!near.update("","",311000,12.,1200.));
  System.out.println("PASS refuel duration, station, restart and slow traffic checks");
 }
}
