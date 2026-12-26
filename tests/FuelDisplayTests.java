package com.crewbeat.hondabox;

import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.util.*;

public final class FuelDisplayTests {
    private static int checks;
    private static void check(boolean pass,String name){if(!pass)throw new AssertionError(name);checks++;}
    private static Snapshot car(double kph,long at){
        Map<String,Reading> rows=new HashMap<>();
        rows.put("speed",new Reading("speed",kph,"km/h","DA11",at,5000,false));
        return new Snapshot(Phase.LIVE,Problem.NONE,"","",rows,true,false,false);
    }
    public static void main(String[] args){
        Calculated moving=new Calculated("consumption",12.5,"L/100 km","estimated","",10000);
        Calculated idle=new Calculated("fuel_rate",1.1,"L/h","estimated","",10000);
        check(FuelDisplay.instant(car(80,10000),moving,idle,10200)==moving,"moving");
        check(FuelDisplay.instant(car(0,10100),moving,idle,10200)==idle,"zero replaces last moving sample");
        check(FuelDisplay.instant(car(1,10100),moving,idle,10200)==idle,"idle threshold");
        check(FuelDisplay.instant(car(0,10100),moving,null,10200).value==null,"missing idle data");
        check(FuelDisplay.instant(car(0,15000),moving,idle,15000).value==null,"stale fuel");
        check(FuelDisplay.instant(car(20,15000),moving,idle,15000).value==null,"stale consumption");
        check(FuelDisplay.instant(car(20,2000),moving,idle,10200).value==null,"stale speed");
        TripRecord good=new TripRecord(new double[]{50,3000,3000,0,4,3000,50,90},1000);
        TripRecord shortRun=new TripRecord(new double[]{.1,20,20,0,.1,20,.1,22},2000);
        TripRecord missing=new TripRecord(new double[]{12,1300,1100,200,3,910,10,80},3000);
        TripRecord other=new TripRecord(new double[]{11,900,900,0,2,800,10,65},4000);
        FuelDisplay.History history=new FuelDisplay.History(Arrays.asList(shortRun,good,missing,other));
        check(history.used==2&&history.total==4,"short and low coverage excluded");
        check(Math.abs(history.average-10)<.0001,"weight by matched distance");
        check(new FuelDisplay.History(Arrays.asList(shortRun,missing)).average==null,"no valid records");
        System.out.println("PASS "+checks+" consumption and history checks");
    }
}
