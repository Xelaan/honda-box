package com.crewbeat.hondabox;

import com.crewbeat.vehicle.api.ReadingSources;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.util.List;

/** All three surfaces use the same units and expiry rules, including while stopped. */
final class FuelDisplay {
    private FuelDisplay(){}
    static Calculated instant(Snapshot s,Calculated moving,Calculated hourly,long now){
        Reading speed=ReadingSources.select(s.readings,"speed",now);
        boolean valid=speed!=null&&Double.isFinite(speed.value)&&speed.value>=0&&(s.demo||speed.fresh(now));
        boolean idle=valid&&speed.value<=1;
        Calculated chosen=idle?hourly:moving;
        boolean fresh=chosen!=null&&chosen.value!=null&&Double.isFinite(chosen.value)
                &&(s.demo||s.phase==Phase.LIVE&&chosen.updatedAt>0&&now>=chosen.updatedAt&&now-chosen.updatedAt<=3500);
        // A moving value may use the provider's validated GPS fallback.
        Reading gps=s.readings.get("gps_speed");
        if(fresh&&(valid||gps!=null&&gps.fresh(now)&&gps.value>1))return chosen;
        return new Calculated("consumption",null,idle?"L/h":"L/100 km","estimated","fuel_speed");
    }
    static final class History {
        final Double average;
        final int used,total;
        History(List<TripRecord> trips){
            int count=0;
            double fuel=0,km=0;
            for(TripRecord trip:trips){
                double matched=Double.isFinite(trip.fuelDistance)?trip.fuelDistance:trip.distance;
                if(trip.consumption==null||!Double.isFinite(trip.consumption)||!Double.isFinite(matched)
                        ||matched<=.1||!Double.isFinite(trip.fuel)||trip.fuel<0)continue;
                fuel+=trip.fuel;km+=matched;count++;
            }
            used=count;total=trips.size();average=km>0?fuel*100/km:null;
        }
    }
}
