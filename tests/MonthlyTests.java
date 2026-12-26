package com.crewbeat.hondabox;

import com.crewbeat.vehicle.api.VehicleDataClient.TripRecord;
import java.util.*;

public final class MonthlyTests {
    private static int checks;
    private static void check(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
        checks++;
    }
    private static FuelJournal.Entry receipt(long time,Double price,String unit){
        return new FuelJournal.Entry("r"+time,time,false,10,null,price,unit,"");
    }
    private static TripRecord trip(long time){
        return new TripRecord(new double[]{40,3600,3000,600,4,3100,38,97},time);
    }
    public static void main(String[] args) {
        TimeZone zone=TimeZone.getTimeZone("GMT+07:00");
        Calendar c=Calendar.getInstance(zone);
        c.clear();c.set(2026,0,1);
        long zero=c.getTimeInMillis();
        List<TripRecord> trips=Arrays.asList(trip(zero-1),trip(zero+2),trip(zero),trip(0));
        List<FuelJournal.Entry> receipts=Arrays.asList(receipt(zero-1,61.0,"RUB"),
                receipt(zero+3,63.0,"rub"),receipt(zero+2,62.0,"RUB"),receipt(zero+4,2.0,"EUR"),
                receipt(zero+10,null,"RUB"),receipt(zero+12,3.0,""));
        List<MonthlyTotals> months=MonthlyTotals.group(zero+20,zone,trips,receipts);
        check(months.size()==2,"use local month and exclude undated trips");
        MonthlyTotals jan=months.get(0),dec=months.get(1);
        check(jan.start==zero&&dec.start<zero,"year boundary");
        check(dec.distance==40&&jan.distance==80,"assign each trip once to end month");
        check(jan.trips.get(0).endedAt==zero+2,"latest first");
        check(jan.seconds==7200&&jan.moving==6000&&jan.idle==1200,"driving versus idle");
        check(jan.measured==6200&&jan.litres==8&&jan.purchased==50,"coverage, consumption and purchases independent");
        check(jan.unpriced==2&&jan.spent.size()==2,"unpriced fills and distinct currencies");
        check(jan.spent.get("RUB")==1250&&jan.spent.get("EUR")==20&&dec.spent.get("RUB")==610,"historical prices");
        check(MonthlyTotals.group(zero,zone,Collections.emptyList(),Collections.emptyList()).size()==1,"empty current month");
        months=MonthlyTotals.group(zero,zone,Collections.emptyList(),Collections.singletonList(receipts.get(0)));
        check(months.size()==2&&months.get(1).trips.isEmpty(),"receipts without trips");
        System.out.println("PASS "+checks+" monthly statistics checks");
    }
}
