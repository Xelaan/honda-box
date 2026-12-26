package com.crewbeat.hondabox;

import com.crewbeat.vehicle.api.VehicleDataClient.TripRecord;
import java.util.*;

/** One local calendar month, with driving totals and actual purchases accounted for separately. */
final class MonthlyTotals {
    final long start;
    final List<TripRecord> trips = new ArrayList<>();
    final List<FuelJournal.Entry> receipts = new ArrayList<>();
    final Map<String,Double> spent = new LinkedHashMap<>();
    double distance, seconds, moving, idle, litres, measured, purchased;
    int unpriced;

    private MonthlyTotals(long start) { this.start=start; }

    private void add(TripRecord trip) {
        trips.add(trip);
        distance+=trip.distance;
        if (Double.isFinite(trip.seconds)) seconds+=trip.seconds;
        if (Double.isFinite(trip.moving)) moving+=trip.moving;
        if (Double.isFinite(trip.idle)) idle+=trip.idle;
        if (Double.isFinite(trip.fuelSeconds)) measured+=trip.fuelSeconds;
        if (Double.isFinite(trip.fuel)) litres+=trip.fuel;
    }

    private void add(FuelJournal.Entry receipt) {
        receipts.add(receipt);
        purchased+=receipt.litres;
        if (receipt.price==null || receipt.currency.isEmpty()) { unpriced++; return; }
        String unit=receipt.currency.toUpperCase(Locale.ROOT);
        spent.put(unit,spent.getOrDefault(unit,0.)+receipt.price*receipt.litres);
    }

    private static MonthlyTotals month(Map<Long,MonthlyTotals> result,Calendar date,long at) {
        date.setTimeInMillis(at);
        int year=date.get(Calendar.YEAR),month=date.get(Calendar.MONTH);
        date.clear();
        date.set(year,month,1);
        return result.computeIfAbsent(date.getTimeInMillis(), MonthlyTotals::new);
    }

    static List<MonthlyTotals> group(long now,TimeZone zone,List<TripRecord> current,List<FuelJournal.Entry> receipts) {
        Map<Long,MonthlyTotals> result=new TreeMap<>(Collections.reverseOrder());
        Calendar date=Calendar.getInstance(zone);
        month(result,date,now);
        for (TripRecord t:current) if (t.endedAt>0) month(result,date,t.endedAt).add(t);
        for (FuelJournal.Entry r:receipts) month(result,date,r.at).add(r);
        for (MonthlyTotals m:result.values()) {
            m.trips.sort((a,b)->Long.compare(b.endedAt,a.endedAt));
            m.receipts.sort((a,b)->Long.compare(b.at,a.at));
        }
        return new ArrayList<>(result.values());
    }
}
